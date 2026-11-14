package host.bisquit.foundation.rocket.client

import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.rocket.Exhaust
import host.bisquit.foundation.rocket.RocketEngine
import host.bisquit.foundation.rocket.RocketEntity
import host.bisquit.foundation.rocket.RocketFeature
import net.minecraft.client.Minecraft
import net.minecraft.client.ParticleStatus
import net.minecraft.core.particles.ParticleOptions
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.phys.Vec3
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** The launch and landing flames of each tier, placed as in the 1.12 rockets' `spawnParticles`. */
internal object RocketExhaust {
    /** Others' rockets follow the particle setting and stop emitting beyond [FAR] blocks; the ridden one always emits. */
    fun tick(rocket: RocketEntity) {
        if (AdminConfig.disableRocketParticles.get() || rocket.fuel <= 0) return
        val random = rocket.random
        val client = Minecraft.getInstance()
        if (client.player?.vehicle !== rocket) {
            val particles = client.options.particles().get()
            if (particles == ParticleStatus.MINIMAL || particles == ParticleStatus.DECREASED && random.nextInt(3) == 0) return
            if (client.gameRenderer.mainCamera.position.distanceToSqr(rocket.position()) > FAR * FAR) return
        }
        val flying = rocket.phase == RocketEntity.Phase.LAUNCHED || rocket.phase == RocketEntity.Phase.LANDING
        val ignited = rocket.phase == RocketEntity.Phase.IGNITED
        if (flying || ignited && random.nextInt(max(1, rocket.countdown / 100)) == 0) spawn(rocket, flying)
        if (rocket.tier.hasEngine && rocket.engine == RocketEngine.FUEL_ENGINE && !rocket.launched && random.nextInt(4) == 0) steam(rocket)
    }

    private fun spawn(rocket: RocketEntity, launched: Boolean) {
        val tier = rocket.tier
        val pitch = Math.toRadians(rocket.xRot.toDouble())
        val yaw = Math.toRadians(rocket.yRot.toDouble())
        val distance = tier.flameDistance
        val flame = landingStretch(rocket, Vec3(distance * cos(yaw) * sin(pitch), -distance * cos(pitch), distance * sin(yaw) * sin(pitch)))
        val motion = rocket.deltaMovement
        when (val exhaust = tier.exhaust) {
            Exhaust.Cargo -> {
                val type = if (launched) RocketFeature.launchFlame.get() else RocketFeature.launchFlameIdle.get()
                cross(rocket, type, rocket.position().add(flame.x, -0.4, flame.z), flame, 0.2)
            }
            Exhaust.Single -> {
                val at = rocket.position().add(flame).add(-motion.x, 1.2 - motion.y, -motion.z)
                if (launched) cross(rocket, RocketFeature.launchFlame.get(), at, flame)
                else if (rocket.tickCount % 2 == 0) corners(rocket, at.add(0.0, 0.6, 0.0))
            }
            Exhaust.Double -> {
                if (!launched && rocket.tickCount % 2 == 0) return
                val type = if (launched) RocketFeature.launchFlame.get() else RocketFeature.launchFlameIdle.get()
                val at = rocket.position().add(flame).add(-motion.x, (if (launched) 1.0 else 2.5) - motion.y, -motion.z)
                cross(rocket, type, at, flame)
                val behind = at.add(flame.scale(0.5))
                val random = rocket.random
                for (offset in RING) {
                    val jitter = if (offset.y == 0.0) 8.0 else 6.0
                    add(rocket, type, behind.x + offset.x - random.nextDouble() / jitter * Math.signum(offset.x), behind.y + offset.y,
                        behind.z + offset.z - random.nextDouble() / jitter * Math.signum(offset.z),
                        Vec3(flame.x + 0.125 - random.nextDouble() / 4, flame.y, flame.z + 0.125 - random.nextDouble() / 4))
                }
                for (side in BLUE_SIDES) {
                    add(rocket, RocketFeature.blueFlame.get(), at.x + side.x, at.y, at.z + side.z, flame)
                }
            }
            is Exhaust.Balls -> {
                val at = rocket.position().add(flame).add(motion.x, 0.9 - 0.75 * motion.y, motion.z)
                val stream = flame.add(motion)
                val radius = distance * 0.1
                for (angle in exhaust.angles) {
                    val turn = Math.toRadians(315.0 - rocket.yRot + angle)
                    val offset = Vec3(-radius * cos(turn), 0.0, -radius * sin(turn))
                    ball(rocket, at.add(offset), stream.add(offset), launched)
                }
                if (exhaust.center) ball(rocket, at, flame, launched)
            }
        }
    }

    /**
     * A landing rocket stretches its flames with its height above the ground it comes down on, by the factor each
     * old rocket class used. The client does not know the landing pad, so the ground below stands in for it.
     */
    private fun landingStretch(rocket: RocketEntity, flame: Vec3): Vec3 {
        if (rocket.phase != RocketEntity.Phase.LANDING) return flame
        val height = rocket.y - rocket.level().getHeight(Heightmap.Types.MOTION_BLOCKING, rocket.blockX, rocket.blockZ)
        return when (rocket.tier.exhaust) {
            Exhaust.Cargo -> flame.scale(max(height, 1.0) / 60)
            Exhaust.Single -> flame.scale(height.coerceIn(120.0, 300.0) / 100)
            Exhaust.Double -> flame.scale(height.coerceIn(80.0, 200.0) / 100)
            is Exhaust.Balls -> max(height, 180.0).div(200).let { Vec3(flame.x * it, flame.y * min(it, 2.5), flame.z * it) }
        }
    }

