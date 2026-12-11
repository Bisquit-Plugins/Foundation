package host.bisquit.foundation.cutscene.client

import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.BufferBuilder
import com.mojang.blaze3d.vertex.ByteBufferBuilder
import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.renderpearl.api.buffers.GpuBuffer
import com.mojang.renderpearl.api.buffers.GpuBufferSlice
import com.mojang.renderpearl.api.pipeline.BlendFunction
import com.mojang.renderpearl.api.pipeline.ColorTargetState
import com.mojang.renderpearl.api.pipeline.CompareOp
import com.mojang.renderpearl.api.pipeline.DepthStencilState
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology
import com.mojang.blaze3d.pipeline.RenderPipeline
import com.mojang.renderpearl.api.textures.GpuTexture
import com.mojang.renderpearl.api.textures.GpuTextureView
import host.bisquit.foundation.Foundation
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.BindGroupLayouts
import net.minecraft.client.renderer.RenderPassLayouts
import net.minecraft.resources.Identifier
import org.joml.Matrix4f
import org.joml.Vector3f
import java.util.Optional
import java.util.OptionalDouble
import kotlin.math.atan
import kotlin.math.tan

/**
 * Geometry gathered on the CPU in the films' own space (blocks, z up, as the Blender scripts in tools/cinematics laid
 * them out) and uploaded once: quads, each corner with a position, a texture coordinate when [texture] is set, and
 * a color that already holds the block face shade.
 */
internal class MeshBuilder(val texture: Identifier? = null) {
    private var data = FloatArray(4096)
    private var size = 0
    val vertices get() = size / STRIDE

    fun vertex(x: Float, y: Float, z: Float, u: Float, v: Float, r: Float, g: Float, b: Float, a: Float = 1f) {
        if (size + STRIDE > data.size) data = data.copyOf(data.size * 2)
        data[size++] = x; data[size++] = y; data[size++] = z; data[size++] = u; data[size++] = v
        data[size++] = r; data[size++] = g; data[size++] = b; data[size++] = a
    }

    fun vertex(p: Vector3f, u: Float, v: Float, r: Float, g: Float, b: Float, a: Float = 1f) = vertex(p.x, p.y, p.z, u, v, r, g, b, a)

    fun clear() {
        size = 0
    }

    /** Every vertex as position, texture coordinate and the red channel, which holds the shade of gray vertices. */
    fun forEach(action: (x: Float, y: Float, z: Float, u: Float, v: Float, shade: Float) -> Unit) {
        for (i in 0 until size step STRIDE) action(data[i], data[i + 1], data[i + 2], data[i + 3], data[i + 4], data[i + 5])
    }

    /** Writes the quads into [mesh], growing its buffer when they no longer fit; leaves it empty when there are none. */
    fun upload(mesh: Mesh) {
        mesh.vertices = vertices
        if (size == 0) return
        val format = if (texture != null) DefaultVertexFormat.POSITION_TEX_COLOR else DefaultVertexFormat.POSITION_COLOR
        ByteBufferBuilder(vertices * format.vertexSize + 64).use { bytes ->
            val builder = BufferBuilder(bytes, PrimitiveTopology.QUADS, format)
            var i = 0
            while (i < size) {
                val vertex = builder.addVertex(data[i], data[i + 1], data[i + 2])
                if (texture != null) vertex.setUv(data[i + 3], data[i + 4])
                vertex.setColor(data[i + 5].coerceIn(0f, 1f), data[i + 6].coerceIn(0f, 1f), data[i + 7].coerceIn(0f, 1f), data[i + 8].coerceIn(0f, 1f))
                i += STRIDE
            }
            builder.buildOrThrow().use { built ->
                val bytes = built.vertexBuffer()
                val device = RenderSystem.getDevice()
                val buffer = mesh.buffer?.takeIf { it.size() >= bytes.remaining() }
                if (buffer != null) device.createCommandEncoder().writeToBuffer(buffer.slice(0, bytes.remaining().toLong()), bytes)
                else {
                    mesh.buffer?.close()
                    mesh.buffer = device.createBuffer({ "Cutscene mesh" }, GpuBuffer.USAGE_VERTEX or GpuBuffer.USAGE_COPY_DST, bytes)
                }
            }
        }
    }

    fun build() = Mesh(texture).also(::upload)

    private companion object {
        const val STRIDE = 9
    }
}

/** An uploaded [MeshBuilder]. */
internal class Mesh(val texture: Identifier?) : AutoCloseable {
    var buffer: GpuBuffer? = null
    var vertices = 0

    override fun close() {
        buffer?.close()
    }
}

/** Geometry rebuilt every frame, such as particles: fill [builder], then [Stage.draw] it. */
internal class Dynamic(texture: Identifier? = null) : AutoCloseable {
    val builder = MeshBuilder(texture)
    val mesh = Mesh(texture)

    override fun close() = mesh.close()
}

/** How a draw mixes with what is behind it. */
internal enum class Blend(val color: ColorTargetState, val writesDepth: Boolean) {
    OPAQUE(ColorTargetState.DEFAULT, true),
    ALPHA(ColorTargetState(BlendFunction.TRANSLUCENT), false),
    ADD(ColorTargetState(BlendFunction.LIGHTNING), false),
}

