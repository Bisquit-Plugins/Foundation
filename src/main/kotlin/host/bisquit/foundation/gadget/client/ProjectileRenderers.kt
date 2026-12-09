package host.bisquit.foundation.gadget.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.gadget.Grapple
import host.bisquit.foundation.gadget.MeteorChunk
import host.bisquit.foundation.gadget.SmallAsteroid
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.block.BlockModelRenderState
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart
import net.minecraft.client.renderer.block.model.BlockDisplayContext
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.entity.state.EntityRenderState
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.util.Mth
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey
import org.joml.Quaternionf
import org.joml.Vector3f

internal class MeteorChunkRenderState : EntityRenderState() {
    var hot = false
    var yaw = 0f
    var pitch = 0f
}

internal class MeteorChunkRenderer(context: EntityRendererProvider.Context) : EntityRenderer<MeteorChunk, MeteorChunkRenderState>(context) {
    private val model = context.bakeLayer(GadgetClient.METEOR)
    init { shadowRadius = 0.1f }

    override fun createRenderState() = MeteorChunkRenderState()

    override fun extractRenderState(entity: MeteorChunk, state: MeteorChunkRenderState, partialTicks: Float) {
        super.extractRenderState(entity, state, partialTicks)
        state.hot = entity.hot
        state.yaw = Mth.lerp(partialTicks, entity.yRotO, entity.yRot)
        state.pitch = Mth.lerp(partialTicks, entity.xRotO, entity.xRot)
    }

    override fun submit(state: MeteorChunkRenderState, pose: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        pose.pushPose()
        pose.scale(0.3f, 0.3f, 0.3f)
        pose.rotateDegrees(Axis.XP, state.yaw)
        pose.rotateDegrees(Axis.ZP, state.pitch)
        collector.submitModelPart(model, pose, RenderTypes.entityCutout(if (state.hot) HOT_TEXTURE else TEXTURE),
            state.lightCoords, OverlayTexture.NO_OVERLAY, null)
        pose.popPose()
        super.submit(state, pose, collector, camera)
    }

    private companion object {
        val TEXTURE = Foundation.id("textures/block/meteor_chunk.png")
        val HOT_TEXTURE = Foundation.id("textures/block/meteor_chunk_hot.png")
    }
}

internal class SmallAsteroidRenderState : EntityRenderState() {
    val block = BlockModelRenderState()
    var yaw = 0f
    var pitch = 0f
}

internal class SmallAsteroidRenderer(context: EntityRendererProvider.Context) :
    EntityRenderer<SmallAsteroid, SmallAsteroidRenderState>(context) {
    private val blocks = context.blockModelResolver
    private val rock by lazy { BuiltInRegistries.BLOCK.getValue(Foundation.id("asteroid_rock")).defaultBlockState() }

    override fun createRenderState() = SmallAsteroidRenderState()

    override fun extractRenderState(entity: SmallAsteroid, state: SmallAsteroidRenderState, partialTicks: Float) {
        super.extractRenderState(entity, state, partialTicks)
        state.yaw = Mth.lerp(partialTicks, entity.yRotO, entity.yRot)
        state.pitch = Mth.lerp(partialTicks, entity.xRotO, entity.xRot)
        blocks.update(state.block, rock, DISPLAY)
    }

    override fun submit(state: SmallAsteroidRenderState, pose: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        pose.pushPose()
        pose.translate(0.0, 0.5, 0.0)
        pose.rotateDegrees(Axis.XP, state.pitch)
        pose.rotateDegrees(Axis.YP, state.yaw)
        pose.translate(-0.5, -0.5, -0.5)
        state.block.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor)
        pose.popPose()
        super.submit(state, pose, collector, camera)
    }

    private companion object {
        val DISPLAY: BlockDisplayContext = BlockDisplayContext.create()
    }
}

internal class GrappleRenderState : EntityRenderState() {
    val turn = Quaternionf()
    /** From the hook's tie ring to the shooter's hand, or null without a shooter in view. */
    var rope: Vec3? = null
    val ring = Vector3f()
}

internal class GrappleRenderer(context: EntityRendererProvider.Context) : EntityRenderer<Grapple, GrappleRenderState>(context) {
    override fun createRenderState() = GrappleRenderState()
    override fun affectedByCulling(entity: Grapple) = false

    override fun extractRenderState(entity: Grapple, state: GrappleRenderState, partialTicks: Float) {
        super.extractRenderState(entity, state, partialTicks)
        state.turn.set(Axis.YP.rotationDegrees(Mth.lerp(partialTicks, entity.yRotO, entity.yRot) - 90))
            .mul(Axis.ZP.rotationDegrees(Mth.lerp(partialTicks, entity.xRotO, entity.xRot) - 180))
            .mul(Axis.XP.rotationDegrees(Mth.lerp(partialTicks, entity.previousRoll, entity.roll)))
        state.turn.transform(RING_X, 0f, 0f, state.ring)
        state.rope = entity.shooter?.let { player ->
            player.getRopeHoldPosition(partialTicks).subtract(entity.getPosition(partialTicks))
                .subtract(state.ring.x.toDouble(), state.ring.y.toDouble(), state.ring.z.toDouble())
        }
    }

    override fun submit(state: GrappleRenderState, pose: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        state.rope?.let { delta ->
            val ring = state.ring
            val width = Minecraft.getInstance().gameRenderer.gameRenderState().windowRenderState.appropriateLineWidth
            collector.submitCustomGeometry(pose, RenderTypes.lines()) { transform, consumer ->
                fun point(fraction: Float) = Vector3f(ring.x + delta.x.toFloat() * fraction,
                    ring.y + delta.y.toFloat() * (fraction * fraction + fraction) * 0.5f, ring.z + delta.z.toFloat() * fraction)
                for (segment in 0 until 16) {
                    val start = point(segment / 16f)
                    val end = point((segment + 1) / 16f)
                    val normal = Vector3f(end).sub(start).normalize()
                    for (vertex in listOf(start, end)) {
                        consumer.addVertex(transform, vertex.x, vertex.y, vertex.z).setColor(203, 203, 192, 255)
                            .setNormal(transform, normal.x, normal.y, normal.z).setLineWidth(width)
                    }
                }
            }
        }
        pose.pushPose()
        pose.rotate(state.turn)
        val part = Minecraft.getInstance().modelManager.getStandaloneModel(GRAPPLE_MODEL)
        if (part != null) collector.submitMultiLayerBlockModel(pose, listOf(part), false, BlockModelRenderState.EMPTY_TINTS,
            state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor)
        pose.popPose()
        super.submit(state, pose, collector, camera)
    }

    companion object {
        /** Where the rope ties on: the far side of the ring at the tail, along the model's x axis. */
        private const val RING_X = 0.17f
        val GRAPPLE_MODEL = StandaloneModelKey<BlockStateModelPart> { "foundation:grapple" }
        val GRAPPLE_UNBAKED = SimpleUnbakedStandaloneModel.simpleModelWrapper(Foundation.id("entity/grapple"))
    }
}
