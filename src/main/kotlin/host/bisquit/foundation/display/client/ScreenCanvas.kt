package host.bisquit.foundation.display.client

import com.mojang.blaze3d.vertex.PoseStack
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
        val buffer = buffers.getBuffer(RenderType.entityTranslucentEmissive(texture))
        for ((px, py, u, v) in listOf(floatArrayOf(left, top, ul, vt), floatArrayOf(left, bottom, ul, vb),
            floatArrayOf(right, bottom, ur, vb), floatArrayOf(right, top, ur, vt))) {
            buffer.addVertex(pose.last(), px, py, depth).setColor(color).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose.last(), 0f, 0f, 1f)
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
        for ((p, q) in listOf(-dx to (x0 - BORDER), dx to (width - BORDER - x0), -dy to (y0 - BORDER), dy to (height - BORDER - y0))) {
            if (p == 0f) { if (q < 0) return }
            else if (p < 0) from = max(from, q / p) else to = min(to, q / p)
        }
        if (from > to) return
        ax += dx * from; ay += dy * from
        val bx = x0 + dx * to
        val by = y0 + dy * to
        val length = sqrt(dx * dx + dy * dy)
        if (length == 0f) return
        val nx = -dy / length * thickness / 2
        val ny = dx / length * thickness / 2
        val buffer = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE))
        for ((x, y) in listOf(ax + nx to ay + ny, ax - nx to ay - ny, bx - nx to by - ny, bx + nx to by + ny)) {
            buffer.addVertex(pose.last(), x.coerceIn(BORDER, width - BORDER), y.coerceIn(BORDER, height - BORDER), 0f)
                .setColor(color).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose.last(), 0f, 0f, 1f)
        }
    }

    fun text(lines: List<Component>, color: Int, reserveEntity: Boolean = false) {
        val font = Minecraft.getInstance().font
        val pixelsHigh = 60 - (if (lines[4].string.isEmpty()) 10 else 0) - (if (lines[5].string.isEmpty()) 10 else 0)
        val pixelsWide = max(155, lines.maxOf(font::width) * if (reserveEntity) 2 else 1)
        val availableWidth = width - BORDER * 2
        val availableHeight = height - BORDER * 2
        val scale = min((availableWidth - 0.05f * min(width, height)) / pixelsWide,
            (availableHeight - 0.05f * min(width, height)) / pixelsHigh)
        pose.pushPose()
        pose.translate(BORDER + (if (reserveEntity) availableWidth / 2 else 0f) + (availableWidth - pixelsWide * scale) / 2,
            BORDER + (availableHeight - pixelsHigh * scale) / 2 + scale, 0.0005f)
        pose.scale(scale, scale, 1f)
        var row = 0
        lines.forEachIndexed { index, text ->
            if (index < 4 || text.string.isNotEmpty()) {
                font.drawInBatch(text, 0f, row * 10f, color, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT)
                row++
            }
        }
        pose.popPose()
    }

    companion object {
        const val BORDER = 0.098f
        private val WHITE = Foundation.id("textures/misc/light.png")
    }
}
