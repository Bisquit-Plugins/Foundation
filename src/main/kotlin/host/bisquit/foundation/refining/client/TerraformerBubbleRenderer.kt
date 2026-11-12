package host.bisquit.foundation.refining.client

import com.mojang.blaze3d.vertex.PoseStack
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.refining.Terraformer
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.world.phys.AABB

/** The imported sphere with the terraformer's green bubble tint. */
class TerraformerBubbleRenderer : BlockEntityRenderer<Terraformer> {
    private data class Point(val x: Float, val y: Float, val z: Float, val u: Float, val v: Float)
    private val mesh by lazy {
        val vertices = mutableListOf<List<Float>>()
        val texture = mutableListOf<List<Float>>()
        val faces = mutableListOf<List<Point>>()
        Minecraft.getInstance().resourceManager.getResourceOrThrow(Foundation.id("models/obj/sphere.obj")).openAsReader().useLines { lines ->
            lines.forEach { line ->
                val parts = line.trim().split(Regex("\\s+"))
                when (parts.first()) {
                    "v" -> vertices.add(parts.drop(1).map(String::toFloat))
                    "vt" -> texture.add(parts.drop(1).map(String::toFloat))
                    "f" -> {
                        val points = parts.drop(1).map { face ->
                            val indices = face.split('/').map(String::toInt)
                            val v = vertices[indices[0] - 1]
                            val uv = texture[indices[1] - 1]
                            Point(v[0], v[1], v[2], uv[0], 1f - uv[1])
                        }
                        faces.add(if (points.size == 3) points + points.last() else points)
                    }
                }
            }
        }
        faces
    }

    override fun render(machine: Terraformer, partialTick: Float, poses: PoseStack, buffers: MultiBufferSource, light: Int, overlay: Int) {
        if (!machine.bubbleVisible || machine.radius <= 0) return
        poses.pushPose()
        poses.translate(.5, 1.0, .5)
        poses.scale(machine.radius, machine.radius, machine.radius)
        val pose = poses.last()
        val consumer = buffers.getBuffer(RenderType.entityTranslucentEmissive(Foundation.id("textures/block/bubble.png")))
        mesh.forEach { face -> face.forEach { point ->
            consumer.addVertex(pose, point.x, point.y, point.z).setColor(31, 127, 31, 30).setUv(point.u, point.v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(pose, point.x, point.y, point.z)
        } }
        poses.popPose()
    }

    override fun getRenderBoundingBox(machine: Terraformer) = AABB(machine.blockPos).inflate(machine.radius.toDouble())
    override fun shouldRenderOffScreen(machine: Terraformer) = true
}
