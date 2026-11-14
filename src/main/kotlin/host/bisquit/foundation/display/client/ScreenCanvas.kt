package host.bisquit.foundation.display.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import host.bisquit.foundation.Foundation
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.renderer.LightTexture
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Drawing in screen-local block units, clipped to the inside of the bezel. */
internal class ScreenCanvas(val pose: PoseStack, val buffers: MultiBufferSource, val width: Float, val height: Float) {
    fun image(texture: ResourceLocation, x: Float, y: Float, w: Float, h: Float, color: Int = -1,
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
        val buffer = buffers.getBuffer(if (texture == WHITE) WHITE_TYPE else RenderType.entityTranslucentEmissive(texture))
        val last = pose.last()
        vertex(buffer, last, left, top, depth, color, ul, vt)
        vertex(buffer, last, left, bottom, depth, color, ul, vb)
        vertex(buffer, last, right, bottom, depth, color, ur, vb)
        vertex(buffer, last, right, top, depth, color, ur, vt)
    }

    private fun vertex(buffer: VertexConsumer, last: PoseStack.Pose, x: Float, y: Float, z: Float, color: Int, u: Float, v: Float) {
        buffer.addVertex(last, x, y, z).setColor(color).setUv(u, v)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(last, 0f, 0f, 1f)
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
        val buffer = buffers.getBuffer(WHITE_TYPE)
        val last = pose.last()
        corner(buffer, last, ax + nx, ay + ny, color)
        corner(buffer, last, ax - nx, ay - ny, color)
        corner(buffer, last, bx - nx, by - ny, color)
        corner(buffer, last, bx + nx, by + ny, color)
    }

    private fun corner(buffer: VertexConsumer, last: PoseStack.Pose, x: Float, y: Float, color: Int) =
        vertex(buffer, last, x.coerceIn(BORDER, width - BORDER), y.coerceIn(BORDER, height - BORDER), 0f, color, 0.5f, 0.5f)

    /** Draws rows top to bottom, centered and scaled to fit; [widest] is the font width of the widest row. */
    fun text(rows: List<Component>, widest: Int, color: Int, reserveEntity: Boolean = false) {
        val font = Minecraft.getInstance().font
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
            font.drawInBatch(text, 0f, row * 10f, color, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT)
        }
        pose.popPose()
    }

    companion object {
        const val BORDER = 0.098f
        private val WHITE = Foundation.id("textures/misc/light.png")
        private val WHITE_TYPE = RenderType.entityTranslucentEmissive(WHITE)
    }
}
