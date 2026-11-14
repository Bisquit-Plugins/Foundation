package host.bisquit.foundation.fixture.client

import host.bisquit.foundation.fixture.GeyserParticle
import net.minecraft.client.Camera
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.particle.ParticleRenderType
import net.minecraft.client.particle.TextureSheetParticle
import net.minecraft.client.renderer.texture.TextureAtlas
import net.minecraft.resources.ResourceLocation
import kotlin.math.max
import com.mojang.blaze3d.vertex.VertexConsumer

internal class GeyserGasParticle(level: ClientLevel, x: Double, y: Double, z: Double, dx: Double, dy: Double, dz: Double, private val options: GeyserParticle) :
    TextureSheetParticle(level, x, y, z, 0.0, 0.0, 0.0) {
    private val initialSize: Float
    private val triton = level.dimension().location().path.endsWith("triton")
    private var textureIndex = -1

    init {
        if (options.acid) {
            xd = xd * 0.1 + dx / 10
            yd = yd * 0.1 + dy
            zd = zd * 0.1 + dz / 10
            rCol = 0.8f + random.nextFloat() * 0.10000001f
            gCol = rCol
            bCol = random.nextFloat() * 0.10000001f
            quadSize *= options.scale
            lifetime = ((8.0 / (random.nextDouble() * 0.8 + 0.2)).toInt() * options.scale).toInt()
        } else {
            xd = dx
            yd = dy
            zd = dz
            setColor(options.color.x, options.color.y, options.color.z)
            quadSize *= 5f * options.scale
            lifetime = (8.0 / (random.nextDouble() * 0.8 + 0.2)).toInt() + options.age
        }
        initialSize = quadSize
        texture(options.texture)
    }

    private fun texture(index: Int) {
        if (index == textureIndex) return
        textureIndex = index
        val atlas = Minecraft.getInstance().textureManager.getTexture(TextureAtlas.LOCATION_PARTICLES) as TextureAtlas
        setSprite(atlas.getSprite(when (index) { 17 -> SPLASH; 32 -> BUBBLE; 48 -> FLAME; else -> GENERIC[index.coerceIn(0, 7)] }))
    }

    override fun tick() {
        xo = x
        yo = y
        zo = z
        if (age++ >= lifetime) { remove(); return }
        if (options.acid) {
            texture(7 - age * 8 / lifetime)
            yd += 0.004
            move(xd, yd, zd)
            yd *= 0.9899999785423279
            xd *= 1.001
            zd *= 1.001
        } else {
            if (age > lifetime / 10 && options.gravity) yd -= 0.04 * options.speed
            yd += 0.01 * options.speed
            if (triton && lifetime > 200 && age > lifetime / 2) { xd -= 0.01 * options.speed; yd *= 0.5 }
            move(xd, yd, zd)
            xd *= 0.9599999785423279
            yd *= 0.9599999785423279
            zd *= 0.9599999785423279
        }
        if (onGround) { xd *= 0.699999988079071; zd *= 0.699999988079071 }
    }

    override fun getQuadSize(partialTick: Float): Float {
        if (options.acid) return initialSize * max((age / 11f) * (age / 11f), 0.1f)
        val fraction = (age + partialTick) / lifetime
        return initialSize * (0.5f - fraction * fraction * 0.5f)
    }

    override fun render(consumer: VertexConsumer, camera: Camera, partialTick: Float) {
        if (options.acid) alpha *= 0.994f
        super.render(consumer, camera, partialTick)
    }

    override fun getLightColor(partialTick: Float): Int {
        val light = super.getLightColor(partialTick)
        if (options.acid) return light
        val fraction = ((age + partialTick) / lifetime).coerceIn(0f, 1f)
        return ((light and 255) + (fraction * 240).toInt()).coerceAtMost(240) or (light and -256)
    }
    override fun getRenderType() = ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT

    private companion object {
        val SPLASH: ResourceLocation = ResourceLocation.withDefaultNamespace("splash_0")
        val BUBBLE: ResourceLocation = ResourceLocation.withDefaultNamespace("bubble")
        val FLAME: ResourceLocation = ResourceLocation.withDefaultNamespace("flame")
        val GENERIC = Array(8) { ResourceLocation.withDefaultNamespace("generic_$it") }
    }
}
