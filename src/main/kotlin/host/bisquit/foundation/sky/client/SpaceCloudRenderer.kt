package host.bisquit.foundation.sky.client

import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.BufferBuilder
import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.Tesselator
import com.mojang.blaze3d.vertex.VertexBuffer
import com.mojang.blaze3d.vertex.VertexFormat
import host.bisquit.foundation.sky.Clouds
import host.bisquit.foundation.sky.SkyColor
import host.bisquit.foundation.sky.SkyData
import host.bisquit.foundation.sky.SkyProfile
import net.minecraft.client.CloudStatus
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.renderer.GameRenderer
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent
import net.neoforged.neoforge.common.NeoForge
import org.joml.Matrix4f
import java.util.Random
import kotlin.math.ceil
import kotlin.math.floor

internal class SpaceCloudRenderer(private val profile: SkyProfile) {
    private val levels = listOf(0f) + profile.cloudLayers.levels
    private val offsets = levels.indices.map { if (it == 0) 0f to 0f else (Random().nextInt(1000) + 100f) to (Random().nextInt(1000) + 100f) }
    private val layers = levels.map { Layer<Settings>() }
    private val baseLayer = Layer<BaseSettings>()

    init {
        NeoForge.EVENT_BUS.addListener { _: ClientPlayerNetworkEvent.LoggingOut -> (layers + baseLayer).forEach(Layer<*>::release) }
    }
    private var cloudTicks = 0.0
    private var lastTicks: Int? = null

