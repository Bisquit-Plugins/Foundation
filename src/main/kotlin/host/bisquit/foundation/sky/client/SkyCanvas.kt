package host.bisquit.foundation.sky.client

import com.mojang.blaze3d.pipeline.RenderPipeline
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.BufferBuilder
import com.mojang.blaze3d.vertex.ByteBufferBuilder
import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.blaze3d.vertex.VertexFormat
import com.mojang.renderpearl.api.buffers.GpuBuffer
import com.mojang.renderpearl.api.commands.RenderPass
import com.mojang.renderpearl.api.pipeline.BlendFactor
import com.mojang.renderpearl.api.pipeline.DepthStencilState
import com.mojang.renderpearl.api.pipeline.BlendFunction
import com.mojang.renderpearl.api.pipeline.ColorTargetState
import com.mojang.renderpearl.api.pipeline.PolygonMode
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.sky.SkyColor
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.BindGroupLayouts
import net.minecraft.client.renderer.RenderPassLayouts
import net.minecraft.client.renderer.pipeline.RenderPipelines
import net.minecraft.client.renderer.texture.TextureHandle
import net.minecraft.resources.Identifier
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent
import org.joml.Matrix4f
import org.joml.Matrix4fc
import org.joml.Vector4f
import java.util.Optional

/** How a sky shape mixes with what is behind it. */
enum class SkyBlend(val target: ColorTargetState) {
    OPAQUE(ColorTargetState.DEFAULT),
    NORMAL(ColorTargetState(BlendFunction.TRANSLUCENT)),

    /** The sun's blending: source times its alpha added to the sky. */
    ADDITIVE(ColorTargetState(BlendFunction.OVERLAY)),

    /** Replaces the sky with the source darkened by its alpha, as 1.12 drew the planet below. */
    DARKEN(ColorTargetState(BlendFunction(BlendFactor.SRC_ALPHA, BlendFactor.ZERO, BlendFactor.ONE, BlendFactor.ZERO))),
}

/** The sky's render pipelines: vanilla's sky shaders without culling or depth, in every blending the old skies used. */
internal object SkyPipelines {
    private val base = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
        .withBindGroupLayout(BindGroupLayouts.PROJECTION)
        .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
        .withCull(false)
        .buildSnippet()

    private fun pipeline(name: String, shader: String, format: VertexFormat, topology: PrimitiveTopology, target: ColorTargetState,
        configure: RenderPipeline.Builder.() -> Unit = {}) = RenderPipeline.builder(base)
        .withLocation(Foundation.id("pipeline/sky_$name"))
        .withVertexShader(shader)
        .withFragmentShader(shader)
        .withVertexBinding(0, format)
        .withPrimitiveTopology(topology)
        .withColorTargetState(target)
        .apply(configure)
        .build()

    val textured = SkyBlend.entries.associateWith { blend ->
        pipeline("textured_${blend.name.lowercase()}", "core/position_tex", DefaultVertexFormat.POSITION_TEX, PrimitiveTopology.QUADS, blend.target) {
            withBindGroupLayout(BindGroupLayouts.SAMPLER0)
        }
    }
    val colored = pipeline("colored", "core/position_color", DefaultVertexFormat.POSITION_COLOR, PrimitiveTopology.QUADS, SkyBlend.NORMAL.target)
    val fan = pipeline("fan", "core/position_color", DefaultVertexFormat.POSITION_COLOR, PrimitiveTopology.TRIANGLE_FAN, SkyBlend.NORMAL.target)
    val outline = pipeline("outline", "core/position_color", DefaultVertexFormat.POSITION_COLOR, PrimitiveTopology.TRIANGLE_FAN,
        SkyBlend.NORMAL.target) { withPolygonMode(PolygonMode.WIREFRAME) }
    val stars = pipeline("stars", "core/stars", DefaultVertexFormat.POSITION, PrimitiveTopology.QUADS, SkyBlend.NORMAL.target)

    /** The sky plane, fogged toward the horizon like vanilla's sky disc. */
    val plane: RenderPipeline = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
        .withLocation(Foundation.id("pipeline/sky_plane"))
        .withVertexShader("core/sky")
        .withFragmentShader("core/sky")
        .withVertexBinding(0, DefaultVertexFormat.POSITION)
        .withPrimitiveTopology(PrimitiveTopology.QUADS)
        .withColorTargetState(ColorTargetState.DEFAULT)
        .withCull(false)
        .build()

