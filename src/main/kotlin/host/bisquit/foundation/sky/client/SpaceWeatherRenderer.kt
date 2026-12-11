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
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.sky.SkyData
import host.bisquit.foundation.sky.Weather
import net.minecraft.client.Camera
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.renderer.pipeline.RenderPipelines
import net.minecraft.client.renderer.oit.OitStage
import net.minecraft.client.renderer.state.level.LevelRenderState
import net.minecraft.client.renderer.state.level.WeatherRenderState
import net.minecraft.client.renderer.texture.AbstractTexture
import net.minecraft.core.BlockPos
import net.minecraft.util.LightCoordsUtil
import net.minecraft.util.context.ContextKey
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.client.CustomWeatherEffectRenderer
import java.util.Random
import kotlin.math.floor
import kotlin.math.sqrt

/**
 * Rain and dust in space: vanilla's rain columns with the body's own texture, color and fall speed, where it rains
 * regardless of biome. [Weather.NONE] draws nothing and stops vanilla's rain sounds and splashes as well.
 */
class SpaceWeatherRenderer(private val weather: Weather) : CustomWeatherEffectRenderer {
    /** One column of falling rain or dust, relative to the camera, extracted with the level. */
    class Column(val x: Double, val z: Double, val dx: Double, val dz: Double, val upper: Double, val lower: Double, val u: Double,
        val upperV: Double, val lowerV: Double, val alpha: Float, val light: Int)

    private val memory = ByteBufferBuilder(16384)
    private var buffer: GpuBuffer? = null
    private var indexCount = 0
    private var loadedTexture: AbstractTexture? = null

    private val texture = if (weather == Weather.DUST) SkyData.dustTexture else SkyData.rainTexture

    /** Works out this frame's columns around the camera from [level]'s height map and light. */
    fun extract(level: ClientLevel, state: SkyState, renderState: LevelRenderState) {
        val strength = state.rain
        if (weather == Weather.NONE || strength <= 0f) return
        val radius = Minecraft.getInstance().options.weatherRadius().get()
        val camera = state.camera
        val ticks = renderState.gameTime.toInt()
        val partialTick = state.partialTick
        val px = floor(camera.x).toInt()
        val py = floor(camera.y).toInt()
        val pz = floor(camera.z).toInt()
        val random = Random()
        val columns = mutableListOf<Column>()
        for (z in pz - radius..pz + radius) for (x in px - radius..px + radius) {
            val xDifference = (x - px).toFloat()
            val zDifference = (z - pz).toFloat()
            val distance = sqrt(xDifference * xDifference + zDifference * zDifference)
            if (distance == 0f) continue
            val height = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) + 4 - (4.8f * strength).toInt()
            val bottom = maxOf(py - radius, height)
            val top = maxOf(py + radius, height)
            if (bottom == top) continue
            random.setSeed((x * x * 3121 + x * 45238971 xor (z * z * 418711 + z * 13761)).toLong())
            var dy = -(((ticks + x * x * 3121 + x * 45238971 + z * z * 418711 + z * 13761) and 31) + partialTick).toDouble() /
                80.0 * ((if (weather == Weather.VENUS) 3.0 else 6.0) + random.nextDouble())
            val u = if (weather == Weather.DUST) {
                dy = -((ticks and 511) + partialTick) / 512.0
                random.nextDouble() + ticks * .3 * random.nextGaussian().toFloat()
            } else 0.0
            val yOffset = random.nextDouble() / 1.8
            val xc = x + .5 - camera.x
            val zc = z + .5 - camera.z
            val radial = (sqrt(xc * xc + zc * zc) / radius).toFloat()
            columns += Column(xc, zc, -zDifference / distance * .5, xDifference / distance * .5, top - yOffset - camera.y,
                bottom - yOffset - camera.y, u, top * .25 + dy, bottom * .25 + dy,
                (((1f - radial * radial) * .5f + .5f) * strength / .6f).coerceIn(0f, 1f),
                LightCoordsUtil.getLightCoords(level, BlockPos(x, maxOf(height, py), z)))
        }
        renderState.setRenderData(COLUMNS, columns)
    }

    override fun prepare(levelRenderState: LevelRenderState, weatherRenderState: WeatherRenderState, camPos: Vec3) {
        indexCount = 0
        val columns = levelRenderState.getRenderData(COLUMNS) ?: return
        loadedTexture = Minecraft.getInstance().textureManager.getTexture(texture)
        val builder = BufferBuilder(memory, PrimitiveTopology.QUADS, DefaultVertexFormat.PARTICLE)
        val (red, green, blue) = if (weather == Weather.VENUS) Triple(1f, 1f, 1f) else Triple(.8f, .4f, .6f)
        for (column in columns) {
            fun vertex(x: Double, y: Double, z: Double, u: Double, v: Double) {
                builder.addVertex(x.toFloat(), y.toFloat(), z.toFloat()).setUv(u.toFloat(), v.toFloat())
                    .setColor(red, green, blue, column.alpha).setLight(column.light)
            }
            vertex(column.x - column.dx, column.upper, column.z - column.dz, column.u, column.lowerV)
            vertex(column.x + column.dx, column.upper, column.z + column.dz, 1.0 + column.u, column.lowerV)
            vertex(column.x + column.dx, column.lower, column.z + column.dz, 1.0 + column.u, column.upperV)
            vertex(column.x - column.dx, column.lower, column.z - column.dz, column.u, column.upperV)
        }
        builder.build()?.use { mesh ->
            val data = mesh.vertexBuffer()
            val device = RenderSystem.getDevice()
            val target = buffer?.takeIf { it.size() >= data.remaining() } ?: device.createBuffer({ "Foundation weather" },
                GpuBuffer.USAGE_VERTEX or GpuBuffer.USAGE_COPY_DST, data.remaining().toLong()).also { buffer?.close(); buffer = it }
            device.createCommandEncoder().writeToBuffer(target.slice(), data)
            indexCount = mesh.drawState().indexCount()
            RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).requestIndexCount(indexCount)
        }
    }

    override fun renderSnowAndRain(levelRenderState: LevelRenderState, weatherRenderState: WeatherRenderState, camPos: Vec3,
        renderPass: RenderPass): Boolean {
        draw(renderPass, RenderPipelines.WEATHER)
        return true
    }

    override fun renderSnowAndRainOit(levelRenderState: LevelRenderState, weatherRenderState: WeatherRenderState, camPos: Vec3, stage: OitStage,
        renderPass: RenderPass): Boolean {
        draw(renderPass, RenderPipelines.OIT_WEATHER.getPipeline(stage))
        return true
    }

    private fun draw(pass: RenderPass, pipeline: RenderPipeline) {
        val vertices = buffer ?: return
        if (indexCount == 0) return
        val loaded = loadedTexture ?: return
        val indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS)
        RenderSystem.bindDefaultUniforms(pass)
        pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline))
        pass.setUniform("DynamicTransforms", RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy()))
        pass.setUniform("Sampler0", loaded.textureView, loaded.sampler)
        pass.setUniform("Sampler2", Minecraft.getInstance().gameRenderer.lightmap(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR))
        pass.setIndexBuffer(indices.getBuffer(indexCount), indices.type())
        pass.setVertexBuffer(0, vertices.slice())
        pass.drawIndexed(indexCount, 1, 0, 0, 0)
    }

    /** Rain in space falls on its own; vanilla's splashes and rain sounds would follow the biome instead. */
    override fun tickRain(level: ClientLevel, ticks: Long, camera: Camera) = true

    private companion object {
        val COLUMNS = ContextKey<List<Column>>(Foundation.id("space_weather"))
    }
}
