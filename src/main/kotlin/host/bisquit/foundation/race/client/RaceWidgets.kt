package host.bisquit.foundation.race.client

import host.bisquit.foundation.Foundation
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.AbstractButton
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.narration.NarrationElementOutput
import net.minecraft.network.chat.Component
import org.lwjgl.glfw.GLFW
import java.util.UUID

internal open class GradientButton(
    x: Int, y: Int, width: Int, height: Int, text: Component,
    private val lines: List<Component> = listOf(text), private val press: () -> Unit,
) : AbstractButton(x, y, width, height, text) {
    override fun onPress() = press()
    override fun updateWidgetNarration(output: NarrationElementOutput) = defaultButtonNarrationText(output)
    override fun renderWidget(graphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        val color = if (isHoveredOrFocused) 0x961e1e1e.toInt() else 0x960a0a0a.toInt()
        graphics.fillGradient(x, y, x + width, y + height, color, color)
        val font = Minecraft.getInstance().font
        val foreground = if (!active) 0xa0a0a0 else if (isHoveredOrFocused) 0xffffa0 else 0xe0e0e0
        lines.forEachIndexed { index, line ->
            graphics.drawCenteredString(font, line, x + width / 2, y + (height - lines.size * 10) / 2 + index * 10, foreground)
        }
    }
}

internal class RaceTextBox(font: Font, x: Int, y: Int, width: Int, height: Int, text: Component) : EditBox(font, x, y, width, height, text) {
    init {
        setBordered(false)
        setTextColor(0xffffff)
    }

    override fun renderWidget(graphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        graphics.fillGradient(x - 2, y - 2, x + width + 2, y + height + 2, 0x961e1e1e.toInt(), 0x961e1e1e.toInt())
        super.renderWidget(graphics, mouseX, mouseY, partialTick)
    }
}

internal class RaceCheckbox(
    x: Int, y: Int, private val iconY: Int, text: Component,
    private val selected: () -> Boolean, private val press: () -> Unit,
) : AbstractButton(x, y, 13, 13, text) {
    init { tooltip = Tooltip.create(text) }
    override fun onPress() = press()
    override fun updateWidgetNarration(output: NarrationElementOutput) = defaultButtonNarrationText(output)
    override fun renderWidget(graphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        graphics.blit(Foundation.id("textures/gui/gui.png"), x, y, 13, 13, if (selected()) 159f else 133f, iconY.toFloat(), 26, 26, 256, 256)
        if (isHoveredOrFocused) graphics.renderOutline(x, y, width, height, -1)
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

    init { tooltip = Tooltip.create(text) }
    fun setValue(next: Double) {
        value = next.coerceIn(0.0, 1.0)
        change(value)
    }
    private fun at(mouseX: Double, mouseY: Double) =
        setValue(if (vertical) (mouseY - y) / (height - 1).coerceAtLeast(1) else (mouseX - x) / (width - 1).coerceAtLeast(1))
    @Suppress("OVERRIDE_DEPRECATION")
    override fun onClick(mouseX: Double, mouseY: Double) = at(mouseX, mouseY)
    override fun onDrag(mouseX: Double, mouseY: Double, dragX: Double, dragY: Double) = at(mouseX, mouseY)
    override fun keyPressed(key: Int, scanCode: Int, modifiers: Int): Boolean {
        if (key !in listOf(GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_DOWN)) return false
        setValue(value + if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_UP) -1.0 / 255 else 1.0 / 255)
        return true
    }
    override fun updateWidgetNarration(output: NarrationElementOutput) = defaultButtonNarrationText(output)
    override fun renderWidget(graphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        val end = channel?.let { (255 shl it) or 0xff000000.toInt() } ?: 0xff565656.toInt()
        graphics.fillGradient(x, y, x + width, y + height, if (vertical) 0xff000000.toInt() else end, end)
        if (vertical) {
            val position = y + (value * (height - 1)).toInt()
            graphics.fill(x, position, x + width, position + 1, -1)
            graphics.drawCenteredString(Minecraft.getInstance().font, (value * 255).toInt().toString(), x + width / 2, y + height + 3, -1)
        } else {
            val position = x + (value * (width - 1)).toInt()
            graphics.fill(position, y, position + 1, y + height, -1)
            graphics.drawCenteredString(Minecraft.getInstance().font, (1 + (value * 10).toInt()).toString(), x + width / 2, y + 3, -1)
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
    @Suppress("OVERRIDE_DEPRECATION")
    override fun onClick(mouseX: Double, mouseY: Double) {
        if (mouseX >= x + width - 10) scrollTo(mouseY)
        else selected = entries.getOrNull(((mouseY - y + offset) / 20).toInt())?.id
    }
    override fun onDrag(mouseX: Double, mouseY: Double, dragX: Double, dragY: Double) {
        if (mouseX >= x + width - 10) scrollTo(mouseY)
    }
    override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
        if (!isMouseOver(mouseX, mouseY)) return false
        offset = (offset - scrollY.toInt() * 20).coerceIn(0, maxOffset)
        return true
    }
    override fun keyPressed(key: Int, scanCode: Int, modifiers: Int): Boolean {
        if (key != GLFW.GLFW_KEY_UP && key != GLFW.GLFW_KEY_DOWN || entries.isEmpty()) return false
        val index = (entries.indexOfFirst { it.id == selected } + if (key == GLFW.GLFW_KEY_UP) -1 else 1).coerceIn(entries.indices)
        selected = entries[index].id
        offset = (index * 20).coerceIn(0, maxOffset)
        return true
    }
    override fun updateWidgetNarration(output: NarrationElementOutput) = defaultButtonNarrationText(output)
    override fun renderWidget(graphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        graphics.fillGradient(x, y, x + width - 10, y + height, 0xff1e1e1e.toInt(), 0xff1e1e1e.toInt())
        graphics.enableScissor(x + 1, y + 1, x + width - 10, y + height - 1)
        entries.forEachIndexed { index, entry ->
            val row = y + index * 20 - offset
            if (row + 20 > y && row < y + height) {
                val color = if (entry.id == selected) 0xff232323.toInt() else 0xff191919.toInt()
                graphics.fill(x + 1, row, x + width - 10, row + 19, color)
                graphics.drawCenteredString(Minecraft.getInstance().font, entry.name, x + (width - 10) / 2, row + 6, entry.color)
            }
        }
        graphics.disableScissor()
        graphics.fill(x + width - 9, y, x + width, y + height, 0xff323232.toInt())
        val thumb = y + if (maxOffset == 0) 0 else offset * (height - 15) / maxOffset
        graphics.fill(x + width - 9, thumb, x + width, thumb + 15, 0xff5a5a5a.toInt())
        graphics.renderOutline(x, y, width, height, 0xff000000.toInt())
    }
}
