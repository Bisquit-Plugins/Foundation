package host.bisquit.foundation.mob.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import com.mojang.math.Axis
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.mob.IceSpike
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.util.Mth

internal class IceSpikeRenderer(context: EntityRendererProvider.Context) : EntityRenderer<IceSpike>(context) {
    override fun getTextureLocation(entity: IceSpike) = Foundation.id("textures/model/particles/ice_spike.png")

    override fun render(entity: IceSpike, yaw: Float, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int) {
        pose.pushPose()
        pose.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partialTick, entity.yRotO, entity.yRot) - 90f))
        pose.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partialTick, entity.xRotO, entity.xRot)))
        pose.mulPose(Axis.XP.rotationDegrees(45f))
        pose.scale(0.05625f, 0.05625f, 0.05625f)
        pose.translate(-4f, 0f, 0f)
        val buffer = buffers.getBuffer(RenderType.entityCutout(getTextureLocation(entity)))
        vertex(pose, buffer, -7f, -2f, -2f, 0f, 0.15625f, -1f, 0f, 0f)
        vertex(pose, buffer, -7f, -2f, 2f, 0.15625f, 0.15625f, -1f, 0f, 0f)
        vertex(pose, buffer, -7f, 2f, 2f, 0.15625f, 0.3125f, -1f, 0f, 0f)
        vertex(pose, buffer, -7f, 2f, -2f, 0f, 0.3125f, -1f, 0f, 0f)
        vertex(pose, buffer, -7f, 2f, -2f, 0f, 0.15625f, 1f, 0f, 0f)
        vertex(pose, buffer, -7f, 2f, 2f, 0.15625f, 0.15625f, 1f, 0f, 0f)
        vertex(pose, buffer, -7f, -2f, 2f, 0.15625f, 0.3125f, 1f, 0f, 0f)
        vertex(pose, buffer, -7f, -2f, -2f, 0f, 0.3125f, 1f, 0f, 0f)
        repeat(4) {
            pose.mulPose(Axis.XP.rotationDegrees(90f))
            vertex(pose, buffer, -8f, -2f, 0f, 0f, 0f, 0f, 1f, 0f)
            vertex(pose, buffer, 8f, -2f, 0f, 0.5f, 0f, 0f, 1f, 0f)
            vertex(pose, buffer, 8f, 2f, 0f, 0.5f, 0.15625f, 0f, 1f, 0f)
            vertex(pose, buffer, -8f, 2f, 0f, 0f, 0.15625f, 0f, 1f, 0f)
        }
        pose.popPose()
        super.render(entity, yaw, partialTick, pose, buffers, light)
    }

    private fun vertex(pose: PoseStack, buffer: VertexConsumer, x: Float, y: Float, z: Float, u: Float, v: Float, nx: Float, ny: Float, nz: Float) {
        buffer.addVertex(pose.last(), x, y, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(15728880).setNormal(pose.last(), nx, ny, nz)
    }
}
