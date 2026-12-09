package host.bisquit.foundation.gsmachine.client

import com.mojang.blaze3d.vertex.PoseStack
import host.bisquit.foundation.gsmachine.GasBurnerBlockEntity
import host.bisquit.foundation.gsmachine.GasCollectorBlockEntity
import host.bisquit.foundation.machine.MachineBlockEntity
import host.bisquit.foundation.oxygen.Breathability
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.particle.PortalParticle
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState
import net.minecraft.client.renderer.feature.ModelFeatureRenderer
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.core.particles.DustParticleOptions
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.data.AtlasIds
import net.minecraft.resources.Identifier
import net.minecraft.world.level.Level
import net.minecraft.world.phys.Vec3
import java.util.WeakHashMap

/**
 * Emits legacy effects once per game tick while the block entity is drawn, independent of the client's frame rate.
 * These renderers draw nothing themselves.
 */
abstract class TickEffects<T : MachineBlockEntity> : BlockEntityRenderer<T, BlockEntityRenderState> {
    private val emitted = WeakHashMap<T, Long>()

    override fun createRenderState() = BlockEntityRenderState()

    override fun extractRenderState(machine: T, state: BlockEntityRenderState, partialTicks: Float, cameraPosition: Vec3,
        breakProgress: ModelFeatureRenderer.CrumblingOverlay?) {
        super.extractRenderState(machine, state, partialTicks, cameraPosition, breakProgress)
        val level = machine.level ?: return
        if (emitted.put(machine, level.gameTime) != level.gameTime) emit(machine, level)
    }

    protected abstract fun emit(machine: T, level: Level)

    override fun submit(state: BlockEntityRenderState, poseStack: PoseStack, submitNodeCollector: SubmitNodeCollector, camera: CameraRenderState) {}

    override fun shouldRenderOffScreen() = true
}

/** The gas burner's flame and the gas collector's intake, plus the collector's opt-in outline of the cube it scans. */
class GsGasEffects<T : MachineBlockEntity> : TickEffects<T>() {
    override fun emit(machine: T, level: Level) {
        val pos = machine.blockPos
        if (machine is GasBurnerBlockEntity && machine.active && !Breathability.isBreathable(level, Vec3.atCenterOf(pos.above()))) {
            for (x in -1..1) for (z in -1..1) {
                level.addParticle(ParticleTypes.SMOKE, pos.x + 0.5 + x * 0.2, pos.y + 1.1, pos.z + 0.5 + z * 0.2, 0.0, 0.01, 0.0)
                level.addParticle(ParticleTypes.FLAME, pos.x + 0.5 + x * 0.1, pos.y + 0.9, pos.z + 0.5 + z * 0.1, 0.0, 0.0001, 0.0)
            }
        }
        if (machine !is GasCollectorBlockEntity) return
        val client = Minecraft.getInstance()
        val clientLevel = client.level
        if (machine.active && level.gameTime % 10 == 0L && clientLevel != null) repeat(50) {
            val direction = if (level.random.nextBoolean()) 1 else -1
            client.particleEngine.add(CollectedGasParticle(clientLevel,
                Vec3(pos.x + level.random.nextFloat().toDouble(), pos.y + 1 + level.random.nextFloat().toDouble(), pos.z + 0.5 + 0.25 * direction),
                Vec3((level.random.nextFloat() - 0.5) * 0.5, (level.random.nextFloat() - 0.5) * 0.5, level.random.nextFloat() * 2.0 * direction)))
        }
        if (!machine.visible) return
        val min = -machine.radius
        val max = machine.radius + 1
        fun dust(x: Int, y: Int, z: Int) =
            level.addParticle(DustParticleOptions.REDSTONE, (pos.x + x).toDouble(), (pos.y + y).toDouble(), (pos.z + z).toDouble(), 0.0, 0.0, 0.0)
        for (y in 0..max) {
            if (y == 0 || y == max) {
                for (x in min..max) { dust(x, y, min); dust(x, y, max) }
                for (z in min + 1 until max) { dust(min, y, z); dust(max, y, z) }
            } else {
                dust(min, y, min); dust(min, y, max); dust(max, y, min); dust(max, y, max)
            }
        }
    }
}

/** Galacticraft's oxygen particle uses the portal motion and generic sprites, with a fixed size and gas tint. */
private class CollectedGasParticle(level: ClientLevel, private val origin: Vec3, motion: Vec3) :
    PortalParticle(level, origin.x, origin.y, origin.z, motion.x, motion.y, motion.z, sprite(level)) {
    init {
        quadSize = 0.1f
        hasPhysics = false
        setColor(0.8f, 0.7f, 0.6f)
    }

    override fun tick() {
        xo = x; yo = y; zo = z
        val fraction = age.toFloat() / lifetime
        val distance = 1 - (-fraction + fraction * fraction * 2)
        setPos(origin.x + xd * distance, origin.y + yd * distance + 1 - fraction, origin.z + zd * distance)
        if (age++ >= lifetime) remove()
    }

    private companion object {
        fun sprite(level: ClientLevel) = Minecraft.getInstance().atlasManager.getAtlasOrThrow(AtlasIds.PARTICLES)
            .getSprite(Identifier.withDefaultNamespace("generic_${level.random.nextInt(8)}"))
    }
}
