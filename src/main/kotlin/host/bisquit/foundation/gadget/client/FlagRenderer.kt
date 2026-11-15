package host.bisquit.foundation.gadget.client

import com.mojang.blaze3d.platform.NativeImage
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import com.mojang.math.Axis
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.gadget.Flag
import host.bisquit.foundation.gadget.FlagDesign
import host.bisquit.foundation.space.celestialBody
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.renderer.LightTexture
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.culling.Frustum
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.texture.DynamicTexture
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.resources.ResourceLocation
import kotlin.math.sin

internal class FlagRenderer(context: EntityRendererProvider.Context) : EntityRenderer<Flag>(context) {
    private val model = context.bakeLayer(GadgetClient.FLAG)
    init { shadowRadius = 0f }
    override fun getTextureLocation(entity: Flag) = TEXTURE

    override fun shouldRender(entity: Flag, camera: Frustum, x: Double, y: Double, z: Double) =
        entity.shouldRender(x, y, z) && camera.isVisible(entity.boundingBox.inflate(1.0, 2.0, 1.0))

    /** The cloth is one strip per design column, each edge waving with its column as the per-pixel quads did. */
    override fun render(entity: Flag, yaw: Float, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int) {
        pose.pushPose()
        var seed = entity.id * 493286711L
        seed = seed * seed * 4392167121L + seed * 98761L
        fun jitter(shift: Int) = (((seed shr shift and 7L) + 0.5) / 8.0 - 0.5) * 0.004
        pose.translate(jitter(16), jitter(20) + 1.5, jitter(24))
        pose.mulPose(Axis.YP.rotationDegrees(180f - entity.facingAngle))
        pose.scale(-1f, -1f, 1f)
        model.render(pose, buffers.getBuffer(MODEL_TYPE), light, OverlayTexture.NO_OVERLAY)
        pose.scale(0.5f, 0.5f, 0.5f)
        pose.translate(0f, -2.1f, 0f)
        val design = entity.design
        val wind = entity.level().celestialBody?.value()?.environment?.atmosphere?.wind ?: 1f
        val ticks = entity.tickCount + partialTick
        val consumer = buffers.getBuffer(RenderType.text(FlagTextures.texture(entity, design)))
        val transform = pose.last()
        val top = design.height / 24f
        fun offset(column: Int) = (sin(ticks / 2.0 + column * 50 + 3) / 25 * column / 30 * wind).toFloat()
        var offset = offset(0)
        for (x in 0 until design.width) {
            val ahead = offset(x + 1)
            val left = x / 24f
            val right = (x + 1) / 24f
            val u0 = x / design.width.toFloat()
            val u1 = (x + 1) / design.width.toFloat()
            vertex(consumer, transform, left, offset, offset, u0, 0f)
            vertex(consumer, transform, left, top + offset, offset, u0, 1f)
            vertex(consumer, transform, right, top + ahead, ahead, u1, 1f)
            vertex(consumer, transform, right, ahead, ahead, u1, 0f)
            vertex(consumer, transform, right, ahead, ahead, u1, 0f)
            vertex(consumer, transform, right, top + ahead, ahead, u1, 1f)
            vertex(consumer, transform, left, top + offset, offset, u0, 1f)
            vertex(consumer, transform, left, offset, offset, u0, 0f)
            offset = ahead
        }
        pose.popPose()
        super.render(entity, yaw, partialTick, pose, buffers, light)
    }

    private fun vertex(consumer: VertexConsumer, pose: PoseStack.Pose, x: Float, y: Float, z: Float, u: Float, v: Float) {
        consumer.addVertex(pose, x, y, z).setColor(-1).setUv(u, v).setLight(LightTexture.FULL_BRIGHT)
    }

    private companion object {
        val TEXTURE: ResourceLocation = Foundation.id("textures/model/flag.png")
        val MODEL_TYPE: RenderType = RenderType.entityCutoutNoCull(TEXTURE)
    }
}

/**
 * One uploaded texture per rendered flag, rebuilt when its design changes and released when the flag leaves the level.
 * Locations are reused so the memoized render types stay bounded by the number of flags in view at once.
 */
internal object FlagTextures {
    private class Entry(val design: FlagDesign, val location: ResourceLocation)
    private val entries = HashMap<Flag, Entry>()
    private val free = ArrayDeque<ResourceLocation>()
    private var created = 0

    fun texture(flag: Flag, design: FlagDesign): ResourceLocation {
        entries[flag]?.let { if (it.design === design) return it.location }
        release(flag)
        val image = NativeImage(design.width, design.height, false)
        for (y in 0 until design.height) for (x in 0 until design.width) {
            val color = design.colors[y * design.width + x]
            fun channel(shift: Int) = ((color shr shift and 255) * 255 + 128) / 256
            image.setPixelRGBA(x, y, (0xFF shl 24) or (channel(0) shl 16) or (channel(8) shl 8) or channel(16))
        }
        val location = free.removeLastOrNull() ?: Foundation.id("dynamic/flag_${created++}")
        Minecraft.getInstance().textureManager.register(location, DynamicTexture(image))
        entries[flag] = Entry(design, location)
        return location
    }

    fun prune(level: ClientLevel?) {
        if (entries.isEmpty()) return
        entries.keys.filter { it.isRemoved || it.level() !== level }.forEach(::release)
    }

    private fun release(flag: Flag) {
        entries.remove(flag)?.let {
            Minecraft.getInstance().textureManager.release(it.location)
            free += it.location
        }
    }
}
