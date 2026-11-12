package host.bisquit.foundation.rocket.client

import host.bisquit.foundation.rocket.RocketFeature
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.particle.ParticleProvider
import net.minecraft.client.particle.ParticleRenderType
import net.minecraft.client.particle.SpriteSet
import net.minecraft.client.particle.TextureSheetParticle
import net.minecraft.core.particles.SimpleParticleType
import net.minecraft.util.Mth
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent

/** Shared look of the launch particles: the generic smoke sheet run backwards, growing in over the first frames. */
private abstract class LaunchParticle(level: ClientLevel, x: Double, y: Double, z: Double, protected val sprites: SpriteSet) :
    TextureSheetParticle(level, x, y, z, 0.0, 0.0, 0.0) {
    protected var baseSize = 0f

    override fun getQuadSize(partialTick: Float) = baseSize * Mth.clamp((age + partialTick) / lifetime * 32f, 0f, 1f)

    override fun getRenderType(): ParticleRenderType = ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT

    protected fun pickSprite() = setSprite(sprites.get(lifetime - age.coerceAtMost(lifetime), lifetime))
}

/** Rocket exhaust flame. Burns out into smoke; [launched] flames are big, idle ones on the pad tiny. */
private class FlameParticle(
    level: ClientLevel, x: Double, y: Double, z: Double, dx: Double, dy: Double, dz: Double,
    private val launched: Boolean, blue: Boolean, sprites: SpriteSet,
) : LaunchParticle(level, x, y, z, sprites) {
    init {
        xd = dx
        yd = dy
        zd = dz
        if (blue) setColor(0.3f, 0.5f, 1f) else setColor(1f, 120f / 255f + random.nextFloat() / 3, 55f / 255f)
        baseSize = quadSize * if (launched) 4f else 0.1f
        hasPhysics = true
        pickSprite()
    }

    override fun tick() {
        xo = x
        yo = y
        zo = z
        if (age++ >= lifetime) {
            val smoke = if (launched) listOf(RocketFeature.launchSmoke, RocketFeature.launchSmokeLarge)
            else listOf(RocketFeature.launchSmokeIdle, RocketFeature.launchSmokeLargeIdle, RocketFeature.launchSmokeIdle, RocketFeature.launchSmokeLargeIdle)
            smoke.forEach { level.addParticle(it.get(), x, y + random.nextDouble() * 2, z, xd, yd, zd) }
            remove()
            return
        }
        pickSprite()
        yd += 0.001
        move(xd, yd, zd)
        gCol += 0.01f
        if (y == yo) {
            xd *= 1.1
            zd *= 1.1
        }
        xd *= 0.96
        yd *= 0.96
        zd *= 0.96
    }

    override fun getLightColor(partialTick: Float) = 15728880
}

/** The lander's engine: a short pale blue-white burst that shrinks and cools to blue without leaving smoke. */
private class LanderFlameParticle(
    level: ClientLevel, x: Double, y: Double, z: Double, dx: Double, dy: Double, dz: Double, sprites: SpriteSet,
) : LaunchParticle(level, x, y, z, sprites) {
    init {
        xd = xd * 0.1 + dx
        yd = dy
        zd = zd * 0.1 + dz
        setColor(200f / 255f, 200f / 255f, 200f / 255f + random.nextFloat() / 3)
        baseSize = quadSize * 8f
        lifetime = 5
        hasPhysics = true
        pickSprite()
    }

    override fun tick() {
        xo = x
        yo = y
        zo = z
        if (age++ >= lifetime) return remove()
        pickSprite()
        move(xd, yd, zd)
        gCol -= 0.09f
        rCol -= 0.09f
        if (y == yo) {
            xd *= 1.1
            zd *= 1.1
        }
        baseSize *= 0.96f
        xd *= 0.96
        yd *= 0.96
        zd *= 0.96
    }

    override fun getLightColor(partialTick: Float) = 15728880
}

/** Grey smoke left behind by the flame; [size] 1 or 2.5. Idle smoke billows sideways and lasts longer. */
private class SmokeParticle(
    level: ClientLevel, x: Double, y: Double, z: Double, dx: Double, dy: Double, dz: Double,
    size: Float, launched: Boolean, sprites: SpriteSet,
) : LaunchParticle(level, x, y, z, sprites) {
    init {
        xd = xd * 0.1 + dx
        yd = yd * 0.1 + dy
        zd = zd * 0.1 + dz
        val grey = random.nextFloat() * 0.3f + 0.6f
        setColor(grey, grey, grey)
        baseSize = quadSize * 0.75f * size * 3
        if (launched) lifetime = (lifetime * size).toInt() + 10
        else {
            xd += random.nextDouble() / 2 - 0.25
            yd += random.nextDouble() / 20
            zd += random.nextDouble() / 2 - 0.25
            lifetime += 30
        }
        hasPhysics = true
        pickSprite()
    }

    override fun tick() {
        xo = x
        yo = y
        zo = z
        if (age++ >= lifetime) {
            remove()
            return
        }
        pickSprite()
        yd -= 0.005
        move(xd, yd, zd)
    }
}

internal object RocketParticles {
    fun register(event: RegisterParticleProvidersEvent) {
        flame(event, RocketFeature.launchFlame.get(), launched = true, blue = false)
        flame(event, RocketFeature.launchFlameIdle.get(), launched = false, blue = false)
        flame(event, RocketFeature.blueFlame.get(), launched = true, blue = true)
        smoke(event, RocketFeature.launchSmoke.get(), 1f, true)
        smoke(event, RocketFeature.launchSmokeIdle.get(), 1f, false)
        smoke(event, RocketFeature.launchSmokeLarge.get(), 2.5f, true)
        smoke(event, RocketFeature.launchSmokeLargeIdle.get(), 2.5f, false)
        event.registerSpriteSet(RocketFeature.landerFlame.get()) { sprites ->
            ParticleProvider { _, level, x, y, z, dx, dy, dz -> LanderFlameParticle(level, x, y, z, dx, dy, dz, sprites) }
        }
    }

    private fun flame(event: RegisterParticleProvidersEvent, type: SimpleParticleType, launched: Boolean, blue: Boolean) =
        event.registerSpriteSet(type) { sprites ->
            ParticleProvider { _, level, x, y, z, dx, dy, dz -> FlameParticle(level, x, y, z, dx, dy, dz, launched, blue, sprites) }
        }

    private fun smoke(event: RegisterParticleProvidersEvent, type: SimpleParticleType, size: Float, launched: Boolean) =
        event.registerSpriteSet(type) { sprites ->
            ParticleProvider { _, level, x, y, z, dx, dy, dz -> SmokeParticle(level, x, y, z, dx, dy, dz, size, launched, sprites) }
        }
}
