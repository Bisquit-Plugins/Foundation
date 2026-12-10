package host.bisquit.foundation.gadget

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import net.minecraft.core.BlockPos
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.MoverType
import net.minecraft.world.level.Level
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.event.tick.LevelTickEvent
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class SmallAsteroid(type: EntityType<out SmallAsteroid>, level: Level) : Entity(type, level) {
    var spinPitch: Float
        get() = entityData.get(SPIN_PITCH)
        set(value) { entityData.set(SPIN_PITCH, value) }
    var spinYaw: Float
        get() = entityData.get(SPIN_YAW)
        set(value) { entityData.set(SPIN_YAW, value) }
    private var previousPosition: Vec3? = null

    override fun defineSynchedData(builder: SynchedEntityData.Builder) {
        builder.define(SPIN_PITCH, 0f)
        builder.define(SPIN_YAW, 0f)
    }

    override fun tick() {
        super.tick()
        xRot += spinPitch
        yRot += spinYaw
        if (level().isClientSide) return
        val previous = previousPosition
        if (previous != null && (abs(x - previous.x) + abs(z - previous.z) <= 0 || y > 288 || y < -32 || tickCount > 3000)) {
            discard()
            return
        }
        previousPosition = position()
        if (deltaMovement.lengthSqr() < 0.05) deltaMovement = deltaMovement.scale(1.001)
        move(MoverType.SELF, deltaMovement)
    }

    override fun readAdditionalSaveData(input: ValueInput) {
        spinPitch = input.getFloatOr("SpinPitch", 0f)
        spinYaw = input.getFloatOr("SpinYaw", 0f)
        tickCount = input.getIntOr("Age", 0)
    }

    override fun addAdditionalSaveData(output: ValueOutput) {
        output.putFloat("SpinPitch", spinPitch)
        output.putFloat("SpinYaw", spinYaw)
        output.putInt("Age", tickCount)
    }

    override fun hurtServer(level: ServerLevel, source: DamageSource, amount: Float) = false

    override fun broadcastToPlayer(player: ServerPlayer) =
        super.broadcastToPlayer(player) && player.position().subtract(position()).horizontalDistanceSqr() <= 150.0 * 150

    companion object {
        private val SPIN_PITCH = SynchedEntityData.defineId(SmallAsteroid::class.java, EntityDataSerializers.FLOAT)
        private val SPIN_YAW = SynchedEntityData.defineId(SmallAsteroid::class.java, EntityDataSerializers.FLOAT)
    }
}

internal object AsteroidSpawning {
    fun onTick(event: LevelTickEvent.Post) {
        val level = event.level as? ServerLevel ?: return
        if (level.dimension().identifier() != Foundation.id("asteroids") || AdminConfig.disableSmallAsteroids.get()) return
        val random = level.random
        for (player in level.players()) {
            if (random.nextInt(50) != 0 || player.y >= 260) continue
            val closest = level.getNearestPlayer(player, 100.0)
            if (closest != null && closest.id > player.id) continue
            val radius = random.nextInt(60) + 30.0
            val angle = Math.PI * 2 * random.nextDouble()
            val x = player.x + cos(angle) * radius
            val y = player.y + random.nextInt(5)
            val z = player.z + sin(angle) * radius
            if (!level.isPositionEntityTicking(BlockPos.containing(x, y, z))) continue
            val asteroid = SmallAsteroid(GadgetFeature.smallAsteroid.get(), level)
            asteroid.setPos(x, y, z)
            asteroid.deltaMovement = Vec3((player.x - x + (random.nextDouble() - 0.5) * 40) / 400,
                (random.nextDouble() - 0.5) * 0.4, (player.z - z + (random.nextDouble() - 0.5) * 40) / 400)
            asteroid.spinYaw = random.nextFloat() * 4
            asteroid.spinPitch = random.nextFloat() * 2
            level.addFreshEntity(asteroid)
        }
    }
}
