package host.bisquit.foundation.gsmachine.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.QuadInstance
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.gsmachine.AreaBlockEntity
import host.bisquit.foundation.gsmachine.AreaKind
import host.bisquit.foundation.gsmachine.HydroponicFarmBlockEntity
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.block.BlockModelRenderState
import net.minecraft.client.renderer.block.model.BlockDisplayContext
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState
import net.minecraft.client.renderer.feature.ModelFeatureRenderer
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.client.renderer.texture.TextureAtlas
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.util.ARGB
import net.minecraft.util.LightCoordsUtil
import net.minecraft.world.level.Level
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey
import net.minecraft.client.resources.model.geometry.QuadCollection

class HydroponicRenderState : BlockEntityRenderState() {
    val plant = BlockModelRenderState()
}

/** The imported farm OBJ is baked by its block model; this draws its current plant at the original scale. */
class HydroponicRenderer(context: BlockEntityRendererProvider.Context) : BlockEntityRenderer<HydroponicFarmBlockEntity, HydroponicRenderState> {
    private val blocks = context.blockModelResolver()

    override fun createRenderState() = HydroponicRenderState()

    override fun extractRenderState(farm: HydroponicFarmBlockEntity, state: HydroponicRenderState, partialTicks: Float, cameraPosition: Vec3,
        breakProgress: ModelFeatureRenderer.CrumblingOverlay?) {
        super.extractRenderState(farm, state, partialTicks, cameraPosition, breakProgress)
        val plant = farm.plantState
        if (plant == null) state.plant.clear() else blocks.update(state.plant, plant, DISPLAY)
    }

    override fun submit(state: HydroponicRenderState, poseStack: PoseStack, submitNodeCollector: SubmitNodeCollector, camera: CameraRenderState) {
        if (state.plant.isEmpty) return
        poseStack.pushPose()
        poseStack.translate(0.195, 0.3575, 0.195)
        poseStack.scale(0.65f, 0.65f, 0.65f)
        state.plant.submit(poseStack, submitNodeCollector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0)
        poseStack.popPose()
    }

    private companion object {
        val DISPLAY: BlockDisplayContext = BlockDisplayContext.create()
    }
}

class AreaRenderState : BlockEntityRenderState() {
    var size = 0f
    var color = 0
}

/** The radiation stabiliser's and planet shield's bubble: the bubble model scaled to its size, faintly tinted and unlit. */
class AreaRenderer : BlockEntityRenderer<AreaBlockEntity, AreaRenderState> {
    private val quad = QuadInstance()

    override fun createRenderState() = AreaRenderState()

    override fun extractRenderState(machine: AreaBlockEntity, state: AreaRenderState, partialTicks: Float, cameraPosition: Vec3,
        breakProgress: ModelFeatureRenderer.CrumblingOverlay?) {
        super.extractRenderState(machine, state, partialTicks, cameraPosition, breakProgress)
        state.size = if (machine.visible) machine.bubbleSize else 0f
        state.color = if (machine.kind == AreaKind.RADIATION) ARGB.colorFromFloat(30 / 255f, 0.45f, 0f, 0.1f) else ARGB.colorFromFloat(30 / 255f, 0f, 1f, 1f)
    }

    override fun submit(state: AreaRenderState, poseStack: PoseStack, submitNodeCollector: SubmitNodeCollector, camera: CameraRenderState) {
        if (state.size <= 0f) return
        val quads = Minecraft.getInstance().modelManager.getStandaloneModel(MODEL)?.all ?: return
        poseStack.pushPose()
        poseStack.translate(0.5, 1.0, 0.5)
        poseStack.scale(state.size, state.size, state.size)
        submitNodeCollector.submitCustomGeometry(poseStack, TYPE) { pose, buffer ->
            quad.setColor(state.color)
            quad.setLightCoords(LightCoordsUtil.FULL_BRIGHT)
            quad.setOverlayCoords(OverlayTexture.NO_OVERLAY)
            quads.forEach { buffer.putBakedQuad(pose, it, quad) }
        }
        poseStack.popPose()
    }

    override fun getRenderBoundingBox(machine: AreaBlockEntity) = AABB(machine.blockPos).inflate(machine.bubbleSize.toDouble())
    override fun shouldRenderOffScreen() = true

    companion object {
        val MODEL = StandaloneModelKey<QuadCollection> { "foundation:radiation_stabiliser_bubble" }
        val UNBAKED = SimpleUnbakedStandaloneModel.quadCollection(Foundation.id("block/radiation_stabiliser_bubble"))
        private val TYPE = RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS)
    }
}

/** The opt-in gravity border uses the legacy critical-hit particles, emitted once per game tick. */
class GravityBorderRenderer : TickEffects<AreaBlockEntity>() {
    override fun emit(machine: AreaBlockEntity, level: Level) {
        if (!machine.active || !machine.visible) return
        val radius = machine.radius
        val pos = machine.blockPos
        fun particle(x: Int, y: Int, z: Int) = level.addParticle(ParticleTypes.ENCHANTED_HIT,
            pos.x + x + level.random.nextDouble() - 0.5, pos.y + y + level.random.nextDouble() - 0.5,
            pos.z + z + level.random.nextDouble() - 0.5, 0.0, 0.0, 0.0)
        for (y in -4 until 16) for (offset in -radius..radius + 1) {
            if (offset == -radius || offset == radius + 1 || y == -4 || y == 15) {
                particle(offset, y, -radius)
                particle(offset, y, radius + 1)
                particle(-radius, y, offset)
                particle(radius + 1, y, offset)
            }
        }
    }

    override fun getRenderBoundingBox(machine: AreaBlockEntity) = AABB(machine.blockPos).inflate(machine.radius.toDouble(), 16.0, machine.radius.toDouble())
}
