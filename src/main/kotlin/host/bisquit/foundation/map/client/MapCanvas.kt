package host.bisquit.foundation.map.client

import com.mojang.blaze3d.vertex.VertexConsumer
import com.mojang.renderpearl.api.pipeline.RenderPipeline
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.navigation.ScreenRectangle
import net.minecraft.client.gui.render.TextureSetup
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.renderer.state.gui.GuiElementRenderState
import net.minecraft.resources.Identifier
import net.minecraft.util.ARGB
import org.joml.Vector2f
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sqrt

/** ARGB from float channels, the way the original tinted its textures with `glColor4f`. */
internal fun rgba(r: Float, g: Float, b: Float, a: Float = 1f) =
    ARGB.colorFromFloat(a.coerceIn(0f, 1f), r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f))

/** Drawing in the current pose of [graphics]: tinted texture regions, thick lines, fans and bands, all as GUI quads. */
internal class MapCanvas(val graphics: GuiGraphicsExtractor) {
    /** Draws the texture region at ([u], [v]) sized [uw] x [vh] texels into the rectangle, optionally mirrored. */
    fun sprite(
        texture: Identifier, x: Float, y: Float, w: Float, h: Float, u: Float, v: Float, uw: Float, vh: Float,
        color: Int = WHITE, flipX: Boolean = false, flipY: Boolean = false, texW: Float = 512f, texH: Float = 512f,
    ) {
        val u0 = (u + if (flipX) uw else 0f) / texW
        val u1 = (u + if (flipX) 0f else uw) / texW
        val vTop = (v + if (flipY) vh else 0f) / texH
        val vBottom = (v + if (flipY) 0f else vh) / texH
        val gpuTexture = Minecraft.getInstance().textureManager.getTexture(texture)
        val quads = Quads(RenderPipelines.GUI_TEXTURED, TextureSetup.singleTexture(gpuTexture.textureView, gpuTexture.sampler))
        quads.add(x, y + h, u0, vBottom, color)
        quads.add(x + w, y + h, u1, vBottom, color)
        quads.add(x + w, y, u1, vTop, color)
        quads.add(x, y, u0, vTop, color)
        quads.submit()
    }

    fun sprite(texture: Identifier, x: Int, y: Int, w: Int, h: Int, u: Int, v: Int, uw: Int, vh: Int, color: Int = WHITE,
        flipX: Boolean = false, flipY: Boolean = false) =
        sprite(texture, x.toFloat(), y.toFloat(), w.toFloat(), h.toFloat(), u.toFloat(), v.toFloat(), uw.toFloat(), vh.toFloat(), color, flipX, flipY)

    /** The whole of [texture] stretched over the rectangle. */
    fun image(texture: Identifier, x: Float, y: Float, w: Float, h: Float, color: Int = WHITE) =
        sprite(texture, x, y, w, h, 0f, 0f, 1f, 1f, color, texW = 1f, texH = 1f)

    /** A closed loop through [points], [width] units wide. */
    fun loop(points: List<Vector2f>, color: Int, width: Float) {
        if (points.size < 2) return
        colored { quads ->
            points.forEachIndexed { i, a ->
                val b = points[(i + 1) % points.size]
                val dx = b.x - a.x
                val dy = b.y - a.y
                val length = sqrt(dx * dx + dy * dy).takeIf { it > 0f } ?: return@forEachIndexed
                val nx = -dy / length * width / 2
                val ny = dx / length * width / 2
                quads.add(a.x + nx, a.y + ny, color = color)
                quads.add(a.x - nx, a.y - ny, color = color)
                quads.add(b.x - nx, b.y - ny, color = color)
                quads.add(b.x + nx, b.y + ny, color = color)
            }
        }
    }

    /** The closed area between two loops of matching points. */
    fun band(inner: List<Vector2f>, outer: List<Vector2f>, color: Int) = colored { quads ->
        inner.indices.forEach { i ->
            val next = (i + 1) % inner.size
            quads.add(outer[i].x, outer[i].y, color = color)
            quads.add(inner[i].x, inner[i].y, color = color)
            quads.add(inner[next].x, inner[next].y, color = color)
            quads.add(outer[next].x, outer[next].y, color = color)
        }
    }

    /** A filled fan from [center] to [rim], with colors blended between them. */
    fun fan(center: Vector2f, centerColor: Int, rim: List<Vector2f>, rimColor: Int) = colored { quads ->
        rim.zipWithNext { a, b ->
            quads.add(center.x, center.y, color = centerColor)
            quads.add(a.x, a.y, color = rimColor)
            quads.add(b.x, b.y, color = rimColor)
            quads.add(b.x, b.y, color = rimColor)
        }
    }

    private inline fun colored(vertices: (Quads) -> Unit) {
        val quads = Quads(RenderPipelines.GUI, TextureSetup.noTexture())
        vertices(quads)
        quads.submit()
    }

    private class Vertex(val x: Float, val y: Float, val u: Float, val v: Float, val color: Int)

    /** Vertices in screen space, four per quad; each quad is wound to face the screen, as the original drew without culling. */
    private inner class Quads(private val pipeline: RenderPipeline, private val textureSetup: TextureSetup) {
        private val pose = graphics.pose()
        private val vertices = ArrayList<Vertex>()

        fun add(x: Float, y: Float, u: Float = 0f, v: Float = 0f, color: Int) {
            val position = pose.transformPosition(x, y, Vector2f())
            vertices += Vertex(position.x, position.y, u, v, color)
        }

        fun submit() {
            if (vertices.isEmpty()) return
            val faced = vertices.chunked(4).flatMap { quad ->
                val area = quad.indices.sumOf { i ->
                    val a = quad[i]
                    val b = quad[(i + 1) % quad.size]
                    (a.x * b.y - b.x * a.y).toDouble()
                }
                if (area > 0) quad.reversed() else quad
            }
            val left = floor(faced.minOf { it.x }).toInt()
            val top = floor(faced.minOf { it.y }).toInt()
            val extent = ScreenRectangle(left, top, ceil(faced.maxOf { it.x }).toInt() - left, ceil(faced.maxOf { it.y }).toInt() - top)
            val scissor = graphics.peekScissorStack()
            val bounds = (if (scissor != null) scissor.intersection(extent) else extent) ?: return
            graphics.submitGuiElementRenderState(Shape(pipeline, textureSetup, faced, scissor, bounds))
        }
    }

    private class Shape(
        private val pipeline: RenderPipeline,
        private val textureSetup: TextureSetup,
        private val vertices: List<Vertex>,
        private val scissor: ScreenRectangle?,
        private val bounds: ScreenRectangle,
    ) : GuiElementRenderState {
        override fun buildVertices(vertexConsumer: VertexConsumer) {
            val textured = pipeline != RenderPipelines.GUI
            for (vertex in vertices) {
                val consumer = vertexConsumer.addVertex(vertex.x, vertex.y, 0f)
                if (textured) consumer.setUv(vertex.u, vertex.v)
                consumer.setColor(vertex.color)
            }
        }

        override fun pipeline() = pipeline
        override fun textureSetup() = textureSetup
        override fun scissorArea() = scissor
        override fun bounds() = bounds
    }

    companion object {
        const val WHITE = -1
    }
}
