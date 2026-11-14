package host.bisquit.foundation.gsmachine.client

import com.mojang.blaze3d.vertex.PoseStack
import host.bisquit.foundation.gsmachine.GasBurnerBlockEntity
import host.bisquit.foundation.gsmachine.GasCollectorBlockEntity
import host.bisquit.foundation.machine.MachineBlockEntity
import host.bisquit.foundation.oxygen.Breathability
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.particle.PortalParticle
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer
import net.minecraft.client.renderer.texture.TextureAtlas
import net.minecraft.core.particles.DustParticleOptions
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.phys.Vec3
import java.util.WeakHashMap

/** Emits legacy gas effects once per game tick, independent of the client's frame rate. */
class GsGasEffects<T : MachineBlockEntity> : BlockEntityRenderer<T> {
    private val emitted = WeakHashMap<T, Long>()

    override fun render(machine: T, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int, overlay: Int) {
        val world = machine.level ?: return
        if (emitted.put(machine, world.gameTime) == world.gameTime) return
        val pos = machine.blockPos
        if (machine is GasBurnerBlockEntity && machine.active && !Breathability.isBreathable(world, Vec3.atCenterOf(pos.above()))) {
            for (x in -1..1) for (z in -1..1) {
                world.addParticle(ParticleTypes.SMOKE, pos.x + 0.5 + x * 0.2, pos.y + 1.1, pos.z + 0.5 + z * 0.2, 0.0, 0.01, 0.0)
                world.addParticle(ParticleTypes.FLAME, pos.x + 0.5 + x * 0.1, pos.y + 0.9, pos.z + 0.5 + z * 0.1, 0.0, 0.0001, 0.0)
            }
        }
        if (machine !is GasCollectorBlockEntity) return
        if (machine.active && world.gameTime % 10 == 0L) repeat(50) {
            val direction = if (world.random.nextBoolean()) 1 else -1
            val client = Minecraft.getInstance()
            val level = client.level ?: return@repeat
            client.particleEngine.add(CollectedGasParticle(level,
                Vec3(pos.x + world.random.nextFloat().toDouble(), pos.y + 1 + world.random.nextFloat().toDouble(), pos.z + 0.5 + 0.25 * direction),
                Vec3((world.random.nextFloat() - 0.5) * 0.5, (world.random.nextFloat() - 0.5) * 0.5, world.random.nextFloat() * 2.0 * direction)))
        }
        if (!machine.visible) return
        val min = -machine.radius
        val max = machine.radius + 1
        fun dust(x: Int, y: Int, z: Int) =
            world.addParticle(DustParticleOptions.REDSTONE, (pos.x + x).toDouble(), (pos.y + y).toDouble(), (pos.z + z).toDouble(), 0.0, 0.0, 0.0)
        for (y in 0..max) {
            if (y == 0 || y == max) {
                for (x in min..max) { dust(x, y, min); dust(x, y, max) }
                for (z in min + 1 until max) { dust(min, y, z); dust(max, y, z) }
            } else {
                dust(min, y, min); dust(min, y, max); dust(max, y, min); dust(max, y, max)
            }
        }
    }

    override fun shouldRenderOffScreen(machine: T) = true
}

/** Galacticraft's oxygen particle uses the portal motion and generic sprites, with a fixed size and gas tint. */
private class CollectedGasParticle(level: ClientLevel, private val origin: Vec3, motion: Vec3) :
    PortalParticle(level, origin.x, origin.y, origin.z, motion.x, motion.y, motion.z) {
    init {
        quadSize = 0.1f
        hasPhysics = false
        setColor(0.8f, 0.7f, 0.6f)
        val particles = Minecraft.getInstance().textureManager.getTexture(TextureAtlas.LOCATION_PARTICLES) as TextureAtlas
        setSprite(particles.getSprite(ResourceLocation.withDefaultNamespace("generic_${random.nextInt(8)}")))
    }

    override fun tick() {
        xo = x; yo = y; zo = z
        val fraction = age.toFloat() / lifetime
        val distance = 1 - (-fraction + fraction * fraction * 2)
        setPos(origin.x + xd * distance, origin.y + yd * distance + 1 - fraction, origin.z + zd * distance)
        if (age++ >= lifetime) remove()
    }
}
