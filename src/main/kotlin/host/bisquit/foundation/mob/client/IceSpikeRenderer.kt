package host.bisquit.foundation.mob.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import com.mojang.math.Axis
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.mob.IceSpike
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.entity.state.ArrowRenderState
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.client.renderer.texture.OverlayTexture

/** An arrow-shaped spike: two end caps and four fins, drawn full bright. */
internal class IceSpikeRenderer(context: EntityRendererProvider.Context) : EntityRenderer<IceSpike, ArrowRenderState>(context) {
    override fun createRenderState() = ArrowRenderState()

    override fun extractRenderState(entity: IceSpike, state: ArrowRenderState, partialTicks: Float) {
        super.extractRenderState(entity, state, partialTicks)
        state.xRot = entity.getXRot(partialTicks)
        state.yRot = entity.getYRot(partialTicks)
    }

    override fun submit(state: ArrowRenderState, pose: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        pose.pushPose()
        pose.rotateDegrees(Axis.YP, state.yRot - 90f)
        pose.rotateDegrees(Axis.ZP, state.xRot)
        pose.rotateDegrees(Axis.XP, 45f)
        pose.scale(0.05625f, 0.05625f, 0.05625f)
        pose.translate(-4f, 0f, 0f)
        collector.submitCustomGeometry(pose, TYPE) { at, buffer ->
            buffer.vertex(at, -7f, -2f, -2f, 0f, 0.15625f, -1f, 0f, 0f)
            buffer.vertex(at, -7f, -2f, 2f, 0.15625f, 0.15625f, -1f, 0f, 0f)
            buffer.vertex(at, -7f, 2f, 2f, 0.15625f, 0.3125f, -1f, 0f, 0f)
            buffer.vertex(at, -7f, 2f, -2f, 0f, 0.3125f, -1f, 0f, 0f)
            buffer.vertex(at, -7f, 2f, -2f, 0f, 0.15625f, 1f, 0f, 0f)
            buffer.vertex(at, -7f, 2f, 2f, 0.15625f, 0.15625f, 1f, 0f, 0f)
            buffer.vertex(at, -7f, -2f, 2f, 0.15625f, 0.3125f, 1f, 0f, 0f)
            buffer.vertex(at, -7f, -2f, -2f, 0f, 0.3125f, 1f, 0f, 0f)
        }
        repeat(4) {
            pose.rotateDegrees(Axis.XP, 90f)
            collector.submitCustomGeometry(pose, TYPE) { at, buffer ->
                buffer.vertex(at, -8f, -2f, 0f, 0f, 0f, 0f, 1f, 0f)
                buffer.vertex(at, 8f, -2f, 0f, 0.5f, 0f, 0f, 1f, 0f)
                buffer.vertex(at, 8f, 2f, 0f, 0.5f, 0.15625f, 0f, 1f, 0f)
                buffer.vertex(at, -8f, 2f, 0f, 0f, 0.15625f, 0f, 1f, 0f)
            }
        }
        pose.popPose()
        super.submit(state, pose, collector, camera)
    }

    private fun VertexConsumer.vertex(pose: PoseStack.Pose, x: Float, y: Float, z: Float, u: Float, v: Float, nx: Float, ny: Float, nz: Float) {
        addVertex(pose, x, y, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(pose, nx, ny, nz)
    }

    private companion object {
        val TYPE = RenderTypes.entityCutout(Foundation.id("textures/model/particles/ice_spike.png"))
    }
}
