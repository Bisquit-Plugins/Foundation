package host.bisquit.foundation.world.station.client

import com.mojang.blaze3d.pipeline.RenderPipeline
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.BufferBuilder
import com.mojang.blaze3d.vertex.ByteBufferBuilder
import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexFormat
import com.mojang.renderpearl.api.buffers.GpuBuffer
import com.mojang.renderpearl.api.commands.RenderPass
import com.mojang.renderpearl.api.pipeline.BlendFunction
import com.mojang.renderpearl.api.pipeline.ColorTargetState
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.sky.SkyColor
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.BindGroupLayouts
import net.minecraft.client.renderer.RenderPassLayouts
import net.minecraft.client.renderer.SkyRenderer
import net.minecraft.client.renderer.pipeline.RenderPipelines
import net.minecraft.client.renderer.texture.TextureHandle
import net.minecraft.resources.Identifier
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent
import org.joml.Matrix4f
import org.joml.Matrix4fc
import org.joml.Vector4f

/**
 * Draws a station sky into vanilla's sky pass from a handful of unit shapes placed by the pose: colored and textured
 * squares in the sky plane, additive textured squares for the sun and moon, and baked star fields. A frame is recorded
 * by [prepare] before any render pass opens, so its textures can load, and played back by [draw].
 */
internal class SkyPainter {
    private class Command(
        val pipeline: RenderPipeline,
        val buffer: GpuBuffer,
        val indexCount: Int,
        val baseVertex: Int,
        val matrix: Matrix4f,
        val color: Vector4f,
        val texture: Identifier? = null,
    )

    private val draws = mutableListOf<Command>()
    private var textures = emptyMap<Identifier, TextureHandle>()

    /** A [color] square over [x0]..[x1] by [z0]..[z1] at [height]. */
    fun rectangle(pose: PoseStack, x0: Float, z0: Float, x1: Float, z1: Float, height: Float, color: SkyColor, alpha: Float = 1f) =
        draw(COLOR, shapes.square, 0, place(pose, x0, z0, x1, z1, height), Vector4f(color.red, color.green, color.blue, alpha.coerceIn(0f, 1f)))

    /** [texture] stretched over a square of half-width [size] at [height], tinted gray by [tint]. */
    fun image(pose: PoseStack, texture: Identifier, size: Float, height: Float = -100f, tint: Float = 1f, alpha: Float = 1f) =
        draw(TEXTURE, shapes.texturedSquare, 0, place(pose, -size, -size, size, size, height), Vector4f(tint, tint, tint, alpha.coerceIn(0f, 1f)),
            texture)

    /** [texture], or the moon [phase] of a moon phase sheet, added to the sky over a square of half-width [size] at [height]. */
    fun glow(pose: PoseStack, texture: Identifier, size: Float, height: Float, phase: Int? = null) =
        draw(GLOW, shapes.glows, phase?.let { it % 8 + 1 } ?: 0, place(pose, -size, -size, size, size, height), Vector4f(1f, 1f, 1f, 1f), texture)

    fun stars(pose: PoseStack, field: StarField, brightness: Float) {
        draws += Command(
            STARS, field.buffer, field.indexCount, 0,
            Matrix4f(pose.last().pose()), Vector4f(brightness, brightness, brightness, brightness),
        )
    }

    private fun place(pose: PoseStack, x0: Float, z0: Float, x1: Float, z1: Float, height: Float): Matrix4f =
        Matrix4f(pose.last().pose()).translate(x0, height, z0).scale(x1 - x0, 1f, z1 - z0)

    private fun draw(pipeline: RenderPipeline, buffer: GpuBuffer, quad: Int, matrix: Matrix4f, color: Vector4f, texture: Identifier? = null) {
        draws += Command(pipeline, buffer, 6, quad * 4, matrix, color, texture)
    }

    /** Records this frame's sky with [paint], dropping an earlier frame that was never drawn, and loads its textures. */
    fun prepare(paint: SkyPainter.() -> Unit) {
        draws.clear()
        paint()
        val textureManager = Minecraft.getInstance().textureManager
        textures = draws.mapNotNull { it.texture }.distinct().associateWith(textureManager::getTexture)
        quadIndices.requestIndexCount(draws.maxOfOrNull { it.indexCount } ?: 0)
    }

