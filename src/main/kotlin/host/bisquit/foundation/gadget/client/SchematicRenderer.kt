package host.bisquit.foundation.gadget.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import com.mojang.math.Axis
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.gadget.HangingSchematic
import host.bisquit.foundation.gadget.Schematics
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.core.registries.BuiltInRegistries

internal class SchematicRenderer(context: EntityRendererProvider.Context) : EntityRenderer<HangingSchematic>(context) {
    override fun getTextureLocation(entity: HangingSchematic) = Foundation.id(
        "textures/item/${Schematics.items[BuiltInRegistries.ITEM.getKey(entity.item.item).path] ?: "schematic_buggy"}.png")

    override fun render(entity: HangingSchematic, yaw: Float, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int) {
        pose.pushPose()
        pose.mulPose(Axis.YP.rotationDegrees(180f - entity.yRot))
        pose.scale(0.0625f, 0.0625f, 0.0625f)
        val consumer = buffers.getBuffer(RenderType.entitySolid(getTextureLocation(entity)))
        for (i in 0 until 2) for (j in 0 until 2) {
            val a = -16f + (i + 1) * 16
            val b = -16f + i * 16
            val c = -16f + (j + 1) * 16
            val d = -16f + j * 16
            val u0 = (32 - i * 16) / 32f
            val u1 = (32 - (i + 1) * 16) / 32f
            val v0 = (32 - j * 16) / 32f
            val v1 = (32 - (j + 1) * 16) / 32f
            face(consumer, pose, light, 0f, 0f, -1f,
                Vertex(a, d, -0.5f, u1, v0), Vertex(b, d, -0.5f, u0, v0),
                Vertex(b, c, -0.5f, u0, v1), Vertex(a, c, -0.5f, u1, v1))
            face(consumer, pose, light, 0f, 0f, 1f,
                Vertex(a, c, 0.5f, 0.75f, 0f), Vertex(b, c, 0.5f, 0.8125f, 0f),
                Vertex(b, d, 0.5f, 0.8125f, 0.0625f), Vertex(a, d, 0.5f, 0.75f, 0.0625f))
            face(consumer, pose, light, 0f, 1f, 0f,
                Vertex(a, c, -0.5f, 0.75f, 0.001953125f), Vertex(b, c, -0.5f, 0.8125f, 0.001953125f),
                Vertex(b, c, 0.5f, 0.8125f, 0.001953125f), Vertex(a, c, 0.5f, 0.75f, 0.001953125f))
            face(consumer, pose, light, 0f, -1f, 0f,
                Vertex(a, d, 0.5f, 0.75f, 0.001953125f), Vertex(b, d, 0.5f, 0.8125f, 0.001953125f),
                Vertex(b, d, -0.5f, 0.8125f, 0.001953125f), Vertex(a, d, -0.5f, 0.75f, 0.001953125f))
            face(consumer, pose, light, -1f, 0f, 0f,
                Vertex(a, c, 0.5f, 0.7519531f, 0f), Vertex(a, d, 0.5f, 0.7519531f, 0.0625f),
                Vertex(a, d, -0.5f, 0.7519531f, 0.0625f), Vertex(a, c, -0.5f, 0.7519531f, 0f))
            face(consumer, pose, light, 1f, 0f, 0f,
                Vertex(b, c, -0.5f, 0.7519531f, 0f), Vertex(b, d, -0.5f, 0.7519531f, 0.0625f),
                Vertex(b, d, 0.5f, 0.7519531f, 0.0625f), Vertex(b, c, 0.5f, 0.7519531f, 0f))
        }
        pose.popPose()
        super.render(entity, yaw, partialTick, pose, buffers, light)
    }

    private data class Vertex(val x: Float, val y: Float, val z: Float, val u: Float, val v: Float)

    private fun face(consumer: VertexConsumer, pose: PoseStack, light: Int, nx: Float, ny: Float, nz: Float, vararg vertices: Vertex) {
        for (vertex in vertices) consumer.addVertex(pose.last(), vertex.x, vertex.y, vertex.z)
            .setColor(-1).setUv(vertex.u, vertex.v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
            .setNormal(pose.last(), nx, ny, nz)
    }
}
