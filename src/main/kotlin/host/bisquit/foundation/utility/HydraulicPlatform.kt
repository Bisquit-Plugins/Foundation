package host.bisquit.foundation.utility

import host.bisquit.foundation.content.core.blocks.PlatformCorner
import host.bisquit.foundation.space.celestialBody
import net.minecraft.core.BlockPos
import net.minecraft.core.HolderGetter
import net.minecraft.nbt.CompoundTag
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.EnumProperty
import net.minecraft.world.level.redstone.Orientation
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.EntityCollisionContext
import net.minecraft.world.phys.shapes.Shapes
import java.util.WeakHashMap
import kotlin.math.abs
import kotlin.math.sign

class HydraulicPlatformBlock(properties: Properties) : UtilityBlock(properties, UtilityRegistries.PLATFORM) {
    init { registerDefaultState(stateDefinition.any().setValue(CORNER, PlatformCorner.NONE)) }
    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) { builder.add(CORNER) }
    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) = SHAPE
    override fun getCollisionShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) =
        if ((context as? EntityCollisionContext)?.entity.let { it is Player && !it.level().isClientSide && PlatformBlockEntity.riding(it) }) Shapes.empty()
        else SHAPE
    override fun neighborChanged(state: BlockState, level: Level, pos: BlockPos, block: Block, orientation: Orientation?, moving: Boolean) {
        (level.getBlockEntity(pos) as? PlatformBlockEntity)?.revalidate()
    }

    companion object {
        val CORNER: EnumProperty<PlatformCorner> = EnumProperty.create("corner", PlatformCorner::class.java)
        private val SHAPE = box(0.0, 6.0, 0.0, 16.0, 14.0, 16.0)
    }
}

/** The northwest corner owns movement; the other three corners retain their own block entities. */
class PlatformBlockEntity(pos: BlockPos, state: BlockState) : UtilityBlockEntity(UtilityRegistries.PLATFORM.get(), pos, state) {
    var movingY = 0f
        private set
    var moving = false
        private set
    var lit = false
        private set
    var errorTicks = 0
        private set
    private var rider: Player? = null
    private var destination: BlockPos? = null
    private var velocity = 0.0
    private var ticks = 0
    private var validate = true
    private var sneaking = emptyList<Player>()

    val corner get() = blockState.getValue(HydraulicPlatformBlock.CORNER)
    private fun origin() = worldPosition.offset(if (corner == PlatformCorner.NE || corner == PlatformCorner.SE) -1 else 0, 0,
        if (corner == PlatformCorner.SW || corner == PlatformCorner.SE) -1 else 0)

    /** Formation and integrity are checked after loading and neighbour changes; the northwest corner also rechecks once a second. */
    fun revalidate() { validate = true }

    override fun tick() {
        val level = level ?: return
        if (level.isClientSide) return
        if (validate || corner == PlatformCorner.NW && ++ticks % 20 == 0) {
            validate = false
            if (corner == PlatformCorner.NONE) form()
            else if (!intact(origin())) {
                reset()
                return
            }
        }
        if (corner != PlatformCorner.NW) return
        if (errorTicks > 0) { errorTicks--; if (errorTicks == 0) sync() }
        val player = rider
        if (player != null) {
            move(player)
            return
        }
        val players = level.players().filter { inCenter(it) }
        if (lit != players.isNotEmpty()) { lit = players.isNotEmpty(); sync() }
        val previous = sneaking
        sneaking = players.filter { it.isShiftKeyDown }
        sneaking.firstOrNull { it !in previous && !riding(it) }?.let { start(it, -1) }
    }

    private fun form() {
        val level = level ?: return
        for (dx in -1..0) for (dz in -1..0) {
            val main = worldPosition.offset(dx, 0, dz)
            val positions = corners(main)
            if (positions.all { (pos, _) ->
                level.hasChunkAt(pos) && level.getBlockState(pos)
                    .let { it.block is HydraulicPlatformBlock && it.getValue(HydraulicPlatformBlock.CORNER) == PlatformCorner.NONE } &&
                    level.getBlockState(pos.above()).block !is HydraulicPlatformBlock && level.getBlockState(pos.below()).block !is HydraulicPlatformBlock
            }) {
                positions.forEach { (pos, corner) -> level.setBlockAndUpdate(pos, level.getBlockState(pos).setValue(HydraulicPlatformBlock.CORNER, corner)) }
                return
            }
        }
    }

    private fun intact(main: BlockPos): Boolean {
        val level = level ?: return false
        return corners(main).all { (pos, corner) ->
            !level.hasChunkAt(pos) || level.getBlockState(pos)
                .let { it.block is HydraulicPlatformBlock && it.getValue(HydraulicPlatformBlock.CORNER) == corner }
        }
    }

    private fun reset() {
        val level = level ?: return
        stop()
        corners(origin()).forEach { (pos, _) ->
            if (!level.hasChunkAt(pos)) return@forEach
            val state = level.getBlockState(pos)
            if (state.block is HydraulicPlatformBlock) level.setBlockAndUpdate(pos, state.setValue(HydraulicPlatformBlock.CORNER, PlatformCorner.NONE))
        }
    }

    fun inCenter(player: Player): Boolean {
        val p = worldPosition
        return !player.isPassenger && !player.isSpectator && player.isAlive && player.boundingBox.intersects(
            AABB(p.x + 0.9, p.y + 0.75, p.z + 0.9, p.x + 1.1, p.y + 1.85, p.z + 1.1))
    }

