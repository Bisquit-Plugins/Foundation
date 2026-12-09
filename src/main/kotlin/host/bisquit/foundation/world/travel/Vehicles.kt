package host.bisquit.foundation.world.travel

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.rocket.RocketFeature
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.syncher.EntityDataAccessor
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityDimensions
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.Pose
import net.minecraft.world.level.Level
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.minecraft.world.phys.Vec3
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** The rider's controls of a [Lander]: forward and back pitch it, the strafe keys turn it, jump fires the engine and sneak dives. */
enum class LanderKey { FORWARD, BACK, LEFT, RIGHT, JUMP, SNEAK;
    val bit = 1 shl ordinal
}

/**
 * The lander: the upper stage of the rocket that flew there, one model per rocket [tier]. Its rider flies it down as the
 * 1.12 Moon lander: pitching drifts it sideways, the engine slows the descent to [BRAKED_SPEED] and touching down faster
 * than [CRASH_SPEED] throws the rider out and explodes.
 */
class Lander(type: EntityType<Lander>, level: Level) : ArrivalVehicle(type, level) {
    /** [LanderKey] bits the rider holds, sent by their client. */
    var keys = 0

    var tier: Int
        get() = entityData.get(TIER)
        set(value) = entityData.set(TIER, value.coerceIn(1, TIERS))

    /** Whether the engines are firing, synced so clients draw their glow and flame. */
    val burning get() = entityData.get(BURNING)

    val model get() = "lander_t$tier"

    private val shape get() = SHAPES[tier - 1]

    override val seat get() = shape.seat.y
    override val canDismount get() = onGround()

    override fun defineSynchedData(builder: SynchedEntityData.Builder) {
        builder.define(TIER, 1)
        builder.define(BURNING, false)
    }

    override fun onSyncedDataUpdated(key: EntityDataAccessor<*>) {
        super.onSyncedDataUpdated(key)
        if (key == TIER) refreshDimensions()
    }

    override fun getDimensions(pose: Pose): EntityDimensions = shape.size

    override fun load(cargo: RocketCargo) {
        super.load(cargo)
        tier = cargo.tier
    }

    override fun getPassengerAttachmentPoint(passenger: Entity, dimensions: EntityDimensions, scale: Float): Vec3 =
        Vec3(0.0, shape.seat.y, -shape.seat.z).yRot(Math.toRadians(-yRot.toDouble()).toFloat())

    override fun tick() {
        super.tick()
        if (level().isClientSide && burning) exhaust()
    }

    override fun steer() {
        if (onGround()) {
            xRot = 0f
            entityData.set(BURNING, false)
            return
        }
        if (passengers.isEmpty()) keys = 0
        deltaMovement = deltaMovement.with(Direction.Axis.Y, deltaMovement.y - 0.008)
        for (key in LanderKey.entries) if (keys and key.bit != 0) press(key)
        entityData.set(BURNING, keys and LanderKey.JUMP.bit != 0)
        val drift = -sin(Math.toRadians(xRot.toDouble()))
        val yaw = Math.toRadians(yRot.toDouble())
        deltaMovement = Vec3(cos(yaw) * drift / 2, deltaMovement.y, sin(yaw) * drift / 2)
    }

    /*
    Autopilot, disabled: the lander flew itself down at up to TOP_SPEED blocks a tick and below BURN_HEIGHT fired its
    engines, slowing in step with its height over the ground so it settled on its legs at TOUCHDOWN blocks a tick.
    To bring it back, call autopilot() from steer() until the rider presses a control, and restore the constants.

    private fun autopilot() {
        val height = heightOverGround()
        entityData.set(BURNING, tickCount >= HOLD_TICKS && height < BURN_HEIGHT)
        val limit = -min(height * BRAKING + TOUCHDOWN, TOP_SPEED)
        deltaMovement = Vec3(0.0, maxOf(deltaMovement.y - 0.08, limit), 0.0)
    }

    private fun heightOverGround(): Double {
        val below = (0..BURN_HEIGHT.toInt()).firstOrNull {
            val pos = blockPosition().below(it)
            !level().getBlockState(pos).getCollisionShape(level(), pos).isEmpty
        }
            ?: return BURN_HEIGHT
        return y - (blockY - below + 1)
    }

    const val TOP_SPEED = 3.0
    const val BRAKING = 0.05
    const val TOUCHDOWN = 0.15
    const val BURN_HEIGHT = (TOP_SPEED - TOUCHDOWN) / BRAKING
    */

