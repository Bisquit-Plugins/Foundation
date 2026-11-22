package host.bisquit.foundation.cutscene.client

import com.mojang.blaze3d.platform.GlStateManager
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.BufferBuilder
import com.mojang.blaze3d.vertex.ByteBufferBuilder
import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.blaze3d.vertex.VertexBuffer
import com.mojang.blaze3d.vertex.VertexFormat
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.GameRenderer
import net.minecraft.resources.ResourceLocation
import org.joml.Matrix4f
import org.joml.Vector3f
import org.lwjgl.opengl.GL11
import kotlin.math.atan
import kotlin.math.tan

/**
 * Geometry gathered on the CPU in the films' own space (blocks, z up, as the Blender scripts in tools/cinematics laid
 * them out) and uploaded once: quads, each corner with a position, a texture coordinate when [texture] is set, and
 * a color that already holds the block face shade.
 */
internal class MeshBuilder(val texture: ResourceLocation? = null) {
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

    /** Writes the quads into [buffer], or leaves it untouched when there are none. */
    fun upload(buffer: VertexBuffer): Boolean {
        if (size == 0) return false
        val format = if (texture != null) DefaultVertexFormat.POSITION_TEX_COLOR else DefaultVertexFormat.POSITION_COLOR
        ByteBufferBuilder(vertices * format.vertexSize + 64).use { bytes ->
            val builder = BufferBuilder(bytes, VertexFormat.Mode.QUADS, format)
            var i = 0
            while (i < size) {
                val vertex = builder.addVertex(data[i], data[i + 1], data[i + 2])
                if (texture != null) vertex.setUv(data[i + 3], data[i + 4])
                vertex.setColor(data[i + 5].coerceIn(0f, 1f), data[i + 6].coerceIn(0f, 1f), data[i + 7].coerceIn(0f, 1f), data[i + 8].coerceIn(0f, 1f))
                i += STRIDE
            }
            buffer.bind()
            buffer.upload(builder.buildOrThrow())
            VertexBuffer.unbind()
        }
        return true
    }

    fun build() = Mesh(this, VertexBuffer.Usage.STATIC).also { upload(it.buffer) }

    private companion object {
        const val STRIDE = 9
    }
}

/** An uploaded [MeshBuilder]. */
internal class Mesh(val source: MeshBuilder, usage: VertexBuffer.Usage) : AutoCloseable {
    val buffer = VertexBuffer(usage)
    val texture = source.texture
    var empty = false

    override fun close() = buffer.close()
}

/** Geometry rebuilt every frame, such as particles: fill [builder], then [Stage.draw] it. */
internal class Dynamic(texture: ResourceLocation? = null) : AutoCloseable {
    val builder = MeshBuilder(texture)
    val mesh = Mesh(builder, VertexBuffer.Usage.DYNAMIC)

    override fun close() = mesh.close()
}

/** How a draw mixes with what is behind it. */
internal enum class Blend { OPAQUE, ALPHA, ADD }

/**
 * One frame of a film: a camera ([view], with [eye] its position) and a lens, set per pass with [lens]. A pass for
 * far scenery and one for things close to the camera keep the depth buffer precise at both scales.
 */
internal class Stage(private val aspect: Float) {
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
        projection = Matrix4f().setPerspective(vertical, aspect, near, far)
        RenderSystem.depthMask(true)
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX)
    }

    fun draw(mesh: Mesh, model: Matrix4f = Matrix4f(), blend: Blend = Blend.OPAQUE) {
        if (mesh.empty) return
        val shader = (if (mesh.texture != null) GameRenderer.getPositionTexColorShader() else GameRenderer.getPositionColorShader()) ?: return
        mesh.texture?.let { RenderSystem.setShaderTexture(0, it) }
        when (blend) {
            Blend.OPAQUE -> {
                RenderSystem.disableBlend()
                RenderSystem.depthMask(true)
            }
            Blend.ALPHA -> {
                RenderSystem.enableBlend()
                RenderSystem.defaultBlendFunc()
                RenderSystem.depthMask(false)
            }
            Blend.ADD -> {
                RenderSystem.enableBlend()
                RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE)
                RenderSystem.depthMask(false)
            }
        }
        mesh.buffer.bind()
        mesh.buffer.drawWithShader(Matrix4f(view).mul(model), projection, shader)
        VertexBuffer.unbind()
    }

    fun draw(dynamic: Dynamic, model: Matrix4f = Matrix4f(), blend: Blend = Blend.OPAQUE) {
        dynamic.mesh.empty = !dynamic.builder.upload(dynamic.mesh.buffer)
        draw(dynamic.mesh, model, blend)
        dynamic.builder.clear()
    }

    /** Draws [stars] behind everything else, centered on the camera. */
    fun sky(stars: Mesh) {
        RenderSystem.disableDepthTest()
        draw(stars, Matrix4f().translation(eye))
        RenderSystem.enableDepthTest()
    }

    /** The camera's right and up directions, for quads that face it. */
    fun right() = Vector3f(view.m00(), view.m10(), view.m20())
    fun up() = Vector3f(view.m01(), view.m11(), view.m21())

    companion object {
        fun begin() {
            RenderSystem.enableDepthTest()
            RenderSystem.depthFunc(GL11.GL_LEQUAL)
            RenderSystem.disableCull()
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f)
        }

        fun end() {
            RenderSystem.depthMask(true)
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX)
            RenderSystem.defaultBlendFunc()
            RenderSystem.disableBlend()
            RenderSystem.enableCull()
        }
    }
}
