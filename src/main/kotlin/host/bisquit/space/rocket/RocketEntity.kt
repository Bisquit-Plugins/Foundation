package host.bisquit.space.rocket

import host.bisquit.space.admin.AdminConfig
import host.bisquit.space.BisquitSpace
import host.bisquit.space.fluid.SpaceFluids
import host.bisquit.space.player.GearSlot
import host.bisquit.space.player.PlayerGear
import host.bisquit.space.rocket.client.RocketClient
import host.bisquit.space.space.celestialBody
import net.minecraft.core.BlockPos
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.Registries
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.network.syncher.EntityDataAccessor
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.util.Mth
import net.minecraft.world.ContainerHelper
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.SimpleContainer
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.damagesource.DamageType
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityDimensions
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.MoverType
import net.minecraft.world.entity.Pose
import net.minecraft.world.entity.player.Player
import net.minecraft.world.entity.vehicle.DismountHelper
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.ItemContainerContents
import net.minecraft.world.level.Level
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler
import net.neoforged.neoforge.fluids.capability.templates.FluidTank
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * A crewed rocket of any [RocketTier]. Its identity is the rocket item it was placed from ([item]); tier, cargo size
 * and the item it drops all follow from that.
 *
 * Placed on a pad it is [Phase.IDLE]. A rider's launch key ignites it ([ignite]); after a 20 second countdown it
 * launches, takes its pad along and climbs. Above the body's exit height it stops, holds its passengers and posts
 * [RocketLeftAtmosphereEvent] once; whatever handles that event decides what happens next.
 */
class RocketEntity(type: EntityType<RocketEntity>, level: Level) : Entity(type, level) {
    enum class Phase { IDLE, IGNITED, LAUNCHED, EXITED }

    val fuelTank = FuelTank()
    var cargo = SimpleContainer(0)
        private set

    /** The pads this rocket took with it at launch, to hand back where it lands. */
    var launchPad: ItemStack = ItemStack.EMPTY
        private set

    var timeSinceLaunch = 0
        private set

    /** Client-side shake of the model, as 1.12's `rollAmplitude`. */
    var rollAmplitude = 0
        private set

    private var damage = 0f
    private var launchCooldown = 0
    private var chatCooldown = 0
    private var warnedNoParachute = false
    private var exitPosted = false

    val item: ItemStack get() = entityData.get(ITEM)
    val tier: RocketTier get() = (item.item as? RocketItem)?.tier ?: RocketTier.TIER_1
    val engine: RocketEngine get() = item.getOrDefault(RocketFeature.engine.get(), RocketEngine.FUEL_ENGINE)
    val fuel: Int get() = entityData.get(FUEL)
    val countdown: Int get() = entityData.get(COUNTDOWN)
    var phase: Phase
        get() = Phase.entries[entityData.get(PHASE).toInt()]
        private set(value) = entityData.set(PHASE, value.ordinal.toByte())
    val launched get() = phase >= Phase.LAUNCHED

    /** Fuel as a fraction of capacity, in whole percent. */
    val fuelPercent get() = fuel * 100 / tier.fuelCapacity

    override fun defineSynchedData(builder: SynchedEntityData.Builder) {
        builder.define(ITEM, ItemStack.EMPTY).define(PHASE, 0.toByte()).define(FUEL, 0).define(COUNTDOWN, COUNTDOWN_TICKS)
    }

    override fun onSyncedDataUpdated(key: EntityDataAccessor<*>) {
        super.onSyncedDataUpdated(key)
        if (key == ITEM) fitToItem()
    }

    private fun fitToItem() {
        refreshDimensions()
        fuelTank.setCapacity(tier.fuelCapacity)
        val size = (item.item as? RocketItem)?.cargoSlots ?: 0
        if (cargo.containerSize != size) cargo = SimpleContainer(size)
    }

    /** Becomes the rocket [stack] describes: its tier, fuel, cargo and engine. */
    fun load(stack: ItemStack) {
        val rocket = stack.item as? RocketItem ?: return
        entityData.set(ITEM, ItemStack(rocket).apply {
            if (rocket.tier.hasEngine) set(RocketFeature.engine.get(), stack.getOrDefault(RocketFeature.engine.get(), RocketEngine.FUEL_ENGINE))
        })
        fitToItem()
        val fuel = if (rocket.prefueled) tier.fuelCapacity else stack.getOrDefault(RocketFeature.fuel.get(), 0)
        fuelTank.fluid = if (fuel > 0) FluidStack(SpaceFluids.FUEL.source.get(), fuel) else FluidStack.EMPTY
        syncFuel()
        stack.get(DataComponents.CONTAINER)?.copyInto(cargo.items)
    }

