package host.bisquit.foundation.miner.client

import host.bisquit.foundation.machine.MachineMenu
import host.bisquit.foundation.machine.client.MachineScreen
import host.bisquit.foundation.machine.client.guiTexture
import host.bisquit.foundation.miner.MinerBase
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.Button
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory

internal class MinerScreen(menu: MachineMenu<MinerBase>, inventory: Inventory, title: Component) :
    MachineScreen<MinerBase>(menu, inventory, title, guiTexture("gui_astro_miner_dock"), 221) {
    private var recall: Button? = null

    init {
        imageWidth = 256
        titleLabelX = 7
        titleLabelY = 6
        inventoryLabelX = 7
        inventoryLabelY = 221 - 92
        batteryInfo(230, 108)
        info(233, 29, 10, 68) { energyTooltip(machine.energy) }
    }

    override fun init() {
        super.init()
        recall = addRenderableWidget(Button.builder(text("recall")) {
            minecraft?.gameMode?.handleInventoryButtonClick(menu.containerId, MachineMenu.DISABLE_BUTTON)
        }.bounds(leftPos + 173, topPos + 195, 76, 20).build())
    }

    override fun render(graphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        recall?.active = machine.minerState in 2..4
        super.render(graphics, mouseX, mouseY, partialTick)
    }

    override fun renderBg(graphics: GuiGraphics, partialTick: Float, mouseX: Int, mouseY: Int) {
        super.renderBg(graphics, partialTick, mouseX, mouseY)
        val fill = (machine.energy.stored.toLong() * 66 / machine.energy.capacity).toInt()
        graphics.fill(leftPos + 234, topPos + 29 + 66 - fill, leftPos + 242, topPos + 95, 0xffc1aa24.toInt())
        if (machine.energy.stored > 0) graphics.blit(guiTexture("cargo_loader"), leftPos + 233, topPos + 17, 176, 0, 11, 10)
    }

    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) {
        super.renderLabels(graphics, mouseX, mouseY)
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
        graphics.text(text(status).withStyle(color), 177, 141)
        if (machine.minerState == 0 || machine.minerState in 2..4) {
            graphics.text(Component.literal("Δx: ${delta(machine.minerDX)}"), 186, 152)
            graphics.text(Component.literal("Δy: ${delta(machine.minerDY)}"), 186, 162)
            graphics.text(Component.literal("Δz: ${delta(machine.minerDZ)}"), 186, 172)
            graphics.text(text("mined").append(": ${machine.minerCount}"), 177, 183)
        }
    }

    private fun delta(value: Int) = if (value > 0) "+$value" else "$value"
    private fun text(key: String) = Component.translatable("miner.foundation.$key")
}
