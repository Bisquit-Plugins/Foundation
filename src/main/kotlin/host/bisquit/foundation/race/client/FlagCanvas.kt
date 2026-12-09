package host.bisquit.foundation.race.client

import host.bisquit.foundation.gadget.FlagDesign
import host.bisquit.foundation.race.RaceColor
import host.bisquit.foundation.race.RaceTeam
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.narration.NarrationElementOutput
import net.minecraft.network.chat.Component
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

internal enum class FlagTool(val iconY: Int, val key: String) {
    BRUSH(0, "brush"), ERASER(52, "eraser"), SELECT(78, "select"), EYEDROPPER(104, "eyedropper"),
}

/** Pixel operations are independent of screen scale; selections clip the circular brush and eraser. */
internal class FlagEditor(initial: FlagDesign) {
    private val pixels = initial.colors.toMutableList()
    var tool = FlagTool.BRUSH
    var color = RaceColor(0.0, 0.0, 0.0)
    var brush = 0.0
    var eraser = 0.0
    var grid = false
    var selection: Pair<IntRange, IntRange>? = null
    private var snapshot: FlagDesign? = initial
    val design get() = snapshot ?: FlagDesign(RaceTeam.FLAG_WIDTH, RaceTeam.FLAG_HEIGHT, pixels.toList()).also { snapshot = it }

    fun pixel(x: Int, y: Int) = pixels[y * RaceTeam.FLAG_WIDTH + x]

    fun paint(x: Int, y: Int): Boolean {
        if (tool != FlagTool.BRUSH && tool != FlagTool.ERASER) return false
        val radius = 1 + ((if (tool == FlagTool.ERASER) eraser else brush) * 10).toInt()
        val rgb = if (tool == FlagTool.ERASER) 0xffffff else color.rgb
        var changed = false
        for (px in x - radius + 1 until x + radius) for (py in y - radius + 1 until y + radius) {
            if (px !in 0 until RaceTeam.FLAG_WIDTH || py !in 0 until RaceTeam.FLAG_HEIGHT) continue
            if ((px - x) * (px - x) + (py - y) * (py - y) > radius * radius) continue
            if (selection?.let { px !in it.first || py !in it.second } == true) continue
            val index = py * RaceTeam.FLAG_WIDTH + px
            if (pixels[index] != rgb) { pixels[index] = rgb; changed = true }
        }
        if (changed) snapshot = null
        return changed
    }
}

internal class FlagCanvas(
    x: Int, y: Int, width: Int, height: Int, private val editor: FlagEditor,
    private val changed: () -> Unit, private val picked: (RaceColor) -> Unit,
) : AbstractWidget(x, y, width, height, Component.translatable("gui.space_race.create.customize.name")) {
    private var selectionStart: Pair<Int, Int>? = null

    private fun point(mouseX: Double, mouseY: Double) =
        (((mouseX - x) * RaceTeam.FLAG_WIDTH / width).toInt().coerceIn(0 until RaceTeam.FLAG_WIDTH)) to
            (((mouseY - y) * RaceTeam.FLAG_HEIGHT / height).toInt().coerceIn(0 until RaceTeam.FLAG_HEIGHT))

    override fun onClick(event: MouseButtonEvent, doubleClick: Boolean) {
        val (px, py) = point(event.x, event.y)
        if (editor.tool == FlagTool.SELECT) {
            selectionStart = px to py
            editor.selection = (px..px) to (py..py)
        } else apply(px, py)
    }

    override fun onDrag(event: MouseButtonEvent, dragX: Double, dragY: Double) {
        val mouseX = event.x
        val mouseY = event.y
        if (editor.tool == FlagTool.SELECT) {
            val (px, py) = point(mouseX, mouseY)
            selectionStart?.let { (startX, startY) -> editor.selection = (min(startX, px)..max(startX, px)) to (min(startY, py)..max(startY, py)) }
        } else if (isMouseOver(mouseX, mouseY)) {
            val steps = max(abs(dragX) * RaceTeam.FLAG_WIDTH / width, abs(dragY) * RaceTeam.FLAG_HEIGHT / height).toInt().coerceAtLeast(1)
            for (step in 0..steps) {
                val (px, py) = point(mouseX - dragX * step / steps, mouseY - dragY * step / steps)
                apply(px, py)
            }
        }
    }

    private fun apply(px: Int, py: Int) {
        if (editor.tool == FlagTool.EYEDROPPER) {
            val rgb = editor.pixel(px, py)
            editor.color = RaceColor((rgb shr 16 and 255) / 255.0, (rgb shr 8 and 255) / 255.0, (rgb and 255) / 255.0)
            picked(editor.color)
        } else if (editor.paint(px, py)) changed()
    }

    override fun updateWidgetNarration(output: NarrationElementOutput) = defaultButtonNarrationText(output)
    override fun extractWidgetRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        drawFlag(graphics, editor.design, x, y, width, height)
        if (editor.grid) {
            for (px in 0..RaceTeam.FLAG_WIDTH) {
                val line = x + px * width / RaceTeam.FLAG_WIDTH
                graphics.fill(line, y, line + 1, y + height, 0xff000000.toInt())
            }
            for (py in 0..RaceTeam.FLAG_HEIGHT) {
                val line = y + py * height / RaceTeam.FLAG_HEIGHT
                graphics.fill(x, line, x + width, line + 1, 0xff000000.toInt())
            }
        }
        editor.selection?.let { (xs, ys) ->
            val left = x + xs.first * width / RaceTeam.FLAG_WIDTH
            val top = y + ys.first * height / RaceTeam.FLAG_HEIGHT
            graphics.outline(left, top, x + (xs.last + 1) * width / RaceTeam.FLAG_WIDTH - left,
                y + (ys.last + 1) * height / RaceTeam.FLAG_HEIGHT - top, 0xff555555.toInt())
        }
    }
}

internal fun drawFlag(graphics: GuiGraphicsExtractor, design: FlagDesign, x: Int, y: Int, width: Int, height: Int) {
    for (py in 0 until design.height) {
        var px = 0
        while (px < design.width) {
            val rgb = design.colors[py * design.width + px]
            var end = px + 1
            while (end < design.width && design.colors[py * design.width + end] == rgb) end++
            graphics.fill(x + px * width / design.width, y + py * height / design.height,
                x + end * width / design.width, y + (py + 1) * height / design.height, rgb or 0xff000000.toInt())
            px = end
        }
    }
}