    /** This rocket as an item carrying its fuel, cargo and engine; [load] or [RocketItem.create] turn it back. */
    fun toItemStack(): ItemStack = item.copy().apply {
        if (fuel > 0) set(RocketFeature.fuel.get(), fuel)
        if (!cargo.isEmpty) set(DataComponents.CONTAINER, ItemContainerContents.fromItems(cargo.items))
    }

    override fun getDimensions(pose: Pose): EntityDimensions = EntityDimensions.fixed(tier.width, tier.height)

    override fun getTypeName(): Component = if (item.isEmpty) super.getTypeName() else item.hoverName

    override fun tick() {
        super.tick()
        passengers.forEach { it.resetFallDistance() }
        if (damage > 0) damage--
        if (rollAmplitude > 0) rollAmplitude--
        if (phase == Phase.IGNITED || phase == Phase.LAUNCHED) rollAmplitude = max(rollAmplitude, 5)
        if (phase == Phase.LAUNCHED) timeSinceLaunch++ else if (phase != Phase.EXITED) timeSinceLaunch = 0

        deltaMovement = if (phase == Phase.LAUNCHED) flightMotion() else Vec3.ZERO
        if (phase == Phase.LAUNCHED) move(MoverType.SELF, deltaMovement)

        if (level().isClientSide) {
            if (FMLEnvironment.dist.isClient) RocketClient.tick(this)
            return
        }
        if (launchCooldown > 0) launchCooldown--
        if (chatCooldown > 0) chatCooldown--
        when (phase) {
            Phase.IDLE -> entityData.set(COUNTDOWN, COUNTDOWN_TICKS)
            Phase.IGNITED -> {
                entityData.set(COUNTDOWN, countdown - 1)
                if (countdown <= 0) launch()
            }
            Phase.LAUNCHED -> {
                burnFuel()
                if (timeSinceLaunch > 50 && onGround()) crash()
                else if (y > exitHeight) phase = Phase.EXITED
            }
            Phase.EXITED -> if (!exitPosted) {
                exitPosted = true
                NeoForge.EVENT_BUS.post(RocketLeftAtmosphereEvent(this))
            }
        }
        if ((phase == Phase.IGNITED || phase == Phase.LAUNCHED) && fuel > 0 && random.nextInt(5) == 0) scorchExhaust()
        if (y < level().minBuildHeight - 64) discard()
    }

    private val exitHeight get() = level().celestialBody?.value()?.destination?.exitHeight ?: 1200

    private val inVacuum get() = level().celestialBody?.value()?.environment?.atmosphere?.gases?.isEmpty() == true

    /** 1.12's flight loop: thrust ramps up along the pitch, a pitched rocket drifts sideways, an empty tank falls. */
    private fun flightMotion(): Vec3 {
        val yaw = Math.toRadians(yRot.toDouble())
        val drift = 50 * sin(Math.toRadians(xRot * 0.01))
        val vertical = if (fuel > 0) {
            val speed = if (tier.hasEngine) engine.speed else 1.0
            val ramp = timeSinceLaunch / 150.0
            val d = if (inVacuum) min(ramp * 1.2 * speed, tier.maxSpeedVacuum * speed) else min(ramp * speed, tier.maxSpeed * speed)
            if (d != 0.0) d * tier.thrust * cos(Math.toRadians(xRot.toDouble())) else deltaMovement.y
        } else deltaMovement.y - abs(sin(timeSinceLaunch / 1000.0)) / 20
        return Vec3(-cos(yaw) * drift, vertical, -sin(yaw) * drift)
    }

    private fun burnFuel() {
        if (fuel <= 0) return
        val usage = level().celestialBody?.value()?.destination?.fuelUsage?.takeIf { it > 0 } ?: 1f
        if (timeSinceLaunch % max(1, floor(tier.burnInterval / usage).toInt()) == 0) {
            fuelTank.drain(tier.burn * AdminConfig.rocketFuelFactor.get(), IFluidHandler.FluidAction.EXECUTE)
        }
    }

    /** Living things in the flame catch fire; the rider sits above it. */
    private fun scorchExhaust() {
        val flame = AABB(x - 1.5, y - 3.5, z - 1.5, x + 1.5, y + 0.5, z + 1.5)
        level().getEntitiesOfClass(LivingEntity::class.java, flame) { !it.fireImmune() && !hasPassenger(it) }.forEach { it.igniteForSeconds(3f) }
    }

