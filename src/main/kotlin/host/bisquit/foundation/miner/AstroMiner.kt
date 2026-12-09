package host.bisquit.foundation.miner

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.energy.FE_PER_GJ
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.machine.MachineInventory
import host.bisquit.foundation.machine.MachineSlot
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.network.syncher.EntityDataAccessor
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.tags.DamageTypeTags
import net.minecraft.util.Mth
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.damagesource.DamageTypes
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.LiquidBlock
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.level.BlockEvent
import java.util.UUID
import kotlin.math.abs

enum class MinerState(val id: Int) {
    OFFLINE(-1), STUCK(0), ATBASE(1), TRAVELLING(2), MINING(3), RETURNING(4), DOCKING(5);

    companion object {
        fun of(id: Int) = entries.firstOrNull { it.id == id } ?: STUCK
    }
}

/** Axis-aligned flight with a twelve-block mining head and a reversible route back to the dock. */
class AstroMiner(type: EntityType<out AstroMiner>, level: Level) : Entity(type, level) {
    val inventory = MachineInventory(List(227) { MachineSlot(insert = null) }) {}
    var aiState = MinerState.ATBASE
    var resumeState = MinerState.ATBASE
    val displayState get() = if (level().isClientSide) MinerState.of(entityData.get(STATE)) else aiState
    var energyLevel: Int
        get() = entityData.get(ENERGY)
        set(value) { entityData.set(ENERGY, value.coerceIn(0, MAX_ENERGY)) }
    var targetYaw: Float
        get() = entityData.get(TARGET_YAW)
        set(value) { entityData.set(TARGET_YAW, value) }
    var targetPitch: Float
        get() = entityData.get(TARGET_PITCH)
        set(value) { entityData.set(TARGET_PITCH, value) }
    var mineCount: Int
        get() = entityData.get(MINED)
        set(value) { entityData.set(MINED, value) }
    var posBase: BlockPos
        get() = entityData.get(BASE)
        set(value) { entityData.set(BASE, value.immutable()) }
    var ownerId: UUID? = null
    var spawnedInCreative = false
    var posTarget: BlockPos? = null
    var waypointBase: BlockPos? = null
    var baseFacing = Direction.NORTH
    var facingAI = Direction.NORTH
    private var lastFacing: Direction? = Direction.NORTH
    val wayPoints = ArrayDeque<BlockPos>()
    val minePoints = ArrayDeque<BlockPos>()
    var minePointCurrent: BlockPos? = null
    var pathBlockedCount = 0
    var inventoryDrops = 0
    var givenFailMessage = 0
    var serverIndex = -1
    var timeInCurrentState = 0
    private var speed = BASE_SPEED
    private var rotSpeed = ROT_SPEED
    var speedup = SPEEDUP
    private var noSpeedup = false
    private var stopForTurn = false
    private var mineLast: BlockPos? = null
    private var mineCountDown = 0
    private var tryBlockLimit = 0
    private var energyDebt = 0f
    private var shipDamage = 0f
    private var blockingBlock: Block? = null
    private val minedThisTick = mutableListOf<BlockPos>()
    private var failedUnload: Long? = null
    val laserBlocks = ArrayDeque<Pair<BlockPos, Int>>()
    var retraction = 1f
        private set
    private var laserSequence = 0
    private var lerpSteps = 0
    private var lerpPosition = Vec3.ZERO
    private var controllingPlayer: ServerPlayer? = null

    init { noPhysics = true }

    override fun defineSynchedData(builder: SynchedEntityData.Builder) {
        builder.define(STATE, MinerState.ATBASE.id)
        builder.define(ENERGY, 0)
        builder.define(TARGET_YAW, 180f)
        builder.define(TARGET_PITCH, 0f)
        builder.define(MINED, 0)
        builder.define(BASE, BlockPos.ZERO)
        builder.define(LASERS, CompoundTag())
    }

