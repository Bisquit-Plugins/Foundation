package host.bisquit.space.world.settlement.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import com.mojang.math.Axis
import host.bisquit.space.BisquitSpace
import host.bisquit.space.world.settlement.HangingSchematic
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.texture.OverlayTexture

class SchematicRenderer(context: EntityRendererProvider.Context) : EntityRenderer<HangingSchematic>(context) {
    override fun getTextureLocation(entity: HangingSchematic) = BisquitSpace.id("textures/item/" + if (entity.schematic == 0) "schematic_buggy.png" else "schematic_rocket_t2.png")
    override fun render(entity: HangingSchematic, yaw: Float, partialTick: Float, poses: PoseStack, buffers: MultiBufferSource, light: Int) {
        poses.pushPose()
        poses.mulPose(Axis.YP.rotationDegrees(180f - yaw))
        val vertices = buffers.getBuffer(RenderType.entitySolid(getTextureLocation(entity)))
        val pose = poses.last()
        for (i in 0..1) for (j in 0..1) {
            val a = i.toFloat(); val b = a - 1; val c = j.toFloat(); val d = c - 1
            val u1 = 1f - i / 2f; val u2 = u1 - 0.5f
            val v1 = 1f - j / 2f; val v2 = v1 - 0.5f
            fun face(nx: Float, ny: Float, nz: Float, vararg coordinates: Float) {
                for (k in coordinates.indices step 5) vertices.vertex(pose, coordinates[k], coordinates[k + 1], coordinates[k + 2], coordinates[k + 3], coordinates[k + 4], nx, ny, nz, light)
            }
            face(0f, 0f, -1f, a,d,-0.03125f,u2,v1, b,d,-0.03125f,u1,v1, b,c,-0.03125f,u1,v2, a,c,-0.03125f,u2,v2)
            face(0f, 0f, 1f, a,c,0.03125f,0.75f,0f, b,c,0.03125f,0.8125f,0f, b,d,0.03125f,0.8125f,0.0625f, a,d,0.03125f,0.75f,0.0625f)
            face(0f, 1f, 0f, a,c,-0.03125f,0.75f,0.001953125f, b,c,-0.03125f,0.8125f,0.001953125f, b,c,0.03125f,0.8125f,0.001953125f, a,c,0.03125f,0.75f,0.001953125f)
            face(0f, -1f, 0f, a,d,0.03125f,0.75f,0.001953125f, b,d,0.03125f,0.8125f,0.001953125f, b,d,-0.03125f,0.8125f,0.001953125f, a,d,-0.03125f,0.75f,0.001953125f)
            face(-1f, 0f, 0f, a,c,0.03125f,0.7519531f,0f, a,d,0.03125f,0.7519531f,0.0625f, a,d,-0.03125f,0.7519531f,0.0625f, a,c,-0.03125f,0.7519531f,0f)
            face(1f, 0f, 0f, b,c,-0.03125f,0.7519531f,0f, b,d,-0.03125f,0.7519531f,0.0625f, b,d,0.03125f,0.7519531f,0.0625f, b,c,0.03125f,0.7519531f,0f)
        }
        poses.popPose()
        super.render(entity, yaw, partialTick, poses, buffers, light)
    }
}
private fun VertexConsumer.vertex(pose: PoseStack.Pose, x: Float, y: Float, z: Float, u: Float, v: Float, nx: Float, ny: Float, nz: Float, light: Int) {
    addVertex(pose, x, y, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz)
}