    /**
     * The launch key, pressed by [player] riding this rocket. Needs fuel; without a parachute the first press only
     * warns. Returns whether the countdown started.
     */
    fun ignite(player: Player): Boolean {
        if (phase != Phase.IDLE) return false
        if (fuel <= 0) {
            if (chatCooldown == 0) {
                player.sendSystemMessage(Component.translatable("gui.bisquitspace.rocket.no_fuel"))
                chatCooldown = 250
            }
            return false
        }
        val parachute = player is ServerPlayer && GearSlot.PARACHUTE.accepts(PlayerGear.inventory(player).getItem(GearSlot.PARACHUTE.ordinal))
        if (parachute || warnedNoParachute) {
            if (launchCooldown > 0) return false
            warnedNoParachute = false
            phase = Phase.IGNITED
            return true
        }
        if (chatCooldown == 0) {
            player.sendSystemMessage(Component.translatable("gui.bisquitspace.rocket.no_parachute"))
            chatCooldown = 80
            warnedNoParachute = true
        }
        return false
    }

    private fun launch() {
        if (level().celestialBody == null) {
            phase = Phase.IDLE
            (firstPassenger as? Player)?.sendSystemMessage(Component.translatable("gui.bisquitspace.rocket.no_gyroscope"))
            return
        }
        phase = Phase.LAUNCHED
        val base = blockPosition()
        val pad = (-3..1).firstNotNullOfOrNull { dy -> PadKind.padAt(level(), base.offset(0, dy, 0)) }
        if (pad != null && tier.accepts(pad.first)) {
            level().removeBlock(pad.second, false)
            launchPad = pad.first.padItems
        }
        playSound(SoundEvents.ITEM_PICKUP, 0.2f, ((random.nextFloat() - random.nextFloat()) * 0.7f + 1f) * 2f)
    }

    private fun crash() {
        val source = damageSources().source(CRASH, this)
        passengers.forEach { it.hurt(source, 81f) }
        if (!AdminConfig.disableRocketExplosion.get()) level().explode(this, x, y, z, 5f, Level.ExplosionInteraction.TNT)
        discard()
    }

    /** Skips the countdown; for tests. */
    internal fun launchNow() = launch()

    /** The pad under an unlaunched rocket was broken: the rocket drops as its item. */
    fun onPadDestroyed() {
        if (launched || isRemoved) return
        ejectPassengers()
        spawnAtLocation(toItemStack())
        discard()
    }

    override fun hurt(source: DamageSource, amount: Float): Boolean {
        if (level().isClientSide || isRemoved) return true
        val attacker = source.entity
        if (isInvulnerableTo(source) || y > 300 || phase == Phase.EXITED || attacker is LivingEntity && attacker !is Player) return false
        level().broadcastEntityEvent(this, HURT_EVENT)
        markHurt()
        damage += amount * 10
        val creative = attacker is Player && attacker.abilities.instabuild
        if (creative || damage > 90) {
            ejectPassengers()
            if (!creative) spawnAtLocation(toItemStack())
            discard()
        }
        return true
    }

    override fun handleEntityEvent(id: Byte) {
        if (id == HURT_EVENT) rollAmplitude = 10 else super.handleEntityEvent(id)
    }

    override fun interact(player: Player, hand: InteractionHand): InteractionResult {
        if (hand != InteractionHand.MAIN_HAND || launched) return InteractionResult.PASS
        if (!level().isClientSide) {
            if (hasPassenger(player)) player.stopRiding() else player.startRiding(this)
        }
        return InteractionResult.sidedSuccess(level().isClientSide)
    }

    override fun canAddPassenger(passenger: Entity) = passengers.isEmpty() && !launched

    override fun shouldRiderSit() = false

    override fun getPassengerAttachmentPoint(passenger: Entity, dimensions: EntityDimensions, scale: Float) =
        Vec3(0.0, tier.riderOffset + 0.25, 0.0)

    /** The rider shakes along with an ignited rocket. */
    override fun positionRider(passenger: Entity, move: Entity.MoveFunction) {
        val seat = getPassengerRidingPosition(passenger).subtract(passenger.getVehicleAttachmentPoint(this))
        val shake = if (phase == Phase.IGNITED || phase == Phase.LAUNCHED) (random.nextInt(3) - 2) / (37.0 - 5 * max(tier.tier, 5)) else 0.0
        move.accept(passenger, seat.x + shake, seat.y, seat.z + shake)
    }