    fun serverLevel() = level() as ServerLevel
    private fun onlineOwner() = ownerId?.let { (level() as? ServerLevel)?.server?.playerList?.getPlayer(it) }
    private fun owner() = controllingPlayer ?: onlineOwner()
    private fun base() = if (level().hasChunkAt(posBase)) level().getBlockEntity(posBase) as? MinerBase else null
    val inAsteroids get() = level().dimension().identifier() == Foundation.id("asteroids")

    override fun tick() {
        super.tick()
        if (y < -64.0) { discard(); return }
        if (level().isClientSide) {
            checkRotation()
            updateBoundingBox()
            clientTick()
            return
        }
        serverTick(onlineOwner())
    }

    /** One server simulation step with the currently connected owner, or null while offline. */
    internal fun serverTick(player: ServerPlayer?) {
        controllingPlayer = player
        stopForTurn = !checkRotation()
        updateBoundingBox()
        if (player == null) { goOffline(); return }
        if (aiState == MinerState.OFFLINE) aiState = resumeState
        MinerOwners.remember(player, this)
        val base = base()
        if (base != null && base.complete) {
            if (!base.link(this)) { freeze(8); sync(); return }
        } else if (level().hasChunkAt(posBase)) {
            fail(3)
        }
        if (lastFacing != facingAI && aiState.id > MinerState.ATBASE.id) {
            lastFacing = facingAI
            prepareMove(12, 0)
            prepareMove(12, 1)
            prepareMove(12, 2)
        }
        if (aiState.id > MinerState.ATBASE.id) {
            if (energyLevel <= 0) freeze(4)
            else if (!inAsteroids && tickCount % 2 == 0) useEnergy()
        }
        val previousState = aiState
        when (aiState) {
            MinerState.OFFLINE -> offline()
            MinerState.STUCK -> stuck()
            MinerState.ATBASE -> atBase()
            MinerState.TRAVELLING -> travelling()
            MinerState.MINING -> mining()
            MinerState.RETURNING -> returning()
            MinerState.DOCKING -> docking()
        }
        timeInCurrentState = if (previousState == aiState) timeInCurrentState + 1 else 0
        setPos(position().add(deltaMovement))
        updateBoundingBox()
        sync()
        MinerTickets.update(this, aiState.id > MinerState.ATBASE.id)
    }

    private fun sync() {
        entityData.set(STATE, aiState.id)
        if (minedThisTick.isNotEmpty()) {
            entityData.set(LASERS, CompoundTag().apply {
                putInt("Sequence", ++laserSequence)
                putLongArray("Blocks", minedThisTick.map(BlockPos::asLong))
            })
            minedThisTick.clear()
        }
    }

    private fun clientTick() {
        if (lerpSteps > 0) {
            setPos(position().add(lerpPosition.subtract(position()).scale(1.0 / lerpSteps)))
            lerpSteps--
        } else if (displayState.id > MinerState.ATBASE.id) setPos(position().add(deltaMovement))
        val extended = displayState.id in MinerState.TRAVELLING.id..MinerState.RETURNING.id
        retraction = (retraction + if (extended) -0.02f else 0.02f).coerceIn(0f, 1f)
        while (laserBlocks.firstOrNull()?.second?.let { it < tickCount - 19 } == true) laserBlocks.removeFirst()
    }

    override fun lerpTo(x: Double, y: Double, z: Double, yaw: Float, pitch: Float, steps: Int) {
        lerpPosition = Vec3(x, y, z)
        lerpSteps = steps
        if (displayState.id <= MinerState.ATBASE.id || position().distanceToSqr(lerpPosition) > 1.0) {
            setPos(lerpPosition)
            lerpSteps = 0
        }
    }

    override fun onSyncedDataUpdated(accessor: EntityDataAccessor<*>) {
        super.onSyncedDataUpdated(accessor)
        if (accessor == LASERS && level().isClientSide) {
            entityData.get(LASERS).getLongArray("Blocks").forEach { laserBlocks.addLast(BlockPos.of(it) to tickCount) }
        }
    }