    private fun ball(rocket: RocketEntity, at: Vec3, motion: Vec3, launched: Boolean) {
        if (launched) return cross(rocket, RocketFeature.launchFlame.get(), at, motion)
        if (rocket.tickCount % 2 == 0) return
        val random = rocket.random
        val top = at.add(0.0, 1.6, 0.0)
        val type = RocketFeature.launchFlameIdle.get()
        for ((sx, sz) in DIAGONALS) {
            add(rocket, type, top.x + sx * (0.4 - random.nextDouble() / 10), top.y, top.z + sz * (0.4 - random.nextDouble() / 10),
                Vec3(motion.x + sx * (0.1 + random.nextDouble() / 10), motion.y - 0.3, motion.z + sz * (0.1 + random.nextDouble() / 10)))
        }
        for ((sx, sz) in SIDES) {
            add(rocket, type, top.x + sx * 0.4, top.y, top.z + sz * 0.4, Vec3(motion.x + sx * 0.3, motion.y - 0.3, motion.z + sz * 0.3))
        }
    }

    /** Nine flames in a plus and a square [spread] blocks around [at], all moving along [motion]. */
    private fun cross(rocket: RocketEntity, type: ParticleOptions, at: Vec3, motion: Vec3, spread: Double = 0.4) {
        val random = rocket.random
        for ((sx, sz) in DIAGONALS) {
            add(rocket, type, at.x + sx * (spread - random.nextDouble() / 10), at.y, at.z + sz * (spread - random.nextDouble() / 10), motion)
        }
        for ((sx, sz) in PLUS) add(rocket, type, at.x + sx * spread, at.y,
            at.z + sz * spread, motion)
    }

    /** Tier 1 on the pad: four small flames spilling sideways. */
    private fun corners(rocket: RocketEntity, at: Vec3) {
        val random = rocket.random
        for ((sx, sz) in DIAGONALS) {
            add(rocket, RocketFeature.launchFlameIdle.get(), at.x + sx * (0.4 - random.nextDouble() / 10), at.y, at.z + sz * (0.4 - random.nextDouble() / 10),
                Vec3(random.nextDouble() / 2 - 0.25, 0.0, random.nextDouble() / 2 - 0.25))
        }
    }

    /** GalaxySpace fuel engines vent steam while they wait on the pad. */
    private fun steam(rocket: RocketEntity) {
        val random = rocket.random
        val type = RocketFeature.launchSmokeIdle.get()
        STEAM.forEach { (offset, motion) ->
            add(rocket, type, rocket.x + offset.x + random.nextDouble(), rocket.y - 0.4 + random.nextDouble(),
                rocket.z + offset.z + random.nextDouble(), motion)
        }
    }

    private fun add(rocket: RocketEntity, type: ParticleOptions, x: Double, y: Double, z: Double, motion: Vec3) =
        rocket.level().addParticle(type, true, x, y, z, motion.x, motion.y, motion.z)

    private const val FAR = 160.0
    private val DIAGONALS = listOf(1.0 to 1.0, -1.0 to 1.0, -1.0 to -1.0, 1.0 to -1.0)
    private val SIDES = listOf(1.0 to 0.0, -1.0 to 0.0, 0.0 to 1.0, 0.0 to -1.0)
    private val PLUS = listOf(0.0 to 0.0) + SIDES
    private val BLUE_SIDES = listOf(Vec3(-0.8, 0.0, 0.0), Vec3(0.8, 0.0, 0.0), Vec3(0.0, 0.0, -0.8), Vec3(0.0, 0.0, 0.8))
    private val RING = listOf(
        Vec3(0.2, 0.4, 0.2), Vec3(-0.2, 0.4, 0.2), Vec3(-0.2, 0.4, -0.2), Vec3(0.2, 0.4, -0.2),
        Vec3(0.2, -0.4, 0.2), Vec3(-0.2, -0.4, 0.2), Vec3(-0.2, -0.4, -0.2), Vec3(0.2, -0.4, -0.2),
        Vec3(0.7, 0.0, 0.7), Vec3(-0.7, 0.0, 0.7), Vec3(-0.7, 0.0, -0.7), Vec3(0.7, 0.0, -0.7),
        Vec3(0.7, 0.0, 0.0), Vec3(-0.7, 0.0, 0.0), Vec3(0.0, 0.0, 0.7), Vec3(0.0, 0.0, -0.7),
    )
    private val STEAM = listOf(Vec3(0.4, 0.0, 0.0) to Vec3(0.11, -0.5, -0.03), Vec3(-0.8, 0.0, 0.0) to Vec3(-0.2, -0.5, -0.03),
        Vec3(-0.2, 0.0, 0.4) to Vec3(0.0, -0.5, 0.16), Vec3(-0.2, 0.0, -0.4) to Vec3(0.0, -0.5, -0.16))
}