    fun start(player: Player, direction: Int): Boolean {
        val level = level ?: return false
        if (level.isClientSide || direction !in listOf(-1,
            1) || corner != PlatformCorner.NW || !inCenter(player) || riding(player) || rider != null) return false
        for (distance in 1 until 16) {
            val target = worldPosition.above(distance * direction)
            if (level.isOutsideBuildHeight(target) || corners(target).any { !level.hasChunkAt(it.first) }) return false
            val states = corners(target).map { (pos, _) -> level.getBlockState(pos) }
            val platform = states.any { it.block is HydraulicPlatformBlock }
            if (platform) {
                if (!intact(target) || states.any { it.getValue(HydraulicPlatformBlock.CORNER) == PlatformCorner.NONE } || obstructed(player, target)) break
                destination = target.immutable()
                rider = player
                riders[player] = this
                velocity = 0.0
                moving = true
                movingY = 0f
                player.deltaMovement = Vec3.ZERO
                sync()
                return true
            }
            if (states.any { it.isCollisionShapeFullBlock(level, target) }) break
        }
        errorTicks = 16
        sync()
        return false
    }

    private fun obstructed(player: Player, target: BlockPos): Boolean {
        val level = level ?: return true
        val low = minOf(worldPosition.y, target.y) + 0.875
        val high = maxOf(worldPosition.y, target.y) + 0.875 + player.bbHeight
        val volume = AABB(worldPosition.x + 1 - 9 / 16.0, low, worldPosition.z + 1 - 9 / 16.0,
            worldPosition.x + 1 + 9 / 16.0, high, worldPosition.z + 1 + 9 / 16.0)
        return BlockPos.betweenClosed(BlockPos.containing(volume.minX, volume.minY, volume.minZ), BlockPos.containing(volume.maxX, volume.maxY,
            volume.maxZ)).any { pos ->
            val state = level.getBlockState(pos)
            state.block !is HydraulicPlatformBlock && state.getCollisionShape(level, pos).toAabbs().any { it.move(pos).intersects(volume) }
        }
    }

    private fun move(player: Player) {
        val target = destination ?: return stop()
        val level = level ?: return stop()
        if (!player.isAlive || player.level() !== level || player.isPassenger || !intact(target) || !intact(worldPosition)) return stop()
        val targetY = target.y + if (target.y > worldPosition.y) 0.885
            else if (level.celestialBody?.value()?.environment?.zeroGravity == true) 0.97 else 0.875
        val delta = targetY - player.y + 0.03
        if (abs(delta) < 0.04) {
            player.teleportTo(player.x, targetY, player.z)
            stop()
            return
        }
        val wanted = sign(delta) * if (abs(delta) < 1.0 + 8 * velocity * velocity) 0.08 else 0.45
        velocity += (wanted - velocity).coerceIn(-0.036, 0.036)
        val step = if (abs(velocity) > abs(targetY - player.y)) targetY - player.y else velocity
        player.teleportTo(player.x, player.y + step, player.z)
        player.deltaMovement = Vec3.ZERO
        player.fallDistance = 0.0
        movingY = (player.y - worldPosition.y - 0.875).toFloat()
        sync()
    }

    private fun stop() {
        rider?.let { riders.remove(it); it.fallDistance = 0.0 }
        rider = null
        destination = null
        moving = false
        movingY = 0f
        sync()
    }

    override fun broken() = reset()
    override fun getUpdateTag(registries: HolderGetter.Provider) = CompoundTag().apply {
        putBoolean("Moving", moving)
        putFloat("MovingY", movingY)
        putBoolean("Lit", lit)
        putInt("Error", errorTicks)
    }

    override fun setRemoved() {
        if (level?.isClientSide == false) stop()
        super.setRemoved()
    }
    override fun saveAdditional(output: ValueOutput) {
        super.saveAdditional(output)
        output.putBoolean("Moving", moving)
        output.putFloat("MovingY", movingY)
        output.putBoolean("Lit", lit)
        output.putInt("Error", errorTicks)
    }
    override fun loadAdditional(input: ValueInput) {
        super.loadAdditional(input)
        if (level?.isClientSide == true) {
            moving = input.getBooleanOr("Moving", false)
            movingY = input.getFloatOr("MovingY", 0f)
        }
        lit = input.getBooleanOr("Lit", false)
        errorTicks = input.getIntOr("Error", 0)
    }

    companion object {
        /** Server players only; the client's collision check never reads it, so it stays on the server thread. */
        private val riders = WeakHashMap<Player, PlatformBlockEntity>()
        fun riding(player: Player) = riders.containsKey(player)
        fun corners(main: BlockPos) = listOf(main to PlatformCorner.NW, main.east() to PlatformCorner.NE, main.south() to PlatformCorner.SW,
            main.east().south() to PlatformCorner.SE)
        fun under(player: Player): PlatformBlockEntity? {
            val p = player.blockPosition()
            return BlockPos.betweenClosed(p.offset(-1, -1, -1), p.offset(0, 0, 0)).firstNotNullOfOrNull { pos ->
                player.level().takeIf { it.hasChunkAt(pos) }?.let { it.getBlockEntity(pos) as? PlatformBlockEntity }
                    ?.takeIf { it.corner == PlatformCorner.NW && it.inCenter(player) }
            }
        }
    }
}