    fun goOffline() {
        controllingPlayer = null
        if (aiState != MinerState.OFFLINE) resumeState = aiState
        aiState = MinerState.OFFLINE
        offline()
        entityData.set(STATE, MinerState.OFFLINE.id)
        MinerTickets.update(this, false)
    }

    private fun offline() { deltaMovement = Vec3.ZERO }

    private fun stuck() {
        deltaMovement = Vec3.ZERO
        if (tickCount % 600 != 0) return
        if (givenFailMessage and (1 shl 3) != 0) atBase()
        else {
            aiState = MinerState.RETURNING
            if (energyLevel <= 0) energyLevel = gj(20)
        }
    }

    private fun freeze(reason: Int) {
        aiState = MinerState.STUCK
        deltaMovement = Vec3.ZERO
        fail(reason)
        MinerTickets.update(this, false)
    }

    private fun fail(reason: Int) {
        if (givenFailMessage and (1 shl reason) != 0) return
        owner()?.displayClientMessage(Component.translatable("miner.foundation.fail$reason"), false)
        givenFailMessage = givenFailMessage or (1 shl reason)
    }

    private fun atBase() {
        if (!level().hasChunksAt(posBase, posBase.offset(1, 1, 1))) {
            deltaMovement = Vec3.ZERO
            return
        }
        val dock = base()?.takeIf { it.complete } ?: run { freeze(3); return }
        if (!dock.link(this)) { freeze(8); return }
        aiState = MinerState.ATBASE
        deltaMovement = Vec3.ZERO
        givenFailMessage = givenFailMessage and 64
        wayPoints.clear()
        var transferred = true
        if (tickCount % 5 == 0) transferred = emptyInventory(dock)
        inventoryDrops = 0
        if (dock.hasEnoughEnergyToRun && energyLevel < MAX_ENERGY) {
            energyLevel += gj(16)
            dock.energy.extractEnergy(dock.energy.maxExtract, false)
        }
        if (energyLevel >= MAX_ENERGY && !transferred && hasHoldSpace()) {
            if (findNextTarget(dock)) {
                aiState = MinerState.TRAVELLING
                waypointBase?.let(wayPoints::addLast)
                mineCount = 0
            } else fail(6)
        }
    }

    /** Moves one stack into the dock; a failed attempt is not repeated until either inventory's contents change. */
    private fun emptyInventory(dock: MinerBase): Boolean {
        val contents = inventory.fingerprint(inventory.rules.indices) * 31 + dock.inventory.fingerprint(1..72)
        if (contents == failedUnload) return false
        for (slot in inventory.rules.indices) {
            val stack = inventory[slot]
            if (stack.isEmpty) continue
            val left = dock.inventory.output(1..72, stack)
            if (left.count != stack.count) { inventory[slot] = left; failedUnload = null; return true }
        }
        failedUnload = contents
        return false
    }

    private fun MachineInventory.fingerprint(slots: IntRange) = slots.fold(0L) { hash, slot ->
        val stack = this[slot]
        hash * 31 + stack.count * 7919L + System.identityHashCode(stack.item)
    }

    private fun hasHoldSpace() = inventory.rules.indices.any { inventory[it].isEmpty }

    private fun findNextTarget(dock: MinerBase): Boolean {
        posTarget = if (minePoints.isNotEmpty() && pathBlockedCount < 2) minePoints.first() else {
            pathBlockedCount = 0
            dock.nextTarget()
        }
        return posTarget != null
    }

    fun recall() {
        if (aiState == MinerState.TRAVELLING || aiState == MinerState.MINING) {
            aiState = MinerState.RETURNING
            pathBlockedCount = 0
        }
    }

    private fun travelling() {
        if (!moveToTarget()) prepareMove(2, 2)
    }

