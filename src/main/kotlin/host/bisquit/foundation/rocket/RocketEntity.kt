package host.bisquit.foundation.rocket

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.logistics.AutoLaunch
import host.bisquit.foundation.logistics.CargoVehicle
import host.bisquit.foundation.logistics.cargoFull
import host.bisquit.foundation.player.GearSlot
import host.bisquit.foundation.player.PlayerGear
import host.bisquit.foundation.rocket.client.RocketClient
import host.bisquit.foundation.space.celestialBody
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
 * A rocket of any [RocketTier]. Its identity is the rocket item it was placed from ([item]); tier, cargo size
 * and the item it drops all follow from that.
 *
 * Placed on a pad it is [Phase.IDLE]. A pilot's launch key ([ignite]) or controller starts its tier's countdown.
 * It launches, takes its pad unless the controller retains it, and climbs. Above the body's exit height it stops and posts
 * [RocketLeftAtmosphereEvent] once; whatever handles that event decides what happens next.
 */
class RocketEntity(type: EntityType<RocketEntity>, level: Level) : Entity(type, level), CargoVehicle {
    enum class Phase { IDLE, IGNITED, LAUNCHED, EXITED, LANDING }

    val fuelTank = FuelTank()
    override var cargo = SimpleContainer(0)
        private set

    /** The pads this rocket took with it at launch, to hand back where it lands. */
    var launchPad: ItemStack = ItemStack.EMPTY
        private set

    var timeSinceLaunch = 0
        private set

    var rollAmplitude = 0
        private set

    private var damage = 0f
    private var launchCooldown = 0
    private var chatCooldown = 0
    private var warnedNoParachute = false
    private var exitPosted = false
    var destination: RocketDestination? = null
        private set
    private var autoLaunch: AutoLaunch? = null
    private var autoLaunchCountdown = 0
    private var launchController: BlockPos? = null
    private var retainPad = false
    var cargoLaunchStatus = 0
        private set
    var cargoLaunchDelay = 0
        private set

    /** Override only the atmosphere boundary in short flight game tests. */
    internal var testExitHeight: Int? = null

    val item: ItemStack get() = entityData.get(ITEM)
    val tier: RocketTier get() = (item.item as? RocketItem)?.tier ?: RocketTier.TIER_1
    /** A cargo-only rocket: no pilot, launched by its own button or a launch controller. */
    val unmanned get() = (item.item as? RocketItem)?.cargoOnly ?: false
    /** Ticks between ignition and lift-off; nobody aboard needs time to brace. */
    val preLaunchTicks get() = if (unmanned) 20 else 400
    val model get() = (item.item as? RocketItem)?.model ?: tier.model
    val engine: RocketEngine get() = item.getOrDefault(RocketFeature.engine.get(), RocketEngine.FUEL_ENGINE)
    val fuel: Int get() = entityData.get(FUEL)
    val countdown: Int get() = entityData.get(COUNTDOWN)
    var phase: Phase
        get() = Phase.entries[entityData.get(PHASE).toInt()]
        private set(value) = entityData.set(PHASE, value.ordinal.toByte())
    val launched get() = phase >= Phase.LAUNCHED

