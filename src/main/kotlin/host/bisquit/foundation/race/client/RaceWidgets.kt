package host.bisquit.foundation.race.client

import host.bisquit.foundation.Foundation
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractButton
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.narration.NarrationElementOutput
import net.minecraft.client.input.InputWithModifiers
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.network.chat.Component
import java.util.UUID

internal open class GradientButton(
    x: Int, y: Int, width: Int, height: Int, text: Component,
    private val lines: List<Component> = listOf(text), private val press: () -> Unit,
) : AbstractButton(x, y, width, height, text) {
    override fun onPress(input: InputWithModifiers) = press()
    override fun updateWidgetNarration(output: NarrationElementOutput) = defaultButtonNarrationText(output)
    override fun extractContents(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        val color = if (isHoveredOrFocused) 0x961e1e1e.toInt() else 0x960a0a0a.toInt()
        graphics.fillGradient(x, y, x + width, y + height, color, color)
        val font = Minecraft.getInstance().font
        val foreground = if (!active) 0xffa0a0a0.toInt() else if (isHoveredOrFocused) 0xffffffa0.toInt() else 0xffe0e0e0.toInt()
        lines.forEachIndexed { index, line ->
            graphics.centeredText(font, line, x + width / 2, y + (height - lines.size * 10) / 2 + index * 10, foreground)
        }
    }
}

internal class RaceTextBox(font: Font, x: Int, y: Int, width: Int, height: Int, text: Component) : EditBox(font, x, y, width, height, text) {
    init {
        setBordered(false)
        setTextColor(-1)
    }

    override fun extractWidgetRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        graphics.fillGradient(x - 2, y - 2, x + width + 2, y + height + 2, 0x961e1e1e.toInt(), 0x961e1e1e.toInt())
        super.extractWidgetRenderState(graphics, mouseX, mouseY, a)
    }
}

internal class RaceCheckbox(
    x: Int, y: Int, private val iconY: Int, text: Component,
    private val selected: () -> Boolean, private val press: () -> Unit,
) : AbstractButton(x, y, 13, 13, text) {
    init { setTooltip(Tooltip.create(text)) }
    override fun onPress(input: InputWithModifiers) = press()
    override fun updateWidgetNarration(output: NarrationElementOutput) = defaultButtonNarrationText(output)
    override fun extractContents(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, Foundation.id("textures/gui/gui.png"), x, y, if (selected()) 159f else 133f, iconY.toFloat(),
            13, 13, 26, 26, 256, 256)
        if (isHoveredOrFocused) graphics.outline(x, y, width, height, -1)
    }
}

/** The original sliders use top-to-bottom values and a horizontal variant for brush radius. */
internal class RaceSlider(
    x: Int, y: Int, width: Int, height: Int, text: Component, initial: Double,
    private val channel: Int? = null, private val vertical: Boolean = true,
    private val change: (Double) -> Unit,
) : AbstractWidget(x, y, width, height, text) {
    var value = initial.coerceIn(0.0, 1.0)
        private set

    init { setTooltip(Tooltip.create(text)) }
    fun setValue(next: Double) {
        value = next.coerceIn(0.0, 1.0)
        change(value)
    }
    private fun at(mouseX: Double, mouseY: Double) =
        setValue(if (vertical) (mouseY - y) / (height - 1).coerceAtLeast(1) else (mouseX - x) / (width - 1).coerceAtLeast(1))
    override fun onClick(event: MouseButtonEvent, doubleClick: Boolean) = at(event.x, event.y)
    override fun onDrag(event: MouseButtonEvent, dx: Double, dy: Double) = at(event.x, event.y)
    override fun keyPressed(event: KeyEvent): Boolean {
        if (!event.isLeft && !event.isRight && !event.isUp && !event.isDown) return false
        setValue(value + if (event.isLeft || event.isUp) -1.0 / 255 else 1.0 / 255)
        return true
    }
    override fun updateWidgetNarration(output: NarrationElementOutput) = defaultButtonNarrationText(output)
    override fun extractWidgetRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        val end = channel?.let { (255 shl it) or 0xff000000.toInt() } ?: 0xff565656.toInt()
        graphics.fillGradient(x, y, x + width, y + height, if (vertical) 0xff000000.toInt() else end, end)
        if (vertical) {
            val position = y + (value * (height - 1)).toInt()
            graphics.fill(x, position, x + width, position + 1, -1)
            graphics.centeredText(Minecraft.getInstance().font, (value * 255).toInt().toString(), x + width / 2, y + height + 3, -1)
        } else {
            val position = x + (value * (width - 1)).toInt()
            graphics.fill(position, y, position + 1, y + height, -1)
            graphics.centeredText(Minecraft.getInstance().font, (1 + (value * 10).toInt()).toString(), x + width / 2, y + 3, -1)
        }
    }
}