    private fun moveToTarget(): Boolean {
        if (energyLevel < RETURN_ENERGY || inventoryDrops > 10) {
            recall()
            return true
        }
        val target = posTarget ?: run { freeze(5); return true }
        if (!moveToPos(target, false)) return false
        aiState = MinerState.MINING
        wayPoints.addLast(target)
        setMinePoints()
        return true
    }

    private fun mining() {
        if (!doMining() && tickCount % 2 == 0) {
            useEnergy()
            prepareMove(1, 2)
        }
    }

    private fun doMining(): Boolean {
        if (energyLevel < RETURN_ENERGY || inventoryDrops > 10 || minePoints.isEmpty()) {
            if (minePoints.isNotEmpty()) minePointCurrent?.let(minePoints::addFirst)
            aiState = MinerState.RETURNING
            pathBlockedCount = 0
            return true
        }
        if (!moveToPos(minePoints.first(), false)) return false
        minePointCurrent = minePoints.removeFirst()
        return true
    }

    private fun returning() {
        moveToBase()
        if (aiState == MinerState.RETURNING) prepareMove(4, 1)
    }

    private fun moveToBase() {
        val last = wayPoints.lastOrNull()
        if (last == null) {
            aiState = MinerState.DOCKING
            waypointBase?.let { setPos(it.x.toDouble(), it.y.toDouble(), it.z.toDouble()) }
            facingAI = baseFacing
            return
        }
        if (moveToPos(last, true)) wayPoints.removeLast()
    }

    private fun docking() {
        val dock = waypointBase ?: run { freeze(3); return }
        speed = BASE_SPEED / 1.6
        rotSpeed = ROT_SPEED / 1.6f
        targetYaw = baseFacing.minerYaw()
        if (moveToPos(dock, true)) {
            aiState = MinerState.ATBASE
            deltaMovement = Vec3.ZERO
            speed = BASE_SPEED
            rotSpeed = ROT_SPEED
        }
    }

    private fun tryBackIn() {
        val dock = waypointBase
        if (dock != null && dock.distSqr(blockPosition()) <= 9.1) {
            aiState = MinerState.DOCKING
            targetYaw = baseFacing.minerYaw()
        } else freeze(5)
    }

    private fun setMinePoints() {
        if (minePoints.isNotEmpty()) return
        val front = headCenter()
        var length = if (inAsteroids) 12 else 24
        if (baseFacing == Direction.NORTH || baseFacing == Direction.WEST) length = -length
        val offsets = listOf(
            BlockPos(0, 0, length), BlockPos(4, 0, length), BlockPos(4, 0, 0), BlockPos(2, 3, 0),
            BlockPos(2, 3, length), BlockPos(-2, 3, length), BlockPos(-2, 3, 0), BlockPos(-4, 0, 0),
            BlockPos(-4, 0, length), BlockPos(-2, -3, length), BlockPos(-2, -3, 0), BlockPos(2, -3, 0),
            BlockPos(2, -3, length), BlockPos(0, 0, length),
        )
        minePoints.addAll(offsets.map { if (baseFacing.axis == Direction.Axis.Z) front.offset(it) else front.offset(it.z, it.y, it.x) })
    }

    private fun headCenter() = BlockPos.containing(x + 0.5, y + 1.5, z + 0.5)

