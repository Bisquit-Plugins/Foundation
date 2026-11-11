package host.bisquit.space.map.client

import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.BufferUploader
import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.blaze3d.vertex.Tesselator
import com.mojang.blaze3d.vertex.VertexFormat
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.renderer.GameRenderer
import net.minecraft.resources.ResourceLocation
import net.minecraft.util.FastColor
import org.joml.Vector2f

/** ARGB from float channels, the way the original tinted its textures with `glColor4f`. */
internal fun rgba(r: Float, g: Float, b: Float, a: Float = 1f) =
    FastColor.ARGB32.colorFromFloat(a.coerceIn(0f, 1f), r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f))

/** Immediate drawing in the current pose of [graphics]: tinted texture regions, thick lines, fans and bands. */
internal class MapCanvas(val graphics: GuiGraphics) {
    /** Draws the texture region at ([u], [v]) sized [uw] x [vh] texels into the rectangle, optionally mirrored. */
    fun sprite(
        texture: ResourceLocation, x: Float, y: Float, w: Float, h: Float, u: Float, v: Float, uw: Float, vh: Float,
        color: Int = WHITE, flipX: Boolean = false, flipY: Boolean = false, texW: Float = 512f, texH: Float = 512f,
    ) {
        val u0 = (u + if (flipX) uw else 0f) / texW
        val u1 = (u + if (flipX) 0f else uw) / texW
        val vTop = (v + if (flipY) vh else 0f) / texH
        val vBottom = (v + if (flipY) 0f else vh) / texH
        RenderSystem.setShaderTexture(0, texture)
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader)
        RenderSystem.enableBlend()
        RenderSystem.defaultBlendFunc()
        val matrix = graphics.pose().last().pose()
        val buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR)
        buffer.addVertex(matrix, x, y + h, 0f).setUv(u0, vBottom).setColor(color)
        buffer.addVertex(matrix, x + w, y + h, 0f).setUv(u1, vBottom).setColor(color)
        buffer.addVertex(matrix, x + w, y, 0f).setUv(u1, vTop).setColor(color)
        buffer.addVertex(matrix, x, y, 0f).setUv(u0, vTop).setColor(color)
        BufferUploader.drawWithShader(buffer.buildOrThrow())
    }

    fun sprite(texture: ResourceLocation, x: Int, y: Int, w: Int, h: Int, u: Int, v: Int, uw: Int, vh: Int, color: Int = WHITE, flipX: Boolean = false, flipY: Boolean = false) =
        sprite(texture, x.toFloat(), y.toFloat(), w.toFloat(), h.toFloat(), u.toFloat(), v.toFloat(), uw.toFloat(), vh.toFloat(), color, flipX, flipY)

    /** The whole of [texture] stretched over the rectangle. */
    fun image(texture: ResourceLocation, x: Float, y: Float, w: Float, h: Float, color: Int = WHITE) =
        sprite(texture, x, y, w, h, 0f, 0f, 1f, 1f, color, texW = 1f, texH = 1f)

    /** A closed loop through [points], [width] units wide. */
    fun loop(points: List<Vector2f>, color: Int, width: Float) {
        if (points.size < 2) return
        colored(VertexFormat.Mode.QUADS) { add ->
            points.forEachIndexed { i, a ->
                val b = points[(i + 1) % points.size]
                val dx = b.x - a.x
                val dy = b.y - a.y
                val length = kotlin.math.sqrt(dx * dx + dy * dy).takeIf { it > 0f } ?: return@forEachIndexed
                val nx = -dy / length * width / 2
                val ny = dx / length * width / 2
                add(a.x + nx, a.y + ny, color)
                add(a.x - nx, a.y - ny, color)
                add(b.x - nx, b.y - ny, color)
                add(b.x + nx, b.y + ny, color)
            }
        }
    }

    /** The closed area between two loops of matching points. */
    fun band(inner: List<Vector2f>, outer: List<Vector2f>, color: Int) = colored(VertexFormat.Mode.TRIANGLE_STRIP) { add ->
        (inner.indices + 0).forEach { i ->
            add(outer[i].x, outer[i].y, color)
            add(inner[i].x, inner[i].y, color)
        }
    }

    /** A filled fan from [center] to [rim], with colors blended between them. */
    fun fan(center: Vector2f, centerColor: Int, rim: List<Vector2f>, rimColor: Int) = colored(VertexFormat.Mode.TRIANGLE_FAN) { add ->
        add(center.x, center.y, centerColor)
        rim.forEach { add(it.x, it.y, rimColor) }
    }

    private inline fun colored(mode: VertexFormat.Mode, vertices: (add: (Float, Float, Int) -> Unit) -> Unit) {
        RenderSystem.setShader(GameRenderer::getPositionColorShader)
        RenderSystem.enableBlend()
        RenderSystem.defaultBlendFunc()
        RenderSystem.disableCull()
        val matrix = graphics.pose().last().pose()
        val buffer = Tesselator.getInstance().begin(mode, DefaultVertexFormat.POSITION_COLOR)
        var count = 0
        vertices { x, y, color ->
            buffer.addVertex(matrix, x, y, 0f).setColor(color)
            count++
        }
        buffer.build()?.let(BufferUploader::drawWithShader)
        RenderSystem.enableCull()
    }

    companion object {
        const val WHITE = -1
    }
}