internal data class RaceListEntry(val id: UUID, val name: String, val color: Int = 0xbebebe)

internal class GradientList(x: Int, y: Int, width: Int, height: Int, text: Component) : AbstractWidget(x, y, width, height, text) {
    var entries: List<RaceListEntry> = emptyList()
        set(value) {
            field = value
            if (value.none { it.id == selected }) selected = null
            offset = offset.coerceIn(0, maxOffset)
        }
    var selected: UUID? = null
        private set
    private var offset = 0
    private val maxOffset get() = (entries.size * 20 - height).coerceAtLeast(0)
    private fun scrollTo(mouseY: Double) { offset = ((mouseY - y - 7) / (height - 15) * maxOffset).toInt().coerceIn(0, maxOffset) }
    override fun onClick(event: MouseButtonEvent, doubleClick: Boolean) {
        if (event.x >= x + width - 10) scrollTo(event.y)
        else selected = entries.getOrNull(((event.y - y + offset) / 20).toInt())?.id
    }
    override fun onDrag(event: MouseButtonEvent, dx: Double, dy: Double) {
        if (event.x >= x + width - 10) scrollTo(event.y)
    }
    override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
        if (!isMouseOver(mouseX, mouseY)) return false
        offset = (offset - scrollY.toInt() * 20).coerceIn(0, maxOffset)
        return true
    }
    override fun keyPressed(event: KeyEvent): Boolean {
        if (!event.isUp && !event.isDown || entries.isEmpty()) return false
        val index = (entries.indexOfFirst { it.id == selected } + if (event.isUp) -1 else 1).coerceIn(entries.indices)
        selected = entries[index].id
        offset = (index * 20).coerceIn(0, maxOffset)
        return true
    }
    override fun updateWidgetNarration(output: NarrationElementOutput) = defaultButtonNarrationText(output)
    override fun extractWidgetRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        graphics.fillGradient(x, y, x + width - 10, y + height, 0xff1e1e1e.toInt(), 0xff1e1e1e.toInt())
        graphics.enableScissor(x + 1, y + 1, x + width - 10, y + height - 1)
        entries.forEachIndexed { index, entry ->
            val row = y + index * 20 - offset
            if (row + 20 > y && row < y + height) {
                val color = if (entry.id == selected) 0xff232323.toInt() else 0xff191919.toInt()
                graphics.fill(x + 1, row, x + width - 10, row + 19, color)
                graphics.centeredText(Minecraft.getInstance().font, entry.name, x + (width - 10) / 2, row + 6, entry.color or 0xff000000.toInt())
            }
        }
        graphics.disableScissor()
        graphics.fill(x + width - 9, y, x + width, y + height, 0xff323232.toInt())
        val thumb = y + if (maxOffset == 0) 0 else offset * (height - 15) / maxOffset
        graphics.fill(x + width - 9, thumb, x + width, thumb + 15, 0xff5a5a5a.toInt())
        graphics.outline(x, y, width, height, 0xff000000.toInt())
    }
}