    /** Visits twelve head offsets in order, taking at most [limit] blocks per mining step. */
    fun prepareMove(limit: Int, distance: Int): Boolean {
        if (mineCountDown > 0) { mineCountDown--; return false }
        val offset = if (distance == 2) {
            if (facingAI.axisDirection == Direction.AxisDirection.NEGATIVE) 3 else 2
        } else distance + if (facingAI.axisDirection == Direction.AxisDirection.NEGATIVE) 1 else 0
        val front = headCenter().relative(facingAI, offset)
        if (front != mineLast && aiState != MinerState.ATBASE) {
            mineCountDown = 3
            mineLast = front
            return false
        }
        val dock = waypointBase
        if (dock != null && front == dock.offset(if (baseFacing == Direction.EAST) -1 else 0, 0, if (baseFacing == Direction.SOUTH) -1 else 0)) {
            tryBackIn()
            return false
        }
        tryBlockLimit = limit
        var blocked = false
        for (offsetPos in headOffsets(facingAI)) if (tryMineBlock(front.offset(offsetPos))) blocked = true
        if (blocked) {
            blockingBlock?.let {
                owner()?.displayClientMessage(Component.translatable("miner.foundation.obstructed").append(" ").append(it.name), false)
            }
            deltaMovement = Vec3.ZERO
            tryBlockLimit = 0
            when (aiState) {
                MinerState.TRAVELLING -> aiState = MinerState.RETURNING
                MinerState.MINING -> { pathBlockedCount++; aiState = MinerState.RETURNING }
                MinerState.RETURNING -> tryBackIn()
                else -> freeze(5)
            }
            blockingBlock = null
        }
        if (tryBlockLimit == limit && !noSpeedup) deltaMovement = deltaMovement.scale(speedup)
        return blocked
    }