    /** Vanilla's particle shader with both samplers, which custom clouds and weather draw with. */
    private val particle = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
        .withVertexShader("core/particle")
        .withFragmentShader("core/particle")
        .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
        .withBindGroupLayout(BindGroupLayouts.SAMPLER2)
        .withVertexBinding(0, DefaultVertexFormat.PARTICLE)
        .withPrimitiveTopology(PrimitiveTopology.QUADS)
        .withDepthStencilState(DepthStencilState.DEFAULT)
        .withCull(false)
        .buildSnippet()

    /** Custom clouds: textured, tinted and sky-lit like particles, writing depth first so a layer covers itself once. */
    val cloudDepth: RenderPipeline = RenderPipeline.builder(particle)
        .withLocation(Foundation.id("pipeline/cloud_depth"))
        .withColorTargetState(ColorTargetState(Optional.empty<BlendFunction>(), ColorTargetState.WRITE_NONE))
        .build()
    val clouds: RenderPipeline = RenderPipeline.builder(particle)
        .withLocation(Foundation.id("pipeline/clouds"))
        .withColorTargetState(ColorTargetState(BlendFunction.TRANSLUCENT))
        .build()

    /**
     * Sky shapes draw in vanilla's sky pass, which has only a color target. The wireframe outline is left to compile
     * when first drawn, since not every device has wireframe.
     */
    fun register(event: RegisterRenderPipelinesEvent) {
        (textured.values + listOf(colored, fan, stars, plane)).forEach { event.registerStaticPipeline(it, RenderPassLayouts.COLOR_ONLY) }
        listOf(cloudDepth, clouds).forEach { event.registerStaticPipeline(it, RenderPassLayouts.COLOR_DEPTH) }
    }
}

/**
 * One frame of sky drawing. Sky code adds shapes back to front with their pose baked into the vertices, or draws a
 * fixed buffer under a pose; [prepare] uploads the frame's vertices and textures before any render pass is open, and
 * [draw] plays everything back in vanilla's sky pass.
 */
class SkyCanvas {
    private class Batch(private val format: VertexFormat, private val topology: PrimitiveTopology, private val label: String) {
        private val memory = ByteBufferBuilder(4096)
        private var gpu: GpuBuffer? = null
        var builder = BufferBuilder(memory, topology, format)
            private set
        var vertices = 0

        /** Uploads this frame's vertices and starts the next frame; null when there were none. */
        fun upload(): GpuBuffer? {
            val mesh = builder.build()
            builder = BufferBuilder(memory, topology, format)
            vertices = 0
            return mesh?.use {
                val data = it.vertexBuffer()
                val device = RenderSystem.getDevice()
                val buffer = gpu?.takeIf { current -> current.size() >= data.remaining() } ?: device.createBuffer({ label },
                    GpuBuffer.USAGE_VERTEX or GpuBuffer.USAGE_COPY_DST, data.remaining().toLong()).also { created -> gpu?.close(); gpu = created }
                device.createCommandEncoder().writeToBuffer(buffer.slice(), data)
                buffer
            }
        }
    }

    private class Draw(
        val pipeline: RenderPipeline, val batch: Batch?, val buffer: GpuBuffer?, val first: Int, val count: Int,
        val texture: Identifier? = null, val color: Vector4f = Vector4f(1f, 1f, 1f, 1f), val pose: Matrix4fc = Matrix4f(),
    ) {
        val quads = pipeline.primitiveTopology == PrimitiveTopology.QUADS
    }

    private val textured = Batch(DefaultVertexFormat.POSITION_TEX, PrimitiveTopology.QUADS, "Sky images")
    private val colored = Batch(DefaultVertexFormat.POSITION_COLOR, PrimitiveTopology.QUADS, "Sky shapes")
    private val fans = Batch(DefaultVertexFormat.POSITION_COLOR, PrimitiveTopology.TRIANGLE_FAN, "Sky auras")
    private val draws = mutableListOf<Draw>()

    private inline fun record(batch: Batch, pipeline: RenderPipeline, texture: Identifier? = null, color: Vector4f = Vector4f(1f, 1f, 1f, 1f),
        add: BufferBuilder.() -> Int) {
        val first = batch.vertices
        val count = batch.builder.add()
        batch.vertices += count
        draws += Draw(pipeline, batch, null, first, count, texture, color)
    }

