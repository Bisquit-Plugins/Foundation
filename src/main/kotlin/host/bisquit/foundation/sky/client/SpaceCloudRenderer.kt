package host.bisquit.foundation.sky.client

import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.BufferBuilder
import com.mojang.blaze3d.vertex.ByteBufferBuilder
import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.renderpearl.api.buffers.GpuBuffer
import com.mojang.renderpearl.api.commands.RenderPass
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology
import com.mojang.blaze3d.pipeline.RenderPipeline
import com.mojang.renderpearl.api.textures.FilterMode
import com.mojang.renderpearl.api.textures.GpuTextureView
import host.bisquit.foundation.sky.Clouds
import host.bisquit.foundation.sky.SkyColor
import host.bisquit.foundation.sky.SkyData
import host.bisquit.foundation.sky.SkyProfile
import net.minecraft.client.CloudStatus
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.pipeline.RenderPipelines
import net.minecraft.client.renderer.oit.OitRenderPassProvider
import net.minecraft.client.renderer.oit.OitStage
import net.minecraft.client.renderer.state.level.LevelRenderState
import net.minecraft.client.renderer.texture.AbstractTexture
import net.minecraft.util.LightCoordsUtil
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.client.CustomCloudsRenderer
import org.joml.Matrix4f
import org.joml.Matrix4fc
import org.joml.Vector4f
import java.util.Random
import kotlin.math.ceil
import kotlin.math.floor

/**
 * AsmodeusCore's clouds: [Clouds.BASE] is 1.12's cloud sheet, [Clouds.LAYERED] stacks textured layers tinted by the
 * profile. Layer meshes are rebuilt only when the camera crosses a cloud cell or the settings change; they take the
 * sky's light, so they darken at night.
 */
class SpaceCloudRenderer(private val profile: SkyProfile) : CustomCloudsRenderer {
    private class Draw(val buffer: GpuBuffer, val vertices: Int, val pose: Matrix4fc, val alpha: Float = 1f)

    private val levels = listOf(0f) + profile.cloudLayers.levels
    private val offsets = levels.indices.map { if (it == 0) 0f to 0f else (Random().nextInt(1000) + 100f) to (Random().nextInt(1000) + 100f) }
    private val layers = levels.map { Layer<Settings>() }
    private val baseLayer = Layer<BaseSettings>()
    private val draws = mutableListOf<Draw>()
    private var texture: AbstractTexture? = null
    private var cloudTicks = 0.0
    private var lastTicks: Long? = null

