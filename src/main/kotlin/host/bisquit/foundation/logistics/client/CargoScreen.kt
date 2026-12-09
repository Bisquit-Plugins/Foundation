package host.bisquit.foundation.logistics.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.logistics.CargoMachine
import host.bisquit.foundation.logistics.logisticsGui
import host.bisquit.foundation.machine.MachineMenu
import host.bisquit.foundation.machine.client.MachineScreen
import host.bisquit.foundation.machine.gui
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory

internal class CargoScreen(menu: MachineMenu<CargoMachine>, inventory: Inventory, title: Component) :
    MachineScreen<CargoMachine>(menu, inventory, title, Foundation.id("textures/gui/cargo_loader.png"), 201, textureY = 5) {
    init {
        titleLabelX = 60
        titleLabelY = 12
        inventoryLabelY = 111
        batteryInfo(10, 27)
        energyGauge(108, 102, 187, 0, 94, 101, 176, 0)
        disableButton(87, 77) {
            logisticsGui(if (machine.unloading) {
                if (machine.disabled) "unloaditems" else "stopunloading"
            } else if (machine.disabled) "loaditems" else "stoploading")
        }
    }

    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        super.extractLabels(graphics, mouseX, mouseY)
        graphics.text(gui("status").append(": ").append(machine.statusText()), 11, 67)
    }
}
