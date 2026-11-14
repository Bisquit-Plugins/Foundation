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
        faces.flatten().flatMap { listOf(it.x, it.y, it.z, it.u, it.v) }.toFloatArray()
    }

    override fun render(machine: Terraformer, partialTick: Float, poses: PoseStack, buffers: MultiBufferSource, light: Int, overlay: Int) {
        if (!machine.bubbleVisible || machine.radius <= 0) return
        poses.pushPose()
        poses.translate(.5, 1.0, .5)
        poses.scale(machine.radius, machine.radius, machine.radius)
        val pose = poses.last()
        val consumer = buffers.getBuffer(RenderType.entityTranslucentEmissive(TEXTURE))
        val mesh = mesh
        for (i in mesh.indices step 5) {
            val x = mesh[i]
            val y = mesh[i + 1]
            val z = mesh[i + 2]
            consumer.addVertex(pose, x, y, z).setColor(31, 127, 31, 30).setUv(mesh[i + 3], mesh[i + 4])
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(pose, x, y, z)
        }
        poses.popPose()
    }

    override fun getRenderBoundingBox(machine: Terraformer) = AABB(machine.blockPos).inflate(machine.radius.toDouble())
    override fun shouldRenderOffScreen(machine: Terraformer) = true

    private companion object {
        val TEXTURE = Foundation.id("textures/block/bubble.png")
    }
}