    override fun prepare(levelRenderState: LevelRenderState, camPos: Vec3, cloudStatus: CloudStatus, cloudColor: Int, cloudHeight: Float,
        cloudRange: Int, modelViewMatrix: Matrix4fc) {
        draws.clear()
        texture = Minecraft.getInstance().textureManager.getTexture(SkyData.cloudTexture)
        val ticks = levelRenderState.gameTime
        val partialTick = levelRenderState.worldPartialTicks
        val elapsed = lastTicks?.let { (ticks - it).coerceAtLeast(0L) } ?: 0L
        val thunder = levelRenderState.getRenderData(SkyFrame.KEY)?.state?.thunder ?: 0f
        val speed = if (profile.clouds == Clouds.BASE) if (thunder > 0f) 4.0 else 1.0 else profile.cloudLayers.speed.toDouble()
        cloudTicks += elapsed * speed
        lastTicks = ticks
        if (profile.clouds == Clouds.BASE) base(partialTick, camPos, speed)
        else for (index in layers.indices) layered(partialTick, camPos, index, cloudStatus == CloudStatus.FANCY, cloudRange)
        RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).requestIndexCount((draws.maxOfOrNull { it.vertices } ?: 0) / 4 * 6)
    }

    override fun renderClouds(levelRenderState: LevelRenderState, cloudStatus: CloudStatus, modelViewMatrix: Matrix4fc, renderPass: RenderPass): Boolean {
        draw(renderPass, SkyPipelines.cloudDepth, modelViewMatrix)
        draw(renderPass, SkyPipelines.clouds, modelViewMatrix)
        return true
    }

    override fun renderCloudsOit(levelRenderState: LevelRenderState, cloudStatus: CloudStatus, modelViewMatrix: Matrix4fc, stage: OitStage,
        mainDepthTextureView: GpuTextureView, params: OitRenderPassProvider.Parameters): Boolean {
        if (draws.isNotEmpty()) OitRenderPassProvider.createRenderPass(stage, { "Foundation clouds" }, params).use { pass ->
            draw(pass, RenderPipelines.OIT_WEATHER.getPipeline(stage), modelViewMatrix)
        }
        return true
    }

    private fun draw(pass: RenderPass, pipeline: RenderPipeline, view: Matrix4fc) {
        if (draws.isEmpty()) return
        val texture = texture ?: return
        val indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS)
        RenderSystem.bindDefaultUniforms(pass)
        pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline))
        pass.setUniform("Sampler0", texture.textureView, texture.sampler)
        pass.setUniform("Sampler2", Minecraft.getInstance().gameRenderer.lightmap(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR))
        for (draw in draws) {
            pass.setUniform("DynamicTransforms", RenderSystem.getDynamicUniforms().writeTransform(Matrix4f(view).mul(draw.pose), Vector4f(1f, 1f, 1f, draw.alpha)))
            pass.setVertexBuffer(0, draw.buffer.slice())
            pass.setIndexBuffer(indices.getBuffer(draw.vertices / 4 * 6), indices.type())
            pass.drawIndexed(draw.vertices / 4 * 6, 1, 0, 0, 0)
        }
    }

    /** 1.12's cloud sheet, moved by the camera's offset within a cloud cell and the cloud height. */
    private fun base(partialTick: Float, camera: Vec3, speed: Double) {
        var viewX = (camera.x + (cloudTicks - speed + partialTick * speed) * .029999999329447746) / 12.0
        var viewZ = (camera.z + 3.0 * .029999999329447746) / 12.0
        viewX -= floor(viewX / 2048.0) * 2048.0
        viewZ -= floor(viewZ / 2048.0) * 2048.0
        val height = profile.cloudHeight - camera.y.toFloat() + .33f
        val xOffset = (viewX - floor(viewX - 6.0)).toFloat()
        val zOffset = (viewZ - floor(viewZ - 6.0)).toFloat()
        val alpha = (1f - camera.y.toFloat() / 700f).coerceIn(0f, 1f)
        val settings = BaseSettings(floor(viewX).toInt(), floor(viewZ).toInt(), height > -5f, height <= 5f)
        val (buffer, vertices) = baseLayer.buffer(settings, ::buildBase) ?: return
        draws += Draw(buffer, vertices, Matrix4f().scale(12f, 1f, 12f).translate(-xOffset, height, -zOffset), alpha)
    }

    /** The base clouds around the origin; [base] moves them into place. */
    private fun buildBase(settings: BaseSettings) = CloudVertices(settings.u / 256f, settings.v / 256f, 1f / 256f, 1f, GRAY).apply {
        for (x in -1..2) for (z in -1..2) {
            val u = x * 8f
            val v = z * 8f
            if (settings.bottom) horizontal(u, v, u + 8f, v + 8f, 0f, u, v, u + 8f, v + 8f, gray(1f))
            if (settings.top) horizontal(u, v, u + 8f, v + 8f, 4f - .0009765625f, u, v, u + 8f, v + 8f, gray(1f))
            for (slice in 0..7) {
                if (x > -1) xFace(u + slice, v, v + 8f, 0f, 4f, u + slice + .5f, v, v + 8f, gray(1f))
                if (x <= 1) xFace(u + slice + 1f - .0009765625f, v, v + 8f, 0f, 4f, u + slice + .5f, v, v + 8f, gray(1f))
                if (z > -1) zFace(v + slice, u, u + 8f, 0f, 4f, v + slice + .5f, u, u + 8f, gray(1f))
                if (z <= 1) zFace(v + slice + 1f - .0009765625f, u, u + 8f, 0f, 4f, v + slice + .5f, u, u + 8f, gray(1f))
            }
        }
    }

    private fun layered(partialTick: Float, camera: Vec3, index: Int, fancy: Boolean, distance: Int) {
        val scale = if (fancy) 12 else 8
        val x = camera.x + (cloudTicks + partialTick) * .03 + offsets[index].first
        val z = camera.z + offsets[index].second + if (fancy) .33 * scale else 0.0
        val u = x.toInt() / scale - if (x < 0) 1 else 0
        val v = z.toInt() / scale - if (z < 0) 1 else 0
        val (buffer, vertices) = layers[index].buffer(Settings(fancy, distance, u % 256, v % 256), ::buildLayer) ?: return
        draws += Draw(buffer, vertices, Matrix4f().translate((u * scale - x).toFloat(),
            (profile.cloudHeight - camera.y + .33 + levels[index] * if (fancy) 5.0 else 1.0).toFloat(), (v * scale - z).toFloat()))
    }

    private fun buildLayer(settings: Settings): CloudVertices {
        val scale = if (settings.fancy) 12f else 8f
        fun ceilToScale(value: Float) = ceil(value / scale) * scale
        val end = ceilToScale(settings.distance * 2f * 16f)
        val step = ceilToScale(end * 2f / 12f)
        val pixels = 1f / 256f / scale
        val tint = profile.cloudLayers.color
        fun face(shade: Float) = SkyColor(tint.red * shade, tint.green * shade, tint.blue * shade)
        return CloudVertices(settings.u / 256f, settings.v / 256f, pixels, .8f, tint).apply {
            var x0 = -end
            while (x0 < end) {
                val x1 = minOf(end, x0 + step)
                var z0 = -end
                while (z0 < end) {
                    val z1 = minOf(end, z0 + step)
                    horizontal(x0, z0, x1, z1, 0f, x0, z0, x1, z1, gray(if (settings.fancy) .7f else 1f))
                    if (settings.fancy) {
                        horizontal(x0, z0, x1, z1, 4f, x0, z0, x1, z1, face(1f))
                        var slice = x0
                        while (slice < x1) {
                            if (slice > -2f * scale) xFace(slice + .001f, z0, z1, 0f, 4f, slice, z0, z1, face(.9f), scale)
                            slice += scale
                            if (slice <= 2f * scale) xFace(slice - .001f, z0, z1, 0f, 4f, slice - scale, z0, z1, face(.9f), scale)
                        }
                        slice = z0
                        while (slice < z1) {
                            if (slice > -2f * scale) zFace(slice + .001f, x0, x1, 0f, 4f, slice, x0, x1, face(.8f), scale)
                            slice += scale
                            if (slice <= 2f * scale) zFace(slice - .001f, x0, x1, 0f, 4f, slice - scale, x0, x1, face(.8f), scale)
                        }
                    }
                    z0 = z1
                }
                x0 = x1
            }
        }
    }

    private companion object {
        val GRAY = SkyColor(150f / 255f, 150f / 255f, 150f / 255f)
        val SKY_LIT = LightCoordsUtil.pack(0, 15)
        fun gray(shade: Float) = SkyColor(shade, shade, shade)
    }

    private data class Settings(val fancy: Boolean, val distance: Int, val u: Int, val v: Int)
    private data class BaseSettings(val u: Int, val v: Int, val bottom: Boolean, val top: Boolean)

    /** A cloud mesh uploaded once and rebuilt whenever the settings it was built from change. */
    private class Layer<S : Any> {
        private var buffer: Pair<GpuBuffer, Int>? = null
        private var settings: S? = null

        fun buffer(next: S, build: (S) -> CloudVertices): Pair<GpuBuffer, Int>? {
            if (settings == next) return buffer
            buffer?.first?.close()
            settings = next
            return build(next).upload().also { buffer = it }
        }
    }

    /** Cloud quads colored [tint] times each face's shade, as 1.12 multiplied the vertex colors by the cloud color. */
    private class CloudVertices(val uOffset: Float, val vOffset: Float, val pixels: Float, val alpha: Float, val tint: SkyColor) {
        private val memory = ByteBufferBuilder(65536)
        private val buffer = BufferBuilder(memory, PrimitiveTopology.QUADS, DefaultVertexFormat.PARTICLE)

        private fun vertex(x: Float, y: Float, z: Float, u: Float, v: Float, shade: SkyColor) {
            buffer.addVertex(x, y, z).setUv(u * pixels + uOffset, v * pixels + vOffset)
                .setColor(tint.red * shade.red, tint.green * shade.green, tint.blue * shade.blue, alpha).setLight(SKY_LIT)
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

        /** The mesh as a GPU buffer and its vertex count, or null when it is empty. */
        fun upload(): Pair<GpuBuffer, Int>? = memory.use {
            buffer.build()?.use { mesh ->
                RenderSystem.getDevice().createBuffer({ "Foundation clouds" }, GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer()) to mesh.drawState().vertexCount()
            }
        }
    }
}
