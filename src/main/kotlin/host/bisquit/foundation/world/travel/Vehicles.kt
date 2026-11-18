package host.bisquit.foundation.world.travel

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.rocket.RocketFeature
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.syncher.EntityDataAccessor
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.EntityType
import net.minecraft.world.level.Level
import net.minecraft.world.level.levelgen.Heightmap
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
 * Moon lander. It falls from 900 at 2.5 blocks a tick, pulled down by 0.008 a tick; pitching it drifts it
 * sideways and the engine slows it. Touching down faster than 2 blocks a tick throws the rider out and explodes.
 */
class Lander(type: EntityType<Lander>, level: Level) : ArrivalVehicle(type, level) {
    /** [LanderKey] bits the rider holds, sent by their client. */
    var keys = 0

    override val seat = 1.9
    override val canDismount get() = onGround()

    override fun tick() {
        super.tick()
        if (level().isClientSide && tickCount > HOLD_TICKS && !onGround()) exhaust()
    }

    override fun steer() {
        if (onGround()) {
            xRot = 0f
            return
        }
        if (passengers.isEmpty()) keys = 0
        for (key in LanderKey.entries) if (keys and key.bit != 0) press(key)
        val drift = -sin(Math.toRadians(xRot.toDouble()))
        val yaw = Math.toRadians(yRot.toDouble())
        deltaMovement = Vec3(cos(yaw) * drift / 2, deltaMovement.y - 0.008, sin(yaw) * drift / 2)
    }

    private fun press(key: LanderKey) {
        val fall = deltaMovement.y
        when (key) {
            LanderKey.FORWARD -> xRot = (xRot - 1).coerceIn(-45f, 45f)
            LanderKey.BACK -> xRot = (xRot + 1).coerceIn(-45f, 45f)
            LanderKey.LEFT -> yRot -= 1
            LanderKey.RIGHT -> yRot += 1
            LanderKey.JUMP -> deltaMovement = deltaMovement.with(Direction.Axis.Y, min(fall + 0.03, if (y < 90) -0.15 else -1.0))
            LanderKey.SNEAK -> deltaMovement = deltaMovement.with(Direction.Axis.Y, min(fall - 0.022, -1.0))
        }
    }

    override fun motion(): Vec3 = when {
        onGround() -> Vec3.ZERO
        tickCount < HOLD_TICKS -> deltaMovement.with(Direction.Axis.Y, 0.0)
        tickCount < HOLD_TICKS + 5 -> deltaMovement.with(Direction.Axis.Y, -2.5)
        else -> deltaMovement
    }

    override fun landed(speed: Double) {
        if (abs(speed) <= 2.0) return
        val seatY = y + seat
        passengers.toList().forEach {
            it.stopRiding()
            it.deltaMovement = Vec3.ZERO
            it.teleportTo(it.x, seatY, it.z)
        }
        level().explode(this, x, y, z, 12f, false, Level.ExplosionInteraction.TNT)
        discard()
    }

    /** Lander flame, pushed out along the pitch. */
    private fun exhaust() {
        val pitch = Math.toRadians(xRot.toDouble())
        val yaw = Math.toRadians(yRot.toDouble())
        val fall = deltaMovement.y
        level().addParticle(
            RocketFeature.landerFlame.get(), x, y + 1 + fall / 2, z,
            4 * cos(yaw) * sin(pitch), -4 * abs(cos(pitch)) + fall / 2, 4 * sin(yaw) * sin(pitch),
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
            groundHits == 0 -> deltaMovement.with(Direction.Axis.Y, -(y - level().minBuildHeight) / 50)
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

    override fun readAdditionalSaveData(tag: CompoundTag) {
        super.readAdditionalSaveData(tag)
        groundHits = tag.getInt("GroundHits")
    }

    override fun addAdditionalSaveData(tag: CompoundTag) {
        super.addAdditionalSaveData(tag)
        tag.putInt("GroundHits", groundHits)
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
        if (level().dimension().location() == KUIPER_BELT && level().getBlockState(light).isAir)
            level().setBlockAndUpdate(light, BuiltInRegistries.BLOCK.get(BRIGHT_AIR).defaultBlockState())
    }

    override fun addAdditionalSaveData(tag: CompoundTag) {
        super.addAdditionalSaveData(tag)
        groundY?.let { tag.putInt("GroundY", it) }
    }

    override fun readAdditionalSaveData(tag: CompoundTag) {
        super.readAdditionalSaveData(tag)
        entityData.set(GROUND_Y, if (tag.contains("GroundY")) tag.getInt("GroundY") else Int.MIN_VALUE)
    }

    companion object {
        private val BRIGHT_AIR = Foundation.id("bright_air")
        private val KUIPER_BELT = Foundation.id("kuiper_belt")
        private val GROUND_Y: EntityDataAccessor<Int> = SynchedEntityData.defineId(EntryPod::class.java, EntityDataSerializers.INT)
    }
}