    override fun getDismountLocationForPassenger(passenger: LivingEntity): Vec3 {
        val ground = BlockPos.containing(x, y, z)
        val reach = bbWidth / 2 + 1
        for (side in listOf(Vec3(1.0, 0.0, 0.0), Vec3(-1.0, 0.0, 0.0), Vec3(0.0, 0.0, 1.0), Vec3(0.0, 0.0, -1.0))) {
            val spot = BlockPos.containing(x + side.x * reach, y, z + side.z * reach)
            DismountHelper.findSafeDismountLocation(passenger.type, level(), spot, true)?.let { return it }
        }
        return Vec3.atBottomCenterOf(ground)
    }

    /** The rider steers its own rocket, so server rotation updates must not undo the turn it just made. */
    override fun lerpTo(x: Double, y: Double, z: Double, yRot: Float, xRot: Float, steps: Int) {
        setPos(x, y, z)
        if (passengers.none { it is Player && it.isLocalPlayer }) setRot(yRot, xRot)
    }

    fun steer(yaw: Float, pitch: Float) {
        yRot = yaw
        xRot = Mth.clamp(pitch, -90f, 90f)
    }

    override fun isPickable() = !isRemoved

    override fun isPushable() = false

    override fun canBeCollidedWith() = false

    override fun getPickResult(): ItemStack = ItemStack(item.item)

    override fun shouldRenderAtSqrDistance(distance: Double): Boolean {
        val range = bbHeight * 64.0 * 5
        return distance < range * range
    }

    override fun readAdditionalSaveData(tag: CompoundTag) {
        val registries = registryAccess()
        ItemStack.parseOptional(registries, tag.getCompound("Item")).takeIf { !it.isEmpty }?.let { entityData.set(ITEM, it) }
        fitToItem()
        phase = Phase.entries.getOrElse(tag.getInt("Phase")) { Phase.IDLE }
        entityData.set(COUNTDOWN, if (tag.contains("Countdown")) tag.getInt("Countdown") else COUNTDOWN_TICKS)
        timeSinceLaunch = tag.getInt("TimeSinceLaunch")
        fuelTank.readFromNBT(registries, tag.getCompound("Fuel"))
        syncFuel()
        ContainerHelper.loadAllItems(tag, cargo.items, registries)
        launchPad = ItemStack.parseOptional(registries, tag.getCompound("LaunchPad"))
    }

    override fun addAdditionalSaveData(tag: CompoundTag) {
        val registries = registryAccess()
        tag.put("Item", item.saveOptional(registries))
        tag.putInt("Phase", phase.ordinal)
        tag.putInt("Countdown", countdown)
        tag.putInt("TimeSinceLaunch", timeSinceLaunch)
        tag.put("Fuel", fuelTank.writeToNBT(registries, CompoundTag()))
        ContainerHelper.saveAllItems(tag, cargo.items, registries)
        tag.put("LaunchPad", launchPad.saveOptional(registries))
    }

    private fun syncFuel() {
        if (!level().isClientSide) entityData.set(FUEL, fuelTank.fluidAmount)
    }

    /** Takes rocket fuel of either kind and always stores it as [SpaceFluids.FUEL]. */
    inner class FuelTank : FluidTank(RocketTier.TIER_1.fuelCapacity, ::isFuel) {
        override fun fill(resource: FluidStack, action: IFluidHandler.FluidAction): Int =
            if (isFuel(resource)) super.fill(FluidStack(SpaceFluids.FUEL.source.get(), resource.amount), action) else 0

        override fun onContentsChanged() = syncFuel()
    }

    companion object {
        const val COUNTDOWN_TICKS = 400
        private const val HURT_EVENT: Byte = 60
        private val ITEM: EntityDataAccessor<ItemStack> = SynchedEntityData.defineId(RocketEntity::class.java, EntityDataSerializers.ITEM_STACK)
        private val PHASE: EntityDataAccessor<Byte> = SynchedEntityData.defineId(RocketEntity::class.java, EntityDataSerializers.BYTE)
        private val FUEL: EntityDataAccessor<Int> = SynchedEntityData.defineId(RocketEntity::class.java, EntityDataSerializers.INT)
        private val COUNTDOWN: EntityDataAccessor<Int> = SynchedEntityData.defineId(RocketEntity::class.java, EntityDataSerializers.INT)
        val CRASH: ResourceKey<DamageType> = ResourceKey.create(Registries.DAMAGE_TYPE, BisquitSpace.id("spaceship_crash"))

        fun isFuel(stack: FluidStack) = stack.fluid.isSame(SpaceFluids.FUEL.source.get()) || stack.fluid.isSame(SpaceFluids.FUEL_GC.source.get())
    }
}