/** The pipelines a film draws with: colored or textured quads for each [Blend], and the sky behind everything. */
internal object StagePipelines {
    private fun pipeline(name: String, textured: Boolean, blend: Blend, depth: Boolean): RenderPipeline {
        val shader = if (textured) "core/position_tex_color" else "core/position_color"
        val builder = RenderPipeline.builder()
            .withLocation(Foundation.id("pipeline/cutscene_$name"))
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withVertexShader(shader)
            .withFragmentShader(shader)
            .withVertexBinding(0, if (textured) DefaultVertexFormat.POSITION_TEX_COLOR else DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withColorTargetState(blend.color)
            .withDepthStencilState(if (depth) Optional.of(DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, blend.writesDepth)) else Optional.empty())
            .withCull(false)
        if (textured) builder.withBindGroupLayout(BindGroupLayouts.SAMPLER0)
        return builder.build()
    }

    private val shaded = Blend.entries.associateWith { pipeline("color_${it.name.lowercase()}", false, it, true) }
    private val textured = Blend.entries.associateWith { pipeline("textured_${it.name.lowercase()}", true, it, true) }
    private val sky = pipeline("sky", false, Blend.OPAQUE, false)

    val all = shaded.values + textured.values + sky

    fun of(textured: Boolean, blend: Blend) = (if (textured) this.textured else shaded).getValue(blend)
    fun sky() = sky
}

/**
 * One frame of a film, drawn into [color] and [depth]: a camera ([view], with [eye] its position) and a lens, set per
 * pass with [lens]. A pass for far scenery and one for things close to the camera keep the depth buffer precise at
 * both scales. Depth is reversed, as everywhere in 26.3: near is 1, far is 0.
 */
internal class Stage(
    private val color: GpuTextureView,
    private val depth: GpuTexture,
    private val depthView: GpuTextureView,
    private val projectionBuffer: GpuBufferSlice,
    private val aspect: Float,
) {
    var view = Matrix4f()
        private set
    var eye = Vector3f()
        private set
    private var projection = Matrix4f()

    /** Places the camera at [position] looking at [target], z up, then turned [roll] radians around its view. */
    fun look(position: Vector3f, target: Vector3f, roll: Float = 0f) {
        eye = Vector3f(position)
        view = Matrix4f().rotationZ(-roll).mul(Matrix4f().setLookAt(position, target, Vector3f(0f, 0f, 1f)))
    }

    /** Places the camera at [position] turned by Blender XYZ Euler angles in radians (90° on x looks along +y). */
    fun turn(position: Vector3f, x: Float, y: Float, z: Float) {
        eye = Vector3f(position)
        view = Matrix4f().translation(position).rotateZ(z).rotateY(y).rotateX(x).invert()
    }

    /** Starts a pass: a lens of [fov] degrees across the screen, seeing from [near] to [far], with a clear depth buffer. */
    fun lens(fov: Float, near: Float, far: Float) {
        val vertical = 2 * atan(tan(Math.toRadians(fov / 2.0)) / aspect).toFloat()
        val zZeroToOne = RenderSystem.getDevice().deviceInfo.isZZeroToOne
        projection = Matrix4f().setPerspective(vertical, aspect, far, near, zZeroToOne)
        RenderSystem.getDevice().createCommandEncoder().clearDepthTexture(depth, 0.0)
    }

    fun draw(mesh: Mesh, model: Matrix4f = Matrix4f(), blend: Blend = Blend.OPAQUE) =
        draw(mesh, model, StagePipelines.of(mesh.texture != null, blend))

    fun draw(dynamic: Dynamic, model: Matrix4f = Matrix4f(), blend: Blend = Blend.OPAQUE) {
        dynamic.builder.upload(dynamic.mesh)
        draw(dynamic.mesh, model, blend)
        dynamic.builder.clear()
    }

    /** Draws [stars] behind everything else, centered on the camera. */
    fun sky(stars: Mesh) = draw(stars, Matrix4f().translation(eye), StagePipelines.sky())

    /** The camera's right and up directions, for quads that face it. */
    fun right() = Vector3f(view.m00(), view.m10(), view.m20())
    fun up() = Vector3f(view.m01(), view.m11(), view.m21())

    /** The projection is folded into the model view, so the films' passes can each have their own lens. */
    private fun draw(mesh: Mesh, model: Matrix4f, pipeline: RenderPipeline) {
        val buffer = mesh.buffer ?: return
        if (mesh.vertices == 0) return
        val transforms = RenderSystem.getDynamicUniforms().writeTransform(Matrix4f(projection).mul(view).mul(model))
        val indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS)
        val count = mesh.vertices / 4 * 6
        val indexBuffer = indices.getBuffer(count)
        val texture = mesh.texture?.let(Minecraft.getInstance().textureManager::getTexture)
        RenderSystem.getDevice().createCommandEncoder()
            .createRenderPass({ "Cutscene" }, RenderPassLayouts.COLOR_DEPTH, color, Optional.empty(), depthView, OptionalDouble.empty()).use { pass ->
                pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline, pass.activeSubpass()))
                pass.setUniform("Projection", projectionBuffer)
                pass.setUniform("DynamicTransforms", transforms)
                texture?.let { pass.setUniform("Sampler0", it.textureView(), it.sampler()) }
                pass.setVertexBuffer(0, buffer.slice())
                pass.setIndexBuffer(indexBuffer, indices.type())
                pass.drawIndexed(count, 1, 0, 0, 0)
            }
    }
}