    /** A square image of half-width [size] at [height], facing down the y axis, tinted and faded. */
    fun image(matrix: Matrix4fc, texture: Identifier, size: Float, alpha: Float = 1f, tint: Float = 1f, blend: SkyBlend = SkyBlend.NORMAL,
        height: Float = -100f, minX: Float = -size, maxX: Float = size, minU: Float = 0f, maxU: Float = 1f, minV: Float = 0f, maxV: Float = 1f) =
        record(textured, SkyPipelines.textured.getValue(blend), texture, Vector4f(tint, tint, tint, alpha.coerceIn(0f, 1f))) {
            addVertex(matrix, minX, height, size).setUv(minU, maxV)
            addVertex(matrix, maxX, height, size).setUv(maxU, maxV)
            addVertex(matrix, maxX, height, -size).setUv(maxU, minV)
            addVertex(matrix, minX, height, -size).setUv(minU, minV)
            4
        }

    /** A flat colored rectangle at [height]. */
    fun rectangle(matrix: Matrix4fc, x0: Float, z0: Float, x1: Float, z1: Float, height: Float, color: SkyColor, alpha: Float = 1f) =
        record(colored, SkyPipelines.colored) { quad(matrix, x0, z0, x1, z1, height, color, alpha.coerceIn(0f, 1f)); 4 }

    /** A colored vertical wall from ([x0], [z0]) to ([x1], [z1]) between [bottom] and [top]. */
    fun wall(matrix: Matrix4fc, x0: Float, z0: Float, x1: Float, z1: Float, bottom: Float, top: Float, color: SkyColor) =
        record(colored, SkyPipelines.colored) {
            addVertex(matrix, x0, bottom, z0).setColor(color.red, color.green, color.blue, 1f)
            addVertex(matrix, x1, bottom, z1).setColor(color.red, color.green, color.blue, 1f)
            addVertex(matrix, x1, top, z1).setColor(color.red, color.green, color.blue, 1f)
            addVertex(matrix, x0, top, z0).setColor(color.red, color.green, color.blue, 1f)
            4
        }

    private fun BufferBuilder.quad(matrix: Matrix4fc, x0: Float, z0: Float, x1: Float, z1: Float, height: Float, color: SkyColor, alpha: Float) {
        addVertex(matrix, x0, height, z1).setColor(color.red, color.green, color.blue, alpha)
        addVertex(matrix, x1, height, z1).setColor(color.red, color.green, color.blue, alpha)
        addVertex(matrix, x1, height, z0).setColor(color.red, color.green, color.blue, alpha)
        addVertex(matrix, x0, height, z0).setColor(color.red, color.green, color.blue, alpha)
    }

    /** A planet's atmosphere: eight faint layers stacked below the image at the pose. */
    fun atmosphere(matrix: Matrix4fc, size: Float, color: SkyColor) {
        if (!AdminConfig.enableRenderAtmosphere.get()) return
        record(colored, SkyPipelines.colored) {
            for (layer in 0..7) quad(matrix, -size, -size, size, size, -75f - layer * 3.5f, color, .09f)
            32
        }
    }

    /**
     * A glow around a sun at height 100: [color] at the centre fading to nothing at its rim. A [smooth] aura has a
     * rounder rim; [outline] draws only its edges, as 1.12's line-mode pass did, where the device can.
     */
    fun aura(matrix: Matrix4fc, size: Float, color: SkyColor, brightness: Float, alpha: Float, smooth: Boolean = false,
        blueEdgeDivisor: Float = 1f, outline: Boolean = false) {
        if (brightness <= 0f || outline && !RenderSystem.isWireframeAvailable()) return
        record(fans, if (outline) SkyPipelines.outline else SkyPipelines.fan) {
            addVertex(matrix, 0f, 100f, 0f).setColor(color.red * brightness, color.green * brightness, color.blue * brightness, alpha.coerceIn(0f, 1f))
            val inset = if (smooth) 8f else 0f
            val corners = listOf(
                -size - inset to -size - inset, 0f to (-size - inset) * 1.5f,
                size - inset to -size + inset, (size - inset) * 1.5f to 0f,
                size to size, 0f to size * 1.5f, -size + inset to size - inset,
                (-size + inset) * 1.5f to 0f, -size + inset to -size + inset,
            )
            for ((x, z) in corners) addVertex(matrix, x, 100f, z)
                .setColor(color.red * brightness, color.green * brightness, color.blue * brightness / blueEdgeDivisor, 0f)
            corners.size + 1
        }
    }

