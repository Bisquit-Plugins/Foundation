package host.bisquit.foundation.oxygen.client

import host.bisquit.foundation.machine.client.GcCheckbox
import host.bisquit.foundation.machine.client.MachineScreen
import host.bisquit.foundation.machine.gui
import host.bisquit.foundation.oxygen.OxygenDetectorMenu
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory

/** A small panel with the detector's reading, an invert checkbox and the resulting redstone output. */
class OxygenDetectorScreen(menu: OxygenDetectorMenu, inventory: Inventory, title: Component) :
    AbstractContainerScreen<OxygenDetectorMenu>(menu, inventory, title) {
    init {
        imageWidth = 176
        imageHeight = 74
    }

    override fun init() {
        super.init()
        addRenderableWidget(GcCheckbox(leftPos + 8, topPos + 34, gui("oxygen.detector.invert"), selected = { menu.inverted }) {
            minecraft?.gameMode?.handleInventoryButtonClick(menu.containerId, OxygenDetectorMenu.INVERT_BUTTON)
        })
    }

    override fun render(graphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        super.render(graphics, mouseX, mouseY, partialTick)
        renderTooltip(graphics, mouseX, mouseY)
    }

    override fun renderBg(graphics: GuiGraphics, partialTick: Float, mouseX: Int, mouseY: Int) {
        val right = leftPos + imageWidth
        val bottom = topPos + imageHeight
        graphics.fill(leftPos, topPos, right, bottom, 0xFF000000.toInt())
        graphics.fill(leftPos + 1, topPos + 1, right - 1, bottom - 1, 0xFFFFFFFF.toInt())
        graphics.fill(leftPos + 3, topPos + 3, right - 1, bottom - 1, 0xFF555555.toInt())
        graphics.fill(leftPos + 3, topPos + 3, right - 3, bottom - 3, 0xFFC6C6C6.toInt())
    }

    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) {
        graphics.drawString(font, title, (imageWidth - font.width(title)) / 2, 6, MachineScreen.TEXT_COLOR, false)
        val reading = if (menu.active) gui("oxygen.detector.detected").withStyle(ChatFormatting.DARK_GREEN)
        else gui("oxygen.detector.none").withStyle(ChatFormatting.DARK_RED)
        graphics.drawString(font, gui("status").append(": ").append(reading), 8, 20, MachineScreen.TEXT_COLOR, false)
        val output = if (menu.powered) gui("oxygen.on").withStyle(ChatFormatting.DARK_GREEN) else gui("oxygen.off").withStyle(ChatFormatting.DARK_RED)
        graphics.drawString(font, gui("oxygen.detector.output").append(": ").append(output), 8, 56, MachineScreen.TEXT_COLOR, false)
    }
}