    private fun tryMineBlock(pos: BlockPos): Boolean {
        val world = serverLevel()
        if (!world.hasChunkAt(pos)) {
            tryBlockLimit = 0
            deltaMovement = Vec3.ZERO
            return false
        }
        val state = world.getBlockState(pos)
        if (state.isAir) return false
        if (MinerRules.obstruction(this, pos, state)) { blockingBlock = state.block; return true }
        if (state.block is LiquidBlock || !state.fluidState.isEmpty && !state.isSolid) return false
        if (tryBlockLimit == 0) return false
        val player = owner() ?: return true
        if (!world.mayInteract(player, pos) || NeoForge.EVENT_BUS.post(BlockEvent.BreakEvent(world, pos, state, player)).isCanceled) {
            blockingBlock = Blocks.STONE
            return true
        }
        tryBlockLimit--
        for (stack in MinerRules.drops(this, pos, state)) {
            val remaining = inventory.output(inventory.rules.indices, stack)
            if (remaining.count < stack.count) mineCount++
            if (!remaining.isEmpty) {
                Block.popResource(world, pos, remaining)
                inventoryDrops++
            }
        }
        world.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL)
        minedThisTick += pos.immutable()
        return false
    }

    private fun useEnergy() {
        energyDebt += FE_PER_GJ
        val used = energyDebt.toInt()
        energyDebt -= used
        energyLevel -= used
    }

    private fun moveToPos(pos: BlockPos, reverse: Boolean): Boolean {
        noSpeedup = false
        for (axis in if (reverse != (baseFacing.axis == Direction.Axis.Z)) Z_FIRST else X_FIRST) {
            val target = when (axis) { Direction.Axis.X -> pos.x.toDouble(); Direction.Axis.Y -> pos.y - 1.0; Direction.Axis.Z -> pos.z.toDouble() }
            val here = when (axis) { Direction.Axis.X -> x; Direction.Axis.Y -> y; Direction.Axis.Z -> z }
            if (abs(here - target) <= 0.0001) continue
            moveOnAxis(axis, target - here)
            return false
        }
        deltaMovement = Vec3.ZERO
        return true
    }

    private fun moveOnAxis(axis: Direction.Axis, distance: Double) {
        val positive = distance > 0
        facingAI = Direction.fromAxisAndDirection(axis, if (positive) Direction.AxisDirection.POSITIVE else Direction.AxisDirection.NEGATIVE)
        if (axis == Direction.Axis.Y) targetPitch = if (positive) 90f else -90f
        else {
            targetPitch = 0f
            if (aiState != MinerState.DOCKING) targetYaw = facingAI.minerYaw()
        }
        var motion = if (positive) speed else -speed
        if (abs(motion * speedup) >= abs(distance)) { motion = distance; noSpeedup = true }
        if (stopForTurn) motion = 0.0
        deltaMovement = when (axis) {
            Direction.Axis.X -> Vec3(motion, 0.0, 0.0)
            Direction.Axis.Y -> Vec3(0.0, motion, 0.0)
            Direction.Axis.Z -> Vec3(0.0, 0.0, motion)
        }
    }

    private fun checkRotation(): Boolean {
        val turning = abs(Mth.wrapDegrees(targetYaw - yRot)) > 0.001f
        xRot += Mth.wrapDegrees(targetPitch - xRot).coerceIn(-rotSpeed, rotSpeed)
        yRot += Mth.wrapDegrees(targetYaw - yRot).coerceIn(-rotSpeed, rotSpeed)
        return !turning
    }

    val facing: Direction get() {
        if (xRot > 45f) return Direction.UP
        if (xRot < -45f) return Direction.DOWN
        val yaw = Mth.positiveModulo(yRot, 360f)
        return when { yaw < 45f || yaw > 315f -> Direction.SOUTH; yaw < 135f -> Direction.EAST; yaw < 225f -> Direction.NORTH; else -> Direction.WEST }
    }

    private fun updateBoundingBox() {
        val direction = facing
        val sx = if (direction.axis == Direction.Axis.X) 2.6 else 1.8
        val sy = if (direction.axis == Direction.Axis.Y) 2.6 else 1.7
        val sz = if (direction.axis == Direction.Axis.Z) 2.6 else 1.8
        boundingBox = AABB(x - sx / 2, y + 1 - sy / 2, z - sz / 2, x + sx / 2, y + 1 + sy / 2, z + sz / 2)
    }

    fun clearDock() = !prepareMove(12, 0) && !prepareMove(12, 1) && !prepareMove(12, 2)

    override fun isPickable() = !isRemoved
    override fun isPushable() = false
    override fun canBeCollidedWith() = !isRemoved
    override fun canCollideWith(other: Entity) = false

    /** Covers the hull plus the scan fans and the lasers to blocks the head just mined. */
    override fun getBoundingBoxForCulling(): AABB = boundingBox.inflate(5.0)

    override fun shouldRenderAtSqrDistance(distance: Double): Boolean {
        val edge = boundingBox.size.takeUnless(Double::isNaN) ?: 1.0
        val range = edge * 64 * 5
        return distance < range * range
    }

    override fun hurt(source: DamageSource, amount: Float): Boolean {
        if (isRemoved || source.`is`(DamageTypes.CACTUS) || source.`is`(DamageTypeTags.IS_FIRE)) return true
        if (level().isClientSide) return true
        val attacker = source.entity
        if (attacker is Player && attacker.isCreative) { discard(); return true }
        if (owner() == null || attacker is LivingEntity && attacker !is Player || isInvulnerableTo(source)) return false
        shipDamage += amount * if (attacker is Player) 31 else 10
        if (shipDamage > 90) {
            spawnAtLocation(ItemStack(BuiltInRegistries.ITEM.getValue(Foundation.id("astro_miner"))))
            dropCargo()
            discard()
        }
        return true
    }

    fun dropCargo() {
        for (slot in inventory.rules.indices) {
            if (!inventory[slot].isEmpty) spawnAtLocation(inventory[slot])
            inventory[slot] = ItemStack.EMPTY
        }
    }

    override fun remove(reason: RemovalReason) {
        val world = level() as? ServerLevel
        if (world != null) {
            if (reason.shouldDestroy()) {
                MinerTickets.release(world, uuid)
                MinerOwners.forget(world, ownerId, owner(), uuid)
                base()?.unlink(uuid)
            } else if (reason != RemovalReason.UNLOADED_TO_CHUNK && reason != RemovalReason.UNLOADED_WITH_PLAYER) MinerTickets.release(world, uuid)
        }
        super.remove(reason)
    }

    override fun addAdditionalSaveData(tag: CompoundTag) {
        tag.put("Items", inventory.serializeNBT(registryAccess()))
        tag.putInt("sindex", serverIndex)
        tag.putInt("Energy", energyLevel)
        tag.putFloat("EnergyDebt", energyDebt)
        tag.putLong("Base", posBase.asLong())
        posTarget?.let { tag.putLong("Target", it.asLong()) }
        waypointBase?.let { tag.putLong("WBase", it.asLong()) }
        tag.putInt("BaseFacing", baseFacing.get3DDataValue())
        tag.putInt("AIState", aiState.id)
        tag.putInt("ResumeState", resumeState.id)
        tag.putInt("Facing", facingAI.get3DDataValue())
        tag.putLongArray("WayPoints", wayPoints.map(BlockPos::asLong))
        tag.putLongArray("MinePoints", minePoints.map(BlockPos::asLong))
        minePointCurrent?.let { tag.putLong("MinePointCurrent", it.asLong()) }
        ownerId?.let { tag.putUUID("Owner", it) }
        tag.putDouble("speedup", speedup)
        tag.putInt("pathBlockedCount", pathBlockedCount)
        tag.putBoolean("spawnedInCreative", spawnedInCreative)
        tag.putInt("MineCount", mineCount)
        tag.putInt("InventoryDrops", inventoryDrops)
        tag.putInt("FailMessages", givenFailMessage)
        tag.putFloat("TargetYaw", targetYaw)
        tag.putFloat("TargetPitch", targetPitch)
        tag.putInt("StateTime", timeInCurrentState)
        tag.putFloat("ShipDamage", shipDamage)
    }

    override fun readAdditionalSaveData(tag: CompoundTag) {
        inventory.deserializeNBT(registryAccess(), tag.getCompound("Items"))
        serverIndex = tag.getInt("sindex")
        energyLevel = tag.getInt("Energy")
        energyDebt = tag.getFloat("EnergyDebt")
        posBase = BlockPos.of(tag.getLong("Base"))
        posTarget = if (tag.contains("Target")) BlockPos.of(tag.getLong("Target")) else null
        waypointBase = if (tag.contains("WBase")) BlockPos.of(tag.getLong("WBase")) else null
        baseFacing = Direction.from3DDataValue(tag.getInt("BaseFacing"))
        aiState = MinerState.of(tag.getInt("AIState"))
        resumeState = MinerState.of(tag.getInt("ResumeState"))
        facingAI = Direction.from3DDataValue(tag.getInt("Facing"))
        lastFacing = null
        wayPoints.clear()
        wayPoints.addAll(tag.getLongArray("WayPoints").map(BlockPos::of))
        minePoints.clear()
        minePoints.addAll(tag.getLongArray("MinePoints").map(BlockPos::of))
        minePointCurrent = if (tag.contains("MinePointCurrent")) BlockPos.of(tag.getLong("MinePointCurrent")) else null
        ownerId = if (tag.hasUUID("Owner")) tag.getUUID("Owner") else null
        speedup = if (tag.contains("speedup")) tag.getDouble("speedup") else if (inAsteroids) SPEEDUP * 1.6 else SPEEDUP
        pathBlockedCount = tag.getInt("pathBlockedCount")
        spawnedInCreative = tag.getBoolean("spawnedInCreative")
        mineCount = tag.getInt("MineCount")
        inventoryDrops = tag.getInt("InventoryDrops")
        givenFailMessage = tag.getInt("FailMessages")
        targetYaw = tag.getFloat("TargetYaw")
        targetPitch = tag.getFloat("TargetPitch")
        timeInCurrentState = tag.getInt("StateTime")
        shipDamage = tag.getFloat("ShipDamage")
        entityData.set(STATE, aiState.id)
    }

    companion object {
        val MAX_ENERGY = gj(12000)
        val RETURN_ENERGY = gj(1000)
        const val BASE_SPEED = 0.022
        const val ROT_SPEED = 1.5f
        const val SPEEDUP = 2.5
        private val STATE = SynchedEntityData.defineId(AstroMiner::class.java, EntityDataSerializers.INT)
        private val ENERGY = SynchedEntityData.defineId(AstroMiner::class.java, EntityDataSerializers.INT)
        private val TARGET_YAW = SynchedEntityData.defineId(AstroMiner::class.java, EntityDataSerializers.FLOAT)
        private val TARGET_PITCH = SynchedEntityData.defineId(AstroMiner::class.java, EntityDataSerializers.FLOAT)
        private val MINED = SynchedEntityData.defineId(AstroMiner::class.java, EntityDataSerializers.INT)
        private val BASE = SynchedEntityData.defineId(AstroMiner::class.java, EntityDataSerializers.BLOCK_POS)
        private val LASERS = SynchedEntityData.defineId(AstroMiner::class.java, EntityDataSerializers.COMPOUND_TAG)

        fun docked(base: MinerBase, player: ServerPlayer) = AstroMiner(MinerFeature.MINER.get(), player.level()).apply {
            controllingPlayer = player
            ownerId = player.uuid
            spawnedInCreative = player.isCreative
            posBase = base.blockPos
            waypointBase = base.blockPos.offset(1, 1, 1).relative(base.facing)
            waypointBase?.let { setPos(it.x.toDouble(), it.y - 1.0, it.z.toDouble()) }
            baseFacing = base.facing
            facingAI = baseFacing
            lastFacing = baseFacing
            targetYaw = baseFacing.minerYaw()
            yRot = targetYaw
            targetPitch = 0f
            aiState = MinerState.ATBASE
            speedup = if (inAsteroids) SPEEDUP * 2.2 else SPEEDUP
            updateBoundingBox()
        }

        private val X_FIRST = listOf(Direction.Axis.X, Direction.Axis.Y, Direction.Axis.Z)
        private val Z_FIRST = listOf(Direction.Axis.Z, Direction.Axis.Y, Direction.Axis.X)

        private fun headOffsets(direction: Direction) = when (direction.axis) {
            Direction.Axis.Y -> HEAD_Y
            Direction.Axis.Z -> HEAD_Z
            Direction.Axis.X -> HEAD_X
        }

        private val HEAD_Y = listOf(
            BlockPos(0, 0, 0), BlockPos(1, 0, 0), BlockPos(1, 0, -1), BlockPos(0, 0, -1),
            BlockPos(0, 0, -2), BlockPos(-1, 0, -2), BlockPos(-1, 0, -1), BlockPos(-2, 0, -1),
            BlockPos(-2, 0, 0), BlockPos(-1, 0, 0), BlockPos(-1, 0, 1), BlockPos(0, 0, 1),
        )
        private val HEAD_Z = listOf(
            BlockPos(0, -2, 0), BlockPos(-1, -2, 0), BlockPos(0, -1, 0), BlockPos(-1, -1, 0),
            BlockPos(1, -1, 0), BlockPos(-2, -1, 0), BlockPos(1, 0, 0), BlockPos(-2, 0, 0),
            BlockPos(0, 0, 0), BlockPos(-1, 0, 0), BlockPos(0, 1, 0), BlockPos(-1, 1, 0),
        )
        private val HEAD_X = listOf(
            BlockPos(0, -2, -1), BlockPos(0, -1, 0), BlockPos(0, -1, -1), BlockPos(0, -1, 1),
            BlockPos(0, -1, -2), BlockPos(0, 0, 1), BlockPos(0, 0, -2), BlockPos(0, 0, -1),
            BlockPos(0, -2, 0), BlockPos(0, 1, -1), BlockPos(0, 0, 0), BlockPos(0, 1, 0),
        )
    }
}