    /** Plays the recorded frame back into [pass], with [view] the camera's rotation. */
    fun draw(pass: RenderPass, view: Matrix4fc) {
        if (draws.isEmpty()) return
        val indexBuffer = quadIndices.getBuffer(draws.maxOf { it.indexCount })
        RenderSystem.bindDefaultUniforms(pass)
        for (command in draws) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(command.pipeline, pass.activeSubpass()))
            pass.setUniform("DynamicTransforms", RenderSystem.getDynamicUniforms().writeTransform(Matrix4f(view).mul(command.matrix), command.color))
            command.texture?.let(textures::get)?.let { pass.setUniform("Sampler0", it.textureView(), it.sampler()) }
            pass.setVertexBuffer(0, command.buffer.slice())
            pass.setIndexBuffer(indexBuffer, quadIndices.type())
            pass.drawIndexed(command.indexCount, 1, 0, command.baseVertex, 0)
        }
        draws.clear()
    }

    /** Star quads baked once into a vertex buffer, as 1.12 compiled its star display lists. */
    class StarField(build: (BufferBuilder) -> Unit) {
        val buffer: GpuBuffer
        val indexCount: Int

        init {
            ByteBufferBuilder(DefaultVertexFormat.POSITION.vertexSize * 4 * 1024).use { bytes ->
                val builder = BufferBuilder(bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION)
                build(builder)
                builder.buildOrThrow().use { mesh ->
                    indexCount = mesh.drawState().indexCount()
                    buffer = RenderSystem.getDevice().createBuffer({ "Station stars" }, GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer())
                }
            }
        }
    }

    /** The unit squares every drawing is placed from: x and z from 0 to 1, texture u following x and v following z. */
    private class Shapes {
        val square = build(DefaultVertexFormat.POSITION_COLOR, 1) { builder, _ ->
            corners { x, z -> builder.addVertex(x, 0f, z).setColor(-1) }
        }
        val texturedSquare = build(DefaultVertexFormat.POSITION_TEX_COLOR, 1) { builder, _ ->
            corners { x, z -> builder.addVertex(x, 0f, z).setUv(x, z).setColor(-1) }
        }

        /** The whole texture, then the eight moon phases of a four by two sheet, mirrored left to right as 1.12 drew them. */
        val glows = build(DefaultVertexFormat.POSITION_TEX, 9) { builder, index ->
            if (index == 0) corners { x, z -> builder.addVertex(x, 0f, z).setUv(x, z) }
            else {
                val column = (index - 1) % 4
                val row = (index - 1) / 4
                corners { x, z -> builder.addVertex(x, 0f, z).setUv((column + 1 - x) / 4f, (row + z) / 2f) }
            }
        }

        private inline fun corners(vertex: (Float, Float) -> Unit) {
            vertex(0f, 1f)
            vertex(1f, 1f)
            vertex(1f, 0f)
            vertex(0f, 0f)
        }

        private fun build(format: VertexFormat, quads: Int, quad: (BufferBuilder, Int) -> Unit): GpuBuffer =
            ByteBufferBuilder.exactlySized(format.vertexSize * 4 * quads).use { bytes ->
                val builder = BufferBuilder(bytes, PrimitiveTopology.QUADS, format)
                repeat(quads) { quad(builder, it) }
                builder.buildOrThrow().use { mesh -> RenderSystem.getDevice().createBuffer({ "Station sky shapes" }, GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer()) }
            }
    }

    companion object {
        private val shapes by lazy(::Shapes)
        private val quadIndices by lazy { RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS) }

        private fun pipeline(name: String, format: VertexFormat, shader: String, blend: BlendFunction, textured: Boolean): RenderPipeline {
            val builder = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
                .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
                .withLocation(Foundation.id("pipeline/station_sky_$name"))
                .withVertexShader(shader)
                .withFragmentShader(shader)
                .withColorTargetState(ColorTargetState(blend))
                .withVertexBinding(0, format)
                .withPrimitiveTopology(PrimitiveTopology.QUADS)
                .withCull(false)
            if (textured) builder.withBindGroupLayout(BindGroupLayouts.SAMPLER0)
            return builder.build()
        }

        private val COLOR = pipeline("color", DefaultVertexFormat.POSITION_COLOR, "core/position_color", BlendFunction.TRANSLUCENT, false)
        private val TEXTURE = pipeline("texture", DefaultVertexFormat.POSITION_TEX_COLOR, "core/position_tex_color", BlendFunction.TRANSLUCENT, true)
        private val GLOW = pipeline("glow", DefaultVertexFormat.POSITION_TEX, "core/position_tex", BlendFunction.OVERLAY, true)
        private val STARS = RenderPipelines.sky(RenderPipelines.SkyParameters(SkyRenderer.SkyElement.STARS))

        fun registerPipelines(event: RegisterRenderPipelinesEvent) =
            listOf(COLOR, TEXTURE, GLOW).forEach { event.registerStaticPipeline(it, RenderPassLayouts.COLOR_ONLY) }
    }
}
