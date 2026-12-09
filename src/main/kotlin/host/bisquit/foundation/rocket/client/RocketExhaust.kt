package host.bisquit.foundation.rocket.client

import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.rocket.Nozzle
import host.bisquit.foundation.rocket.RocketEngine
import host.bisquit.foundation.rocket.RocketEntity
import host.bisquit.foundation.rocket.RocketFeature
import net.minecraft.client.Minecraft
import net.minecraft.server.level.ParticleStatus
import net.minecraft.core.particles.ParticleOptions
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.phys.Vec3
import kotlin.math.max

/** The launch and landing flames, a cluster out of each of the tier's nozzles along the rocket's axis. */
internal object RocketExhaust {
    /** Others' rockets follow the particle setting and stop emitting beyond [FAR] blocks; the ridden one always emits. */
    fun tick(rocket: RocketEntity) {
        if (AdminConfig.disableRocketParticles.get() || rocket.fuel <= 0) return
        val random = rocket.random
        val client = Minecraft.getInstance()
        if (client.player?.vehicle !== rocket) {
            val particles = client.options.particles().get()
            if (particles == ParticleStatus.MINIMAL || particles == ParticleStatus.DECREASED && random.nextInt(3) == 0) return
            if (client.gameRenderer.mainCamera().position().distanceToSqr(rocket.position()) > FAR * FAR) return
        }
        val flying = rocket.phase == RocketEntity.Phase.LAUNCHED || rocket.phase == RocketEntity.Phase.LANDING
        val ignited = rocket.phase == RocketEntity.Phase.IGNITED
        if (flying) rocket.tier.nozzles.forEach { burn(rocket, it) }
        else if (ignited && rocket.tickCount % 2 == 0 && random.nextInt(max(1, rocket.countdown / 100)) == 0) rocket.tier.nozzles.forEach { spill(rocket, it) }
        if (rocket.tier.hasEngine && rocket.engine == RocketEngine.FUEL_ENGINE && !rocket.launched && random.nextInt(4) == 0) steam(rocket)
    }

    /**
     * Full thrust: nine flames from a lone engine, five from each of several and one from a small one, at speeds
     * spread out so they fill the plume. They start where the mouth was a tick ago, which is where the rocket is
     * still drawn, and a landing rocket stretches them with its height above the ground it comes down on (the client
     * does not know the pad).
     */
    private fun burn(rocket: RocketEntity, nozzle: Nozzle) {
        val tier = rocket.tier
        var speed = 2.0 + tier.height / 10
        if (rocket.phase == RocketEntity.Phase.LANDING) {
            val height = rocket.y - rocket.level().getHeight(Heightmap.Types.MOTION_BLOCKING, rocket.blockX, rocket.blockZ)
            speed *= height.coerceIn(100.0, 250.0) / 100
        }
        val spots = when {
            nozzle.radius < 0.2 -> CENTER
            tier.nozzles.size == 1 -> CENTER + SIDES + DIAGONALS
            else -> CENTER + SIDES
        }
        for ((sx, sz) in spots) {
            val motion = rocket.fromModel(Vec3(0.0, -speed * (0.3 + 0.7 * rocket.random.nextDouble()), 0.0))
            add(rocket, RocketFeature.launchFlame.get(), mouth(rocket, nozzle, sx, sz), motion)
        }
    }

    /** Ignition on the pad: small flames spilling sideways out of the bell. */
    private fun spill(rocket: RocketEntity, nozzle: Nozzle) {
        val random = rocket.random
        for ((sx, sz) in DIAGONALS) {
            add(rocket, RocketFeature.launchFlameIdle.get(), mouth(rocket, nozzle, sx, sz),
                rocket.fromModel(Vec3(random.nextDouble() / 2 - 0.25, -0.1, random.nextDouble() / 2 - 0.25)))
        }
    }

    private fun mouth(rocket: RocketEntity, nozzle: Nozzle, sx: Double, sz: Double): Vec3 {
        val spread = nozzle.radius * (0.8 - rocket.random.nextDouble() / 5)
        return rocket.position().subtract(rocket.deltaMovement).add(rocket.fromModel(Vec3(nozzle.x + sx * spread, nozzle.y, nozzle.z + sz * spread)))
    }

    /** GalaxySpace fuel engines vent steam while they wait on the pad. */
    private fun steam(rocket: RocketEntity) {
        val random = rocket.random
        val type = RocketFeature.launchSmokeIdle.get()
        STEAM.forEach { (offset, motion) ->
            add(rocket, type, Vec3(rocket.x + offset.x + random.nextDouble(), rocket.y + random.nextDouble(), rocket.z + offset.z + random.nextDouble()), motion)
        }
    }

    private fun add(rocket: RocketEntity, type: ParticleOptions, at: Vec3, motion: Vec3) =
        rocket.level().addParticle(type, true, true, at.x, at.y, at.z, motion.x, motion.y, motion.z)

    private const val FAR = 160.0
    private val CENTER = listOf(0.0 to 0.0)
    private val SIDES = listOf(1.0 to 0.0, -1.0 to 0.0, 0.0 to 1.0, 0.0 to -1.0)
    private val DIAGONALS = listOf(0.7 to 0.7, -0.7 to 0.7, -0.7 to -0.7, 0.7 to -0.7)
    private val STEAM = listOf(Vec3(0.4, 0.0, 0.0) to Vec3(0.11, -0.5, -0.03), Vec3(-0.8, 0.0, 0.0) to Vec3(-0.2, -0.5, -0.03),
        Vec3(-0.2, 0.0, 0.4) to Vec3(0.0, -0.5, 0.16), Vec3(-0.2, 0.0, -0.4) to Vec3(0.0, -0.5, -0.16))
}