    private fun press(key: LanderKey) {
        val fall = deltaMovement.y
        when (key) {
            LanderKey.FORWARD -> xRot = (xRot - 1).coerceIn(-45f, 45f)
            LanderKey.BACK -> xRot = (xRot + 1).coerceIn(-45f, 45f)
            LanderKey.LEFT -> yRot -= 1
            LanderKey.RIGHT -> yRot += 1
            LanderKey.JUMP -> deltaMovement = deltaMovement.with(Direction.Axis.Y, min(fall + 0.03, -BRAKED_SPEED))
            LanderKey.SNEAK -> deltaMovement = deltaMovement.with(Direction.Axis.Y, min(fall - 0.022, -1.0))
        }
    }

    override fun motion(): Vec3 = if (onGround() || tickCount < HOLD_TICKS) Vec3.ZERO else deltaMovement

    override fun landed(speed: Double) {
        if (abs(speed) <= CRASH_SPEED) return
        val seatY = y + seat
        passengers.toList().forEach {
            it.stopRiding()
            it.deltaMovement = Vec3.ZERO
            it.teleportTo(it.x, seatY, it.z)
        }
        level().explode(this, x, y, z, 12f, false, Level.ExplosionInteraction.TNT)
        discard()
    }

    /** Engine flame under the hull, pushed out along the pitch. */
    private fun exhaust() {
        val pitch = Math.toRadians(xRot.toDouble())
        val yaw = Math.toRadians(yRot.toDouble())
        val spread = bbWidth * 0.3
        repeat(2) {
            level().addParticle(RocketFeature.landerFlame.get(), x + (random.nextDouble() - 0.5) * spread, y + 0.3,
                z + (random.nextDouble() - 0.5) * spread, 3 * cos(yaw) * sin(pitch), -3 * abs(cos(pitch)), 3 * sin(yaw) * sin(pitch))
        }
    }

    override fun readAdditionalSaveData(input: ValueInput) {
        super.readAdditionalSaveData(input)
        tier = input.getIntOr("Tier", 1)
    }

    override fun addAdditionalSaveData(output: ValueOutput) {
        super.addAdditionalSaveData(output)
        output.putInt("Tier", tier)
    }

    /** A tier's hitbox and where its rider sits, in model space with the front at -z. */
    private class Shape(width: Float, height: Float, val seat: Vec3) {
        val size: EntityDimensions = EntityDimensions.fixed(width, height)
    }

    companion object {
        const val TIERS = 6
        /** Touching down faster than this, in blocks per tick, blows the lander up: 5 m/s on the HUD, which shows ten times it. */
        const val CRASH_SPEED = 0.5
        /** The slowest the engine brakes the descent to, 1 m/s on the HUD. */
        const val BRAKED_SPEED = 0.1
        private val TIER: EntityDataAccessor<Int> = SynchedEntityData.defineId(Lander::class.java, EntityDataSerializers.INT)
        private val BURNING: EntityDataAccessor<Boolean> = SynchedEntityData.defineId(Lander::class.java, EntityDataSerializers.BOOLEAN)
        private val SHAPES = listOf(
            Shape(2.0f, 3.5f, Vec3(0.0, 0.5, 0.0)),
            Shape(2.2f, 3.8f, Vec3(0.0, 1.1, 0.0)),
            Shape(2.2f, 3.2f, Vec3(0.0, 0.8, 0.0)),
            Shape(2.6f, 3.0f, Vec3(0.0, 0.6, 0.0)),
            Shape(2.6f, 2.4f, Vec3(0.0, 0.55, -0.9)),
            Shape(2.0f, 4.0f, Vec3(0.0, 0.5, 0.0)),
        )
    }
}

/**
 * Mars landing balloons. They fall a fiftieth of their height each tick, bounce 14 times with less force each time
 * while their rider sits inside, and only then let them out or open.
 */
class LandingBalloons(type: EntityType<LandingBalloons>, level: Level) : ArrivalVehicle(type, level) {
    var groundHits = 0
        private set
    private var spinPitch = random.nextFloat()
    private var spinYaw = random.nextFloat()

    override val seat = -0.25
    override val canDismount get() = groundHits >= BOUNCES && onGround()
    override val canOpen get() = groundHits >= BOUNCES