    fun render(level: ClientLevel, ticks: Int, partialTick: Float, camX: Double, camY: Double, camZ: Double, modelView: Matrix4f) {
        val options = Minecraft.getInstance().options
        val mode = options.cloudsType
        if (mode == CloudStatus.OFF) return
        val elapsed = lastTicks?.let { (ticks - it).coerceAtLeast(0) } ?: 0
        val speed = if (profile.clouds == Clouds.BASE) if (level.getThunderLevel(partialTick) > 0f) 4.0 else 1.0
            else profile.cloudLayers.speed.toDouble()
        cloudTicks += elapsed * speed
        lastTicks = ticks
        RenderSystem.disableCull()
        RenderSystem.enableBlend()
        RenderSystem.defaultBlendFunc()
        RenderSystem.setShader(GameRenderer::getRendertypeCloudsShader)
        RenderSystem.setShaderTexture(0, SkyData.cloudTexture)
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f)
        try {
            if (profile.clouds == Clouds.BASE) base(partialTick, camX, camY, camZ, speed)
            else for (index in layers.indices) layered(PoseStack().apply { mulPose(modelView) }, partialTick, camX, camY, camZ, index, mode == CloudStatus.FANCY, options.effectiveRenderDistance)
        } finally {
            RenderSystem.colorMask(true, true, true, true)
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f)
            RenderSystem.enableCull()
            RenderSystem.disableBlend()
            RenderSystem.defaultBlendFunc()
        }
    }

    /** Drawn through the model-view matrix vanilla has already applied for the cloud pass, so [pose] holds no camera rotation. */
    private fun base(partialTick: Float, camX: Double, camY: Double, camZ: Double, speed: Double) {
        val shader = GameRenderer.getRendertypeCloudsShader() ?: return
        var viewX = (camX + (cloudTicks - speed + partialTick * speed) * .029999999329447746) / 12.0
        var viewZ = (camZ + 3.0 * .029999999329447746) / 12.0
        viewX -= floor(viewX / 2048.0) * 2048.0
        viewZ -= floor(viewZ / 2048.0) * 2048.0
        val height = profile.cloudHeight - camY.toFloat() + .33f
        val xOffset = (viewX - floor(viewX - 6.0)).toFloat()
        val zOffset = (viewZ - floor(viewZ - 6.0)).toFloat()
        val alpha = (1f - camY.toFloat() / 700f).coerceIn(0f, 1f)
        val buffer = baseLayer.buffer(BaseSettings(floor(viewX).toInt(), floor(viewZ).toInt(), height > -5f, height <= 5f), ::buildBase)
        val matrix = Matrix4f(RenderSystem.getModelViewMatrix()).scale(12f, 1f, 12f).translate(-xOffset, height, -zOffset)
        RenderSystem.setShaderColor(1f, 1f, 1f, alpha)
        buffer.bind()
        repeat(2) { pass ->
            RenderSystem.colorMask(pass != 0, pass != 0, pass != 0, pass != 0)
            buffer.drawWithShader(matrix, RenderSystem.getProjectionMatrix(), shader)
        }
        VertexBuffer.unbind()
    }

    /** The base clouds around the origin; [base] moves them by the camera's offset within a cloud cell and the cloud height. */
    private fun buildBase(settings: BaseSettings): VertexBuffer {
        val vertices = CloudVertices(Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL),
            Matrix4f(), settings.u / 256f, settings.v / 256f, 1f / 256f, 1f, GRAY)
        for (x in -1..2) for (z in -1..2) {
            val u = x * 8f
            val v = z * 8f
            if (settings.bottom) vertices.horizontal(u, v, u + 8f, v + 8f, 0f, u, v, u + 8f, v + 8f, gray(1f))
            if (settings.top) vertices.horizontal(u, v, u + 8f, v + 8f, 4f - .0009765625f, u, v, u + 8f, v + 8f, gray(1f))
            for (slice in 0..7) {
                if (x > -1) vertices.xFace(u + slice, v, v + 8f, 0f, 4f, u + slice + .5f, v, v + 8f, gray(1f))
                if (x <= 1) vertices.xFace(u + slice + 1f - .0009765625f, v, v + 8f, 0f, 4f, u + slice + .5f, v, v + 8f, gray(1f))
                if (z > -1) vertices.zFace(v + slice, u, u + 8f, 0f, 4f, v + slice + .5f, u, u + 8f, gray(1f))
                if (z <= 1) vertices.zFace(v + slice + 1f - .0009765625f, u, u + 8f, 0f, 4f, v + slice + .5f, u, u + 8f, gray(1f))
            }
        }
        return upload(vertices)
    }

    private fun layered(pose: PoseStack, partialTick: Float, camX: Double, camY: Double, camZ: Double, index: Int, fancy: Boolean, distance: Int) {
        val shader = GameRenderer.getRendertypeCloudsShader() ?: return
        val scale = if (fancy) 12 else 8
        val x = camX + (cloudTicks + partialTick) * .03 + offsets[index].first
        val z = camZ + offsets[index].second + if (fancy) .33 * scale else 0.0
        val u = x.toInt() / scale - if (x < 0) 1 else 0
        val v = z.toInt() / scale - if (z < 0) 1 else 0
        val buffer = layers[index].buffer(Settings(fancy, distance, u % 256, v % 256), ::buildLayer)
        pose.pushPose()
        pose.translate(u * scale - x, profile.cloudHeight - camY + .33 + levels[index] * if (fancy) 5.0 else 1.0, v * scale - z)
        buffer.bind()
        repeat(2) { pass ->
            RenderSystem.colorMask(pass != 0, pass != 0, pass != 0, pass != 0)
            buffer.drawWithShader(pose.last().pose(), RenderSystem.getProjectionMatrix(), shader)
        }
        VertexBuffer.unbind()
        pose.popPose()
    }

    private fun buildLayer(settings: Settings): VertexBuffer {
        val scale = if (settings.fancy) 12f else 8f
        fun ceilToScale(value: Float) = ceil(value / scale) * scale
        val end = ceilToScale(settings.distance * 2f * 16f)
        val step = ceilToScale(end * 2f / 12f)
        val pixels = 1f / 256f / scale
        val tint = profile.cloudLayers.color
        val vertices = CloudVertices(Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL),
            Matrix4f(), settings.u / 256f, settings.v / 256f, pixels, .8f, tint)
        fun face(shade: Float) = SkyColor(tint.red * shade, tint.green * shade, tint.blue * shade)
        var x0 = -end
        while (x0 < end) {
            val x1 = minOf(end, x0 + step)
            var z0 = -end
            while (z0 < end) {
                val z1 = minOf(end, z0 + step)
                vertices.horizontal(x0, z0, x1, z1, 0f, x0, z0, x1, z1, gray(if (settings.fancy) .7f else 1f))
                if (settings.fancy) {
                    vertices.horizontal(x0, z0, x1, z1, 4f, x0, z0, x1, z1, face(1f))
                    var slice = x0
                    while (slice < x1) {
                        if (slice > -2f * scale) vertices.xFace(slice + .001f, z0, z1, 0f, 4f, slice, z0, z1, face(.9f), scale)
                        slice += scale
                        if (slice <= 2f * scale) vertices.xFace(slice - .001f, z0, z1, 0f, 4f, slice - scale, z0, z1, face(.9f), scale)
                    }
                    slice = z0
                    while (slice < z1) {
                        if (slice > -2f * scale) vertices.zFace(slice + .001f, x0, x1, 0f, 4f, slice, x0, x1, face(.8f), scale)
                        slice += scale
                        if (slice <= 2f * scale) vertices.zFace(slice - .001f, x0, x1, 0f, 4f, slice - scale, x0, x1, face(.8f), scale)
                    }
                }
                z0 = z1
            }
            x0 = x1
        }
        return upload(vertices)
    }

    private fun upload(vertices: CloudVertices) = VertexBuffer(VertexBuffer.Usage.STATIC).also {
        it.bind()
        it.upload(vertices.buffer.buildOrThrow())
        VertexBuffer.unbind()
    }

    private companion object {
        val GRAY = SkyColor(150f / 255f, 150f / 255f, 150f / 255f)
        fun gray(shade: Float) = SkyColor(shade, shade, shade)
    }

    private data class Settings(val fancy: Boolean, val distance: Int, val u: Int, val v: Int)
    private data class BaseSettings(val u: Int, val v: Int, val bottom: Boolean, val top: Boolean)

    /** A cloud buffer rebuilt whenever the settings it was built from change. */
    private class Layer<S : Any> {
        private var buffer: VertexBuffer? = null
        private var settings: S? = null

        fun buffer(next: S, build: (S) -> VertexBuffer): VertexBuffer {
            val current = buffer
            if (current != null && settings == next) return current
            current?.close()
            return build(next).also { buffer = it; settings = next }
        }

        fun release() {
            buffer?.close()
            buffer = null
            settings = null
        }
    }

    /** Cloud quads colored [tint] times each face's shade, as 1.12 multiplied the vertex colors by the cloud color. */
    private class CloudVertices(val buffer: BufferBuilder, val matrix: Matrix4f, val uOffset: Float, val vOffset: Float,
        val pixels: Float, val alpha: Float, val tint: SkyColor) {
        private fun vertex(x: Float, y: Float, z: Float, u: Float, v: Float, shade: SkyColor) {
            buffer.addVertex(matrix, x, y, z).setUv(u * pixels + uOffset, v * pixels + vOffset)
                .setColor(tint.red * shade.red, tint.green * shade.green, tint.blue * shade.blue, alpha).setNormal(0f, 1f, 0f)
        }

        fun horizontal(x0: Float, z0: Float, x1: Float, z1: Float, y: Float, u0: Float, v0: Float, u1: Float, v1: Float, shade: SkyColor) {
            vertex(x0, y, z1, u0, v1, shade)
            vertex(x1, y, z1, u1, v1, shade)
            vertex(x1, y, z0, u1, v0, shade)
            vertex(x0, y, z0, u0, v0, shade)
        }

        fun xFace(x: Float, z0: Float, z1: Float, y0: Float, y1: Float, u: Float, v0: Float, v1: Float, shade: SkyColor, width: Float = 0f) {
            vertex(x, y0, z1, u, v1, shade)
            vertex(x, y1, z1, u + width, v1, shade)
            vertex(x, y1, z0, u + width, v0, shade)
            vertex(x, y0, z0, u, v0, shade)
        }

        fun zFace(z: Float, x0: Float, x1: Float, y0: Float, y1: Float, v: Float, u0: Float, u1: Float, shade: SkyColor, width: Float = 0f) {
            vertex(x0, y1, z, u0, v + width, shade)
            vertex(x1, y1, z, u1, v + width, shade)
            vertex(x1, y0, z, u1, v, shade)
            vertex(x0, y0, z, u0, v, shade)
        }
    }
}
