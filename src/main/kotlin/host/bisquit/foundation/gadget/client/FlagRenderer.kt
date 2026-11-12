package host.bisquit.foundation.gadget.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.gadget.Flag
import host.bisquit.foundation.space.celestialBody
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.culling.Frustum
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.texture.OverlayTexture
import kotlin.math.sin

internal class FlagRenderer(context: EntityRendererProvider.Context) : EntityRenderer<Flag>(context) {
    private val model = context.bakeLayer(GadgetClient.FLAG)
    init { shadowRadius = 1f }
    override fun getTextureLocation(entity: Flag) = Foundation.id("textures/model/flag.png")

    override fun shouldRender(entity: Flag, camera: Frustum, x: Double, y: Double, z: Double) =
        entity.shouldRender(x, y, z) && camera.isVisible(entity.boundingBox.inflate(1.0, 2.0, 1.0))

    override fun render(entity: Flag, yaw: Float, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int) {
        pose.pushPose()
        var seed = entity.id * 493286711L
        seed = seed * seed * 4392167121L + seed * 98761L
        fun jitter(shift: Int) = (((seed shr shift and 7L) + 0.5) / 8.0 - 0.5) * 0.004
        pose.translate(jitter(16), jitter(20) + 1.5, jitter(24))
        pose.mulPose(Axis.YP.rotationDegrees(180f - entity.facingAngle))
        pose.scale(-1f, -1f, 1f)
        model.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(entity))), light, OverlayTexture.NO_OVERLAY)
        pose.scale(0.5f, 0.5f, 0.5f)
        pose.translate(0f, -2.1f, 0f)
        val design = entity.design
        val wind = entity.level().celestialBody?.value()?.environment?.atmosphere?.wind ?: 1f
        val ticks = entity.tickCount + partialTick
        val consumer = buffers.getBuffer(RenderType.debugQuads())
        val transform = pose.last()
        for (x in 0 until design.width) {
            fun offset(column: Int) = (sin(ticks / 2.0 + column * 50 + 3) / 25 * column / 30 * wind).toFloat()
            val offset = offset(x)
            val ahead = offset(x + 1)
            for (y in 0 until design.height) {
                val color = design.colors[y * design.width + x]
                val red = (color shr 16 and 255) / 256f
                val green = (color shr 8 and 255) / 256f
                val blue = (color and 255) / 256f
                consumer.addVertex(transform, x / 24f, y / 24f + offset, offset).setColor(red, green, blue, 1f)
                consumer.addVertex(transform, x / 24f, (y + 1) / 24f + offset, offset).setColor(red, green, blue, 1f)
                consumer.addVertex(transform, (x + 1) / 24f, (y + 1) / 24f + ahead, ahead).setColor(red, green, blue, 1f)
                consumer.addVertex(transform, (x + 1) / 24f, y / 24f + ahead, ahead).setColor(red, green, blue, 1f)
            }
        }
        pose.popPose()
        super.render(entity, yaw, partialTick, pose, buffers, light)
    }
}
