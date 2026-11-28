package host.bisquit.foundation.world.travel

import host.bisquit.foundation.cutscene.CutsceneFeature
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.server.level.ServerPlayer
import net.minecraft.tags.DamageTypeTags
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.damagesource.DamageTypes
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityDimensions
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.MoverType
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3

/** The vehicles a body can receive travellers in. */
enum class Vehicle(private val type: () -> EntityType<out ArrivalVehicle>) {
    LANDER({ Travel.lander.get() }),
    BALLOONS({ Travel.landingBalloons.get() }),
    ENTRY_POD({ Travel.entryPod.get() }),
    VENUS_ENTRY_POD({ Travel.venusEntryPod.get() });

    val entityType get() = type()

    fun create(level: Level, cargo: RocketCargo, at: Vec3): ArrivalVehicle? = type().create(level)?.apply {
        load(cargo)
        moveTo(at.x, at.y, at.z, 0f, 0f)
    }
}

/**
 * An arrival vehicle holds still for [HOLD_TICKS] while the world around it loads, and for as long as its rider watches
 * a cutscene, then descends by the rules of its kind. It carries what the rocket brought in [hold], keeps its rider in while it
 * flies, and once empty opens its hold like a parachest. Physics run on the server; clients only draw.
 */
abstract class ArrivalVehicle(type: EntityType<out ArrivalVehicle>, level: Level) : Entity(type, level) {
    val hold = CargoHold()
    private var damage = 0f
    private var wasOnGround = false
    private var lerpSteps = 0
    private var lerpTarget = Vec3.ZERO
    private var lerpYRot = 0f
    private var lerpXRot = 0f

    /** Client-side rocking after a hit, in ticks. */
    var hitTime = 0
        private set

    /** Where the rider's feet are above the vehicle's. */
    protected abstract val seat: Double

    /** Whether the rider may step out with the sneak key. */
    abstract val canDismount: Boolean

    /** Whether a player may open the hold of the empty vehicle. */
    protected open val canOpen get() = true

    /** Fills the hold with what the rocket brought. */
    open fun load(cargo: RocketCargo) = hold.load(cargo)

    protected open fun shouldMove() = tickCount >= HOLD_TICKS && !onGround()

    /** One tick in air or on ground, updating [getDeltaMovement]. */
    protected abstract fun steer()

    /** The motion this tick will move by. */
    protected abstract fun motion(): Vec3

    /** The tick the vehicle touches the ground, falling at [speed] blocks per tick. */
    protected open fun landed(speed: Double) {}

    protected open fun allowsDamage(source: DamageSource) = !source.`is`(DamageTypeTags.IS_EXPLOSION)

    override fun defineSynchedData(builder: SynchedEntityData.Builder) {}

    /** Clients glide to each position the server sends instead of jumping to it, as boats do. */
    override fun lerpTo(x: Double, y: Double, z: Double, yRot: Float, xRot: Float, steps: Int) {
        lerpTarget = Vec3(x, y, z)
        lerpYRot = yRot
        lerpXRot = xRot
        lerpSteps = steps
    }

    override fun lerpTargetX() = if (lerpSteps > 0) lerpTarget.x else x
    override fun lerpTargetY() = if (lerpSteps > 0) lerpTarget.y else y
    override fun lerpTargetZ() = if (lerpSteps > 0) lerpTarget.z else z
    override fun lerpTargetXRot() = if (lerpSteps > 0) lerpXRot else xRot
    override fun lerpTargetYRot() = if (lerpSteps > 0) lerpYRot else yRot

    override fun tick() {
        super.tick()
        passengers.forEach { it.resetFallDistance() }
        if (damage > 0) damage--
        if (hitTime > 0) hitTime--
        if (level().isClientSide) {
            if (lerpSteps > 0) lerpPositionAndRotationStep(lerpSteps--, lerpTarget.x, lerpTarget.y, lerpTarget.z, lerpYRot.toDouble(), lerpXRot.toDouble())
            return
        }
        if (passengers.any(CutsceneFeature::watching)) tickCount = 0
        steer()
        val speed = deltaMovement.y
        deltaMovement = motion()
        if (shouldMove()) move(MoverType.SELF, deltaMovement)
        if (onGround() && !wasOnGround) landed(speed)
        wasOnGround = onGround()
        if (tickCount < HOLD_TICKS && y > 150 && passengers.isEmpty())
            level().getNearestPlayer(this, 5.0)?.takeUnless { it.isPassenger }?.startRiding(this)
        level().getEntities(this, boundingBox.inflate(0.2, 0.4, 0.2)) { it !in passengers }.forEach { push(it) }
        hold.fillCanister()
    }

    override fun interact(player: Player, hand: InteractionHand): InteractionResult {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS
        if (player !is ServerPlayer) return InteractionResult.SUCCESS
        if (passengers.isEmpty()) {
            if (canOpen) CargoMenu.open(player, name, hold) { isAlive && it.distanceToSqr(this) < 64 }
        } else if (onGround()) ejectPassengers()
        return InteractionResult.CONSUME
    }

    /** High up or hit by a mob it shrugs it off, otherwise it breaks into its hold. */
    override fun hurt(source: DamageSource, amount: Float): Boolean {
        if (level().isClientSide || isRemoved || source.`is`(DamageTypes.CACTUS) || !allowsDamage(source)) return true
        val attacker = source.entity
        if (isInvulnerableTo(source) || y > 300 || attacker is LivingEntity && attacker !is Player) return false
        level().broadcastEntityEvent(this, HIT_EVENT)
        damage = if (attacker is Player && attacker.abilities.instabuild) 100f else damage + amount * 10
        if (damage > 70) {
            if (passengers.isNotEmpty()) {
                ejectPassengers()
                return false
            }
            hold.items.removeAllItems().forEach { spawnAtLocation(it) }
            discard()
        }
        return true
    }

    override fun handleEntityEvent(id: Byte) {
        if (id == HIT_EVENT) hitTime = 10 else super.handleEntityEvent(id)
    }

    override fun getPassengerAttachmentPoint(passenger: Entity, dimensions: EntityDimensions, scale: Float) = Vec3(0.0, seat, 0.0)

    override fun canAddPassenger(passenger: Entity) = passengers.isEmpty()

    override fun isPickable() = !isRemoved

    override fun isPushable() = false

    override fun getBoundingBoxForCulling(): AABB = boundingBox.inflate(2.0)

    override fun shouldRenderAtSqrDistance(distance: Double) = distance < 256.0 * 256.0

    override fun readAdditionalSaveData(tag: CompoundTag) {
        hold.load(tag.getCompound("Hold"), registryAccess())
        tickCount = tag.getInt("ArrivalTicks")
        wasOnGround = onGround()
    }

    override fun addAdditionalSaveData(tag: CompoundTag) {
        tag.put("Hold", CompoundTag().also { hold.save(it, registryAccess()) })
        tag.putInt("ArrivalTicks", tickCount)
    }

    companion object {
        /** Ticks an arrival vehicle waits before it starts to fall. */
        const val HOLD_TICKS = 40
        private const val HIT_EVENT: Byte = 60
    }
}