    /** Whether the engines are lit: counting down, climbing or landing, with fuel left. */
    val burning get() = fuel > 0 && (phase == Phase.IGNITED || phase == Phase.LAUNCHED || phase == Phase.LANDING)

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
        entityData.set(COUNTDOWN, preLaunchTicks)
        val fuel = stack.get(RocketFeature.fuel.get()) ?: if (rocket.prefueled) tier.fuelCapacity else 0
        fuelTank.fluid = if (fuel > 0) FluidStack(SpaceFluids.FUEL.source.get(), fuel) else FluidStack.EMPTY
        syncFuel()
        stack.get(DataComponents.CONTAINER)?.copyInto(cargo.items)
    }

    /** This rocket as an item carrying its fuel, cargo and engine; [load] or [RocketItem.create] turn it back. */
    fun toItemStack(): ItemStack = item.copy().apply {
        set(RocketFeature.fuel.get(), fuel)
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
        if (phase == Phase.LAUNCHED || phase == Phase.LANDING) timeSinceLaunch++ else if (phase != Phase.EXITED) timeSinceLaunch = 0

        deltaMovement = when (phase) {
            Phase.LAUNCHED -> flightMotion()
            Phase.LANDING -> landingMotion()
            else -> Vec3.ZERO
        }
        if (phase == Phase.LAUNCHED || phase == Phase.LANDING) move(MoverType.SELF, deltaMovement)

        if (level().isClientSide) {
            if (FMLEnvironment.getDist().isClient) RocketClient.tick(this)
            return
        }
        if (launchCooldown > 0) launchCooldown--
        if (chatCooldown > 0) chatCooldown--
        if (cargoLaunchDelay > 0 && --cargoLaunchDelay == 0 && cargoLaunchStatus == 3 && phase == Phase.IDLE) phase = Phase.IGNITED
        when (phase) {
            Phase.IDLE -> {
                entityData.set(COUNTDOWN, preLaunchTicks)
                tickAutomation()
            }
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
                val event = NeoForge.EVENT_BUS.post(RocketLeftAtmosphereEvent(this))
                if (event.waitingForChunk) exitPosted = false
            }
            Phase.LANDING -> tickLanding()
        }
        if ((phase == Phase.IGNITED || phase == Phase.LAUNCHED) && fuel > 0 && random.nextInt(5) == 0) scorchExhaust()
        if (y < level().minBuildHeight) discard()
    }

    private val exitHeight get() = testExitHeight ?: level().celestialBody?.value()?.destination?.exitHeight ?: 1200

    private val inVacuum get() = level().celestialBody?.value()?.environment?.atmosphere?.gases?.isEmpty() == true

    /** Thrust ramps up along the pitch, a pitched rocket drifts sideways, an empty tank falls. */
    internal fun flightMotion(): Vec3 {
        val yaw = Math.toRadians(yRot.toDouble())
        val drift = 50 * sin(Math.toRadians(xRot * 0.01))
        val vertical = if (fuel > 0) {
            val speed = when {
                tier == RocketTier.TIER_6 -> if (engine == RocketEngine.SUBLIGHT_ENGINE) 5.0 else 1.0
                tier.hasEngine -> engine.speed
                else -> 1.0
            }
            val ramp = timeSinceLaunch / 150.0
            val d = if (inVacuum) min(ramp * 1.2 * speed, tier.maxSpeedVacuum * speed) else min(ramp * speed, tier.maxSpeed * speed)
            val thrust = tier.thrust * if (tier == RocketTier.TIER_6) speed else 1.0
            if (d != 0.0) d * thrust * cos(Math.toRadians(xRot.toDouble())) else deltaMovement.y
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

    /** Living things in the flame catch fire; the pilot sits above it. */
    private fun scorchExhaust() {
        val flame = AABB(x - 1.5, y - 3.5, z - 1.5, x + 1.5, y + 0.5, z + 1.5)
        level().getEntitiesOfClass(LivingEntity::class.java, flame) { !it.fireImmune() && !hasPassenger(it) }.forEach { it.igniteForSeconds(3f) }
    }

    /**
     * The launch key, pressed by [player] riding this rocket. Needs fuel; without a parachute the first press only
     * warns. Returns whether the countdown started.
     */
    fun ignite(player: Player): Boolean {
        if (level().dimension().identifier().toString() in AdminConfig.disableRocketLaunchDimensions.get()) return false
        if (unmanned) return false
        if (phase != Phase.IDLE) return false
        if (fuel <= 0) {
            if (chatCooldown == 0) {
                player.sendSystemMessage(Component.translatable("gui.foundation.rocket.no_fuel"))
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
            player.sendSystemMessage(Component.translatable("gui.foundation.rocket.no_parachute"))
            chatCooldown = 80
            warnedNoParachute = true
        }
        return false
    }

    private fun launch() {
        if (level().celestialBody == null && testExitHeight == null) {
            phase = Phase.IDLE
            (firstPassenger as? Player)?.sendSystemMessage(Component.translatable("gui.foundation.rocket.no_gyroscope"))
            return
        }
        phase = Phase.LAUNCHED
        val base = blockPosition()
        val pad = (-3..1).firstNotNullOfOrNull { dy -> PadKind.padAt(level(), base.offset(0, dy, 0)) }
        if (!retainPad && pad != null && tier.accepts(pad.first)) {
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

    fun requestCargoLaunch() {
        if (!unmanned || phase != Phase.IDLE) return
        cargoLaunchStatus = when {
            fuel <= 0 -> 1
            destination == null -> 2
            else -> 3
        }
        cargoLaunchDelay = 40
    }

    /** Refreshes a docked rocket's controller settings without restarting an existing pre-ignition delay. */
    fun configureAutomation(target: RocketDestination?, condition: AutoLaunch?, controller: BlockPos?, keepPad: Boolean) {
        if (phase != Phase.IDLE) return
        destination = target
        retainPad = keepPad
        if (condition != autoLaunch || controller != launchController) autoLaunchCountdown = condition?.delay ?: 0
        autoLaunch = condition
        launchController = controller?.immutable()
    }

    private fun tickAutomation() {
        val condition = autoLaunch ?: return
        if (level().dimension().identifier().toString() in AdminConfig.disableRocketLaunchDimensions.get() ||
            destination?.dimension == Level.OVERWORLD && AdminConfig.disableRocketsToOverworld.get()) return
        if (!unmanned && passengers.isEmpty() && condition != AutoLaunch.REDSTONE_SIGNAL) return
        val ready = when (condition) {
            AutoLaunch.CARGO_IS_UNLOADED -> cargo.isEmpty
            AutoLaunch.CARGO_IS_FULL -> cargoFull
            AutoLaunch.ROCKET_IS_FUELED -> fuel == tier.fuelCapacity
            AutoLaunch.REDSTONE_SIGNAL -> tickCount % 11 == 0 && launchController?.let { level().hasNeighborSignal(it) } == true
            else -> { if (autoLaunchCountdown > 0) autoLaunchCountdown--; autoLaunchCountdown == 0 }
        }
        if (ready && destination != null && fuel > tier.fuelCapacity * 2 / 5) {
            phase = Phase.IGNITED
            autoLaunch = null
        }
    }

    /** Starts powered descent; the atmosphere handler has already placed this rocket above its pad. */
    fun beginLanding(target: RocketDestination, carriedPad: ItemStack = ItemStack.EMPTY) {
        destination = target
        launchPad = carriedPad.copy()
        autoLaunch = null
        phase = Phase.LANDING
        exitPosted = true
        xRot = 0f
    }

    /** A crewed rocket with a missing target loses its fuel and falls back below the atmosphere boundary. */
    fun fallFromFailedDestination() {
        fuelTank.drain(tier.fuelCapacity, IFluidHandler.FluidAction.EXECUTE)
        destination = null
        autoLaunch = null
        phase = Phase.LAUNCHED
        exitPosted = false
        setPos(x, max(255.0, exitHeight - 200.0), z)
    }

    private fun landingMotion(): Vec3 {
        val target = destination ?: return Vec3.ZERO
        if (fuel <= 0) return Vec3(0.0, deltaMovement.y - abs(sin(timeSinceLaunch / 1000.0)) / 20, 0.0)
        val height = y - PadKind.TOP - target.pad.y
        return Vec3(((target.pad.x + 0.5 - x) / 100).coerceIn(-0.1, 0.1), max(-2.0, (height - 0.04) / -55.0) - if (unmanned) 0.0 else 0.008,
            ((target.pad.z + 0.5 - z) / 100).coerceIn(-0.1, 0.1))
    }

    private fun tickLanding() {
        val target = destination ?: return discard()
        if (!level().hasChunkAt(target.pad)) return
        val pad = level().getBlockEntity(target.pad) as? LandingPadBlockEntity
        if (fuel <= 0) {
            if (onGround()) crash()
            return
        }
        burnFuel()
        val height = y - PadKind.TOP - target.pad.y
        if (height in 1.0..4.0) pad?.dockedRocket?.takeIf { it !== this }?.onPadDestroyed()
        if (height < 0.2 && pad != null && tier.accepts((pad.blockState.block as LandingPadFullBlock).kind)) {
            moveTo(target.pad.x + 0.5, target.pad.y + PadKind.TOP, target.pad.z + 0.5, yRot, 0f)
            deltaMovement = Vec3.ZERO
            phase = Phase.IDLE
            destination = null
            launchController = null
            exitPosted = false
            timeSinceLaunch = 0
            launchCooldown = if (unmanned) 0 else 40
            entityData.set(COUNTDOWN, preLaunchTicks)
        } else if (onGround()) crash()
    }

    /** The pad under an unlaunched rocket was broken: the rocket drops as its item. */
    fun onPadDestroyed() {
        if (launched || isRemoved) return
        ejectPassengers()
        dropRocket()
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
            if (!creative) dropRocket()
            discard()
        }
        return true
    }

    private fun dropRocket() {
        cargo.items.filter { !it.isEmpty }.forEach { spawnAtLocation(it.copy()) }
        spawnAtLocation(toItemStack().apply { remove(DataComponents.CONTAINER) })
    }

    override fun handleEntityEvent(id: Byte) {
        if (id == HURT_EVENT) rollAmplitude = 10 else super.handleEntityEvent(id)
    }

    override fun interact(player: Player, hand: InteractionHand): InteractionResult {
        if (unmanned) {
            if (player is ServerPlayer) RocketMenu.open(player, this)
            return InteractionResult.sidedSuccess(level().isClientSide)
        }
        if (hand != InteractionHand.MAIN_HAND || launched) return InteractionResult.PASS
        if (!level().isClientSide) {
            if (hasPassenger(player)) player.stopRiding() else player.startRiding(this)
        }
        return InteractionResult.sidedSuccess(level().isClientSide)
    }

    override fun canAddPassenger(passenger: Entity) = !unmanned && passengers.isEmpty() && !launched

    @Suppress("OVERRIDE_DEPRECATION")
    override fun couldAcceptPassenger() = !unmanned && super.couldAcceptPassenger()

    override fun shouldRiderSit() = false

    /**
     * A point of the tier's model as an offset from this rocket's position, turned by its yaw and pitch the way the
     * renderer turns the model.
     */
    fun fromModel(point: Vec3): Vec3 = point.zRot(Math.toRadians(xRot.toDouble()).toFloat()).yRot(Math.toRadians(180.0 - yRot).toFloat())

    /** The pilot's feet stand on the tier's seat. */
    override fun getPassengerAttachmentPoint(passenger: Entity, dimensions: EntityDimensions, scale: Float): Vec3 =
        fromModel(tier.seat).add(passenger.getVehicleAttachmentPoint(this))

    /** The pilot shakes along with an ignited rocket. */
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

    /** The pilot steers its own rocket, so server rotation updates must not undo the turn it just made. */
    override fun lerpTo(x: Double, y: Double, z: Double, yRot: Float, xRot: Float, steps: Int) {
        setPos(x, y, z)
        if (passengers.none { it is Player && it.isLocalPlayer }) setRot(yRot, xRot)
    }

    fun steer(yaw: Float, pitch: Float) {
        if (!yaw.isFinite() || !pitch.isFinite()) return
        yRot = yaw
        xRot = Mth.clamp(pitch, -90f, 90f)
    }

    override fun isPickable() = !isRemoved

    override fun isPushable() = false

    override fun canBeCollidedWith() = !isRemoved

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
        destination = RocketDestination.load(tag.getCompound("Destination"))
        autoLaunch = AutoLaunch.entries.getOrNull(tag.getInt("AutoLaunch"))?.takeIf { tag.contains("AutoLaunch") }
        autoLaunchCountdown = tag.getInt("AutoLaunchCountdown")
        launchController = if (tag.contains("LaunchController")) BlockPos.of(tag.getLong("LaunchController")) else null
        retainPad = tag.getBoolean("RetainPad")
        cargoLaunchStatus = tag.getInt("CargoLaunchStatus")
        cargoLaunchDelay = tag.getInt("CargoLaunchDelay")
        launchCooldown = tag.getInt("LaunchCooldown")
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
        destination?.let { tag.put("Destination", it.save()) }
        autoLaunch?.let { tag.putInt("AutoLaunch", it.ordinal) }
        tag.putInt("AutoLaunchCountdown", autoLaunchCountdown)
        launchController?.let { tag.putLong("LaunchController", it.asLong()) }
        tag.putBoolean("RetainPad", retainPad)
        tag.putInt("CargoLaunchStatus", cargoLaunchStatus)
        tag.putInt("CargoLaunchDelay", cargoLaunchDelay)
        tag.putInt("LaunchCooldown", launchCooldown)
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
        val CRASH: ResourceKey<DamageType> = ResourceKey.create(Registries.DAMAGE_TYPE, Foundation.id("spaceship_crash"))

        fun isFuel(stack: FluidStack) = stack.fluid.isSame(SpaceFluids.FUEL.source.get()) || stack.fluid.isSame(SpaceFluids.FUEL_GC.source.get())
    }
}
