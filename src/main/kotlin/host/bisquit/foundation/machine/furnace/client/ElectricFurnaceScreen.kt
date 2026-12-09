package host.bisquit.foundation.machine.furnace.client

import host.bisquit.foundation.machine.MachineMenu
import host.bisquit.foundation.machine.client.MachineScreen
import host.bisquit.foundation.machine.client.guiTexture
import host.bisquit.foundation.machine.furnace.ElectricFurnaceBlockEntity
import host.bisquit.foundation.machine.gui
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory

class ElectricFurnaceScreen(menu: MachineMenu<ElectricFurnaceBlockEntity>, inventory: Inventory, title: Component) :
    MachineScreen<ElectricFurnaceBlockEntity>(
        menu, inventory, title, guiTexture(if (menu.machine.arc) "electric_arc_furnace" else "electric_furnace"),
    ) {
    init {
        gauge(78, 24, 176, 0, 23, 15) { machine.progress.toFloat() / machine.processTime }
        energyGauge(40, 53, 176, 15, iconX = 26, iconY = 52, iconU = 176, iconV = 22)
        batteryInfo(8, 49)
    }

    override fun init() {
        super.init()
        titleLabelX = 45
    }

    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        super.extractLabels(graphics, mouseX, mouseY)
        val active = if (machine.progress > 0) gui("status.running").withStyle(ChatFormatting.GREEN)
        else gui("status.idle").withStyle(ChatFormatting.GOLD)
        graphics.text(gui("status").append(": "), 97, 52)
        graphics.text(machine.status(active, short = true), 107, 62)
    }
}
