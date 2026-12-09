package host.bisquit.foundation.display.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import host.bisquit.foundation.Foundation
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.entity.state.EntityRenderState
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.util.LightCoordsUtil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Drawing in screen-local block units, clipped to the inside of the bezel. Untextured quads are collected and submitted
 * together by [finish].
 */
internal class ScreenCanvas(
    val pose: PoseStack, private val collector: SubmitNodeCollector, private val camera: CameraRenderState,
    val width: Float, val height: Float,
) {
    private val white = mutableListOf<Quad>()

    private class Quad(val x: FloatArray, val y: FloatArray, val depth: Float, val color: Int, val u: FloatArray, val v: FloatArray)

    fun image(texture: Identifier, x: Float, y: Float, w: Float, h: Float, color: Int = -1,
              u0: Float = 0f, v0: Float = 0f, u1: Float = 1f, v1: Float = 1f, depth: Float = 0f) {
        if (w <= 0 || h <= 0) return
        val left = max(x, BORDER)
        val top = max(y, BORDER)
        val right = min(x + w, width - BORDER)
        val bottom = min(y + h, height - BORDER)
        if (left >= right || top >= bottom) return
        val ul = u0 + (u1 - u0) * (left - x) / w
        val ur = u0 + (u1 - u0) * (right - x) / w
        val vt = v0 + (v1 - v0) * (top - y) / h
        val vb = v0 + (v1 - v0) * (bottom - y) / h
        val quad = Quad(floatArrayOf(left, left, right, right), floatArrayOf(top, bottom, bottom, top), depth, color,
            floatArrayOf(ul, ul, ur, ur), floatArrayOf(vt, vb, vb, vt))
        if (texture == WHITE) white += quad
        else collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(texture)) { last, buffer -> quad.emit(buffer, last) }
    }

    private fun Quad.emit(buffer: VertexConsumer, last: PoseStack.Pose) {
        for (i in 0 until 4) {
            buffer.addVertex(last, x[i], y[i], depth).setColor(color).setUv(u[i], v[i])
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(last, 0f, 0f, 1f)
        }
    }

    fun fill(color: Int) = image(WHITE, 0f, 0f, width, height, color, depth = -0.005f)

    fun line(x0: Float, y0: Float, x1: Float, y1: Float, thickness: Float, color: Int) {
        var ax = x0
        var ay = y0
        val dx = x1 - x0
        val dy = y1 - y0
        var from = 0f
        var to = 1f
        fun clip(p: Float, q: Float): Boolean {
            if (p == 0f) return q >= 0
            if (p < 0) from = max(from, q / p) else to = min(to, q / p)
            return true
        }
        if (!clip(-dx, x0 - BORDER) || !clip(dx, width - BORDER - x0) || !clip(-dy, y0 - BORDER) || !clip(dy, height - BORDER - y0)) return
        if (from > to) return
        ax += dx * from; ay += dy * from
        val bx = x0 + dx * to
        val by = y0 + dy * to
        val length = sqrt(dx * dx + dy * dy)
        if (length == 0f) return
        val nx = -dy / length * thickness / 2
        val ny = dx / length * thickness / 2
        fun clampX(value: Float) = value.coerceIn(BORDER, width - BORDER)
        fun clampY(value: Float) = value.coerceIn(BORDER, height - BORDER)
        white += Quad(floatArrayOf(clampX(ax + nx), clampX(ax - nx), clampX(bx - nx), clampX(bx + nx)),
            floatArrayOf(clampY(ay + ny), clampY(ay - ny), clampY(by - ny), clampY(by + ny)), 0f, color, CENTER, CENTER)
    }

    /** Draws rows top to bottom, centered and scaled to fit; [widest] is the font width of the widest row. */
    fun text(rows: List<Component>, widest: Int, color: Int, reserveEntity: Boolean = false) {
        val pixelsHigh = rows.size * 10
        val pixelsWide = max(155, widest * if (reserveEntity) 2 else 1)
        val availableWidth = width - BORDER * 2
        val availableHeight = height - BORDER * 2
        val scale = min((availableWidth - 0.05f * min(width, height)) / pixelsWide,
            (availableHeight - 0.05f * min(width, height)) / pixelsHigh)
        pose.pushPose()
        pose.translate(BORDER + (if (reserveEntity) availableWidth / 2 else 0f) + (availableWidth - pixelsWide * scale) / 2,
            BORDER + (availableHeight - pixelsHigh * scale) / 2 + scale, 0.0005f)
        pose.scale(scale, scale, 1f)
        rows.forEachIndexed { row, text ->
            collector.submitText(pose, 0f, row * 10f, text.visualOrderText, false, Font.DisplayMode.NORMAL, LightCoordsUtil.FULL_BRIGHT,
                color, 0, 0)
        }
        pose.popPose()
    }

    fun entity(state: EntityRenderState) =
        Minecraft.getInstance().entityRenderDispatcher.submit(state, camera, 0.0, 0.0, 0.0, pose, collector)

    /** Submits the untextured quads gathered so far. */
    fun finish() {
        if (white.isEmpty()) return
        val quads = white.toList()
        white.clear()
        collector.submitCustomGeometry(pose, WHITE_TYPE) { last, buffer -> quads.forEach { it.emit(buffer, last) } }
    }

    companion object {
        const val BORDER = 0.098f
        private val WHITE = Foundation.id("textures/misc/light.png")
        private val WHITE_TYPE = RenderTypes.entityTranslucentEmissive(WHITE)
        private val CENTER = floatArrayOf(0.5f, 0.5f, 0.5f, 0.5f)
    }
}