    /**
     * The sky plane at [height], fogged as 1.12 drew it so the sky fades into the fog at the horizon. Fog is worked out
     * per vertex, so the plane is 1.12's grid of 64-block squares: one large quad would take the fog of its far corners.
     */
    fun plane(matrix: Matrix4fc, height: Float, color: SkyColor) {
        val buffer = plane ?: buildPlane().also { plane = it }
        draws += Draw(SkyPipelines.plane, null, buffer, 0, PLANE_VERTICES, color = Vector4f(color.red, color.green, color.blue, 1f),
            pose = Matrix4f(matrix).translate(0f, height, 0f))
    }

    /** A fixed star field of [vertices] vertices drawn at the pose in [color]. */
    fun stars(matrix: Matrix4fc, buffer: GpuBuffer, vertices: Int, color: Vector4f) {
        draws += Draw(SkyPipelines.stars, null, buffer, 0, vertices, color = color, pose = Matrix4f(matrix))
    }

    private var uploaded = emptyMap<Batch, GpuBuffer?>()
    private var textures = emptyMap<Identifier, TextureHandle>()

    /**
     * Uploads the frame's vertices and loads its textures, since GPU writes are not allowed once the sky pass is open.
     * Shapes of an earlier frame whose sky was never drawn are dropped.
     */
    fun prepare(add: SkyCanvas.() -> Unit) {
        draws.clear()
        add()
        uploaded = listOf(textured, colored, fans).associateWith(Batch::upload)
        val textureManager = Minecraft.getInstance().textureManager
        textures = draws.mapNotNull { it.texture }.distinct().associateWith(textureManager::getTexture)
        RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).requestIndexCount((draws.filter { it.quads }.maxOfOrNull { it.count } ?: 0) / 4 * 6)
    }

    /** Draws the prepared frame into [pass] under [view], vanilla's camera rotation for the sky. */
    fun draw(pass: RenderPass, view: Matrix4fc) {
        if (draws.isEmpty()) return
        val quadIndices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS)
        val indexBuffer = quadIndices.getBuffer((draws.filter { it.quads }.maxOfOrNull { it.count } ?: 0) / 4 * 6)
        RenderSystem.bindDefaultUniforms(pass)
        for (draw in draws) {
            val vertices = draw.buffer ?: draw.batch?.let(uploaded::get) ?: continue
            pass.setPipeline(RenderSystem.getCompiledPipelineNullable(draw.pipeline, pass.activeSubpass()) ?: continue)
            pass.setUniform("DynamicTransforms", RenderSystem.getDynamicUniforms().writeTransform(Matrix4f(view).mul(draw.pose), draw.color))
            draw.texture?.let(textures::get)?.let { pass.setUniform("Sampler0", it.textureView(), it.sampler()) }
            pass.setVertexBuffer(0, vertices.slice())
            if (draw.quads) {
                pass.setIndexBuffer(indexBuffer, quadIndices.type())
                pass.drawIndexed(draw.count / 4 * 6, 1, 0, draw.first, 0)
            } else pass.draw(draw.count, 1, draw.first, 0)
        }
        draws.clear()
    }

    private companion object {
        const val PLANE_VERTICES = 13 * 13 * 4
        var plane: GpuBuffer? = null

        fun buildPlane(): GpuBuffer = ByteBufferBuilder.exactlySized(PLANE_VERTICES * DefaultVertexFormat.POSITION.vertexSize).use { memory ->
            val buffer = BufferBuilder(memory, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION)
            for (x in -384..384 step 64) for (z in -384..384 step 64) {
                buffer.addVertex(x.toFloat(), 0f, z.toFloat())
                buffer.addVertex(x + 64f, 0f, z.toFloat())
                buffer.addVertex(x + 64f, 0f, z + 64f)
                buffer.addVertex(x.toFloat(), 0f, z + 64f)
            }
            buffer.buildOrThrow().use { RenderSystem.getDevice().createBuffer({ "Sky plane" }, GpuBuffer.USAGE_VERTEX, it.vertexBuffer()) }
        }
    }
}