    override fun shouldMove() = tickCount >= HOLD_TICKS && (passengers.isNotEmpty() && groundHits < BOUNCES || !onGround())

    override fun allowsDamage(source: DamageSource) = groundHits > 0 && super.allowsDamage(source)

    override fun steer() {
        if (onGround()) return
        xRot = (xRot + spinPitch) % 360
        yRot = (yRot + spinYaw) % 360
        deltaMovement = when {
            groundHits == 0 -> deltaMovement.with(Direction.Axis.Y, -(y - level().minY) / 50)
            groundHits < BOUNCES || shouldMove() -> deltaMovement.with(Direction.Axis.Y, deltaMovement.y * 0.95 - 0.08)
            else -> {
                spinPitch = 0f
                spinYaw = 0f
                Vec3.ZERO
            }
        }
    }

    override fun motion(): Vec3 {
        if (onGround() && groundHits < BOUNCES) {
            groundHits++
            val force = 4.0 / groundHits
            return Vec3((random.nextDouble() - 0.5) * force / 3, force, (random.nextDouble() - 0.5) * force / 3)
        }
        if (!shouldMove()) return Vec3.ZERO
        return if (tickCount < HOLD_TICKS + 5) deltaMovement.with(Direction.Axis.Y, 0.0) else deltaMovement
    }

    override fun readAdditionalSaveData(input: ValueInput) {
        super.readAdditionalSaveData(input)
        groundHits = input.getIntOr("GroundHits", 0)
    }

    override fun addAdditionalSaveData(output: ValueOutput) {
        super.addAdditionalSaveData(output)
        output.putInt("GroundHits", groundHits)
    }

    companion object {
        const val BOUNCES = 14
    }
}

/**
 * The entry pod of the asteroid fields, falling from 310 at half a block a tick, and Venus's, which enters at 2.5,
 * brakes in the thick air and opens a parachute below 242 until it is 5 blocks off the ground.
 */
class EntryPod(type: EntityType<EntryPod>, level: Level) : ArrivalVehicle(type, level) {
    val venus get() = type == Travel.venusEntryPod.get()

    /** The ground under a Venus pod, measured once it is below 242; null before. */
    val groundY: Int? get() = entityData.get(GROUND_Y).takeIf { it != Int.MIN_VALUE }

    override val seat = 0.65
    override val canDismount get() = onGround()

    override fun defineSynchedData(builder: SynchedEntityData.Builder) {
        builder.define(GROUND_Y, Int.MIN_VALUE)
    }

    override fun steer() {
        if (onGround()) return
        var fall = deltaMovement.y - 0.002
        if (venus) {
            if (fall < -0.7) fall *= 0.994
            if (y <= 242) {
                val ground = groundY ?: level().getHeight(Heightmap.Types.MOTION_BLOCKING, blockX, blockZ).also { entityData.set(GROUND_Y, it) }
                fall *= if (y - ground > 5) 0.995 else 0.9995
            }
        }
        deltaMovement = deltaMovement.with(Direction.Axis.Y, fall)
    }

    override fun motion(): Vec3 = when {
        onGround() || venus && !shouldMove() -> Vec3.ZERO
        tickCount in HOLD_TICKS until HOLD_TICKS + 5 -> deltaMovement.with(Direction.Axis.Y, if (venus) -2.5 else -0.5)
        else -> deltaMovement
    }

    /** Kuiper Belt pods place bright air above their landing spot. */
    override fun landed(speed: Double) {
        val light = blockPosition().above(2)
        if (level().dimension().identifier() == KUIPER_BELT && level().getBlockState(light).isAir)
            level().setBlockAndUpdate(light, BuiltInRegistries.BLOCK.getValue(BRIGHT_AIR).defaultBlockState())
    }

    override fun addAdditionalSaveData(output: ValueOutput) {
        super.addAdditionalSaveData(output)
        groundY?.let { output.putInt("GroundY", it) }
    }

    override fun readAdditionalSaveData(input: ValueInput) {
        super.readAdditionalSaveData(input)
        entityData.set(GROUND_Y, input.getIntOr("GroundY", Int.MIN_VALUE))
    }

    companion object {
        private val BRIGHT_AIR = Foundation.id("bright_air")
        private val KUIPER_BELT = Foundation.id("kuiper_belt")
        private val GROUND_Y: EntityDataAccessor<Int> = SynchedEntityData.defineId(EntryPod::class.java, EntityDataSerializers.INT)
    }
}
