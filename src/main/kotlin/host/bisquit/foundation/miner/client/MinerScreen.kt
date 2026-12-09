package host.bisquit.foundation.miner.client

import host.bisquit.foundation.machine.MachineMenu
import host.bisquit.foundation.machine.client.InfoRegion
import host.bisquit.foundation.machine.client.MachineScreen
import host.bisquit.foundation.machine.client.blitGui
import host.bisquit.foundation.machine.client.guiTexture
import host.bisquit.foundation.machine.gui
import host.bisquit.foundation.miner.MinerBase
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory

/** The dock's screen: its 72 cargo slots, power, a recall button and the linked miner's status. Wider than a machine screen. */
internal class MinerScreen(menu: MachineMenu<MinerBase>, inventory: Inventory, title: Component) :
    AbstractContainerScreen<MachineMenu<MinerBase>>(menu, inventory, title, 256, 221) {
    private val machine get() = menu.machine
    private val texture = guiTexture("gui_astro_miner_dock")
    private val regions = listOf(
        InfoRegion(229, 107, 18, 18) { listOf(gui("battery_slot.0"), gui("battery_slot.1")) },
        InfoRegion(233, 29, 10, 68) { MachineScreen.energyTooltip(machine.energy) },
    )
    private var recall: Button? = null

    init {
        titleLabelX = 7
        titleLabelY = 6
        inventoryLabelX = 7
        inventoryLabelY = 221 - 92
    }

    override fun init() {
        super.init()
        recall = addRenderableWidget(Button.builder(text("recall")) {
            minecraft.gameMode?.handleInventoryButtonClick(menu.containerId, MachineMenu.DISABLE_BUTTON)
        }.bounds(leftPos + 173, topPos + 195, 76, 20).build())
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        recall?.active = machine.minerState in 2..4
        super.extractRenderState(graphics, mouseX, mouseY, a)
        if (!menu.carried.isEmpty || hoveredSlot?.hasItem() == true) return
        regions.firstNotNullOfOrNull { it.tooltip(mouseX - leftPos, mouseY - topPos) }
            ?.let { graphics.setComponentTooltipForNextFrame(font, it, mouseX, mouseY) }
    }

    override fun extractBackground(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        super.extractBackground(graphics, mouseX, mouseY, a)
        graphics.blitGui(texture, leftPos, topPos, 0, 0, imageWidth, imageHeight)
        val fill = (machine.energy.stored.toLong() * 66 / machine.energy.capacity).toInt()
        graphics.fill(leftPos + 234, topPos + 29 + 66 - fill, leftPos + 242, topPos + 95, 0xffc1aa24.toInt())
        if (machine.energy.stored > 0) graphics.blitGui(guiTexture("cargo_loader"), leftPos + 233, topPos + 17, 176, 0, 11, 10)
    }

    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        super.extractLabels(graphics, mouseX, mouseY)
        val status = when (machine.minerState) {
            -2 -> "out_of_range"
            -1 -> "offline"
            0 -> "stuck"
            1 -> "docked"
            2 -> "travelling"
            3 -> "mining"
            4 -> "returning"
            5 -> "docking"
            else -> return
        }
        val color = when (machine.minerState) { -2, -1 -> ChatFormatting.GOLD; 0 -> ChatFormatting.RED; else -> ChatFormatting.GREEN }
        graphics.label(text(status).withStyle(color), 177, 141)
        if (machine.minerState == 0 || machine.minerState in 2..4) {
            graphics.label(Component.literal("Δx: ${delta(machine.minerDX)}"), 186, 152)
            graphics.label(Component.literal("Δy: ${delta(machine.minerDY)}"), 186, 162)
            graphics.label(Component.literal("Δz: ${delta(machine.minerDZ)}"), 186, 172)
            graphics.label(text("mined").append(": ${machine.minerCount}"), 177, 183)
        }
    }

    private fun GuiGraphicsExtractor.label(text: Component, x: Int, y: Int) = text(font, text, x, y, MachineScreen.TEXT_COLOR, false)
    private fun delta(value: Int) = if (value > 0) "+$value" else "$value"
    private fun text(key: String) = Component.translatable("miner.foundation.$key")
}
