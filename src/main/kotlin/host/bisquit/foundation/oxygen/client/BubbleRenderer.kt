package host.bisquit.foundation.oxygen.client

import com.mojang.blaze3d.vertex.PoseStack
import host.bisquit.foundation.Foundation
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState
import net.minecraft.client.renderer.feature.ModelFeatureRenderer
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3

class BubbleRenderState : BlockEntityRenderState() {
    var radius = 0f
}

/**
 * A machine's bubble: the imported sphere's vertices and UVs with the original bubble texture, tinted [color] (0xRRGGBB) at the
 * texture's own faint alpha. [radius] is 0 while the bubble is hidden.
 */
class BubbleRenderer<T : BlockEntity>(private val color: Int, private val radius: (T) -> Float) : BlockEntityRenderer<T, BubbleRenderState> {
    private class Point(val x: Float, val y: Float, val z: Float, val u: Float, val v: Float)

    /** Faces as one flat list of points, four per quad. */
    private val mesh by lazy {
        val vertices = mutableListOf<List<Float>>()
        val texture = mutableListOf<List<Float>>()
        val faces = mutableListOf<Point>()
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
                        faces.addAll(points)
                        if (points.size == 3) faces.add(points.last())
                    }
                }
            }
        }
        faces.toTypedArray()
    }

    private val renderType = RenderTypes.entityTranslucentEmissive(Foundation.id("textures/block/bubble.png"))

    override fun createRenderState() = BubbleRenderState()

    override fun extractRenderState(machine: T, state: BubbleRenderState, partialTicks: Float, cameraPosition: Vec3,
        breakProgress: ModelFeatureRenderer.CrumblingOverlay?) {
        super.extractRenderState(machine, state, partialTicks, cameraPosition, breakProgress)
        state.radius = radius(machine)
    }

    override fun submit(state: BubbleRenderState, poseStack: PoseStack, submitNodeCollector: SubmitNodeCollector, camera: CameraRenderState) {
        val radius = state.radius
        if (radius <= 0) return
        poseStack.pushPose()
        poseStack.translate(.5, 1.0, .5)
        poseStack.scale(radius, radius, radius)
        submitNodeCollector.submitCustomGeometry(poseStack, renderType) { pose, consumer ->
            for (point in mesh) {
                consumer.addVertex(pose, point.x, point.y, point.z).setColor(color shr 16 and 255, color shr 8 and 255, color and 255, 255)
                    .setUv(point.u, point.v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(pose, point.x, point.y, point.z)
            }
        }
        poseStack.popPose()
    }

    override fun getRenderBoundingBox(machine: T) = AABB(machine.blockPos).inflate(radius(machine).toDouble())
    override fun shouldRenderOffScreen() = true
}
