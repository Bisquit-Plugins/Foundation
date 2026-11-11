package host.bisquit.space.logistics.client

import host.bisquit.space.BisquitSpace
import host.bisquit.space.logistics.CargoMachine
import host.bisquit.space.logistics.logisticsGui
import host.bisquit.space.machine.MachineMenu
import host.bisquit.space.machine.client.MachineScreen
import host.bisquit.space.machine.gui
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory

internal class CargoScreen(menu: MachineMenu<CargoMachine>, inventory: Inventory, title: Component) :
    MachineScreen<CargoMachine>(menu, inventory, title, BisquitSpace.id("textures/gui/cargo_loader.png"), 201) {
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

    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) {
        super.renderLabels(graphics, mouseX, mouseY)
        graphics.centered(gui("status").append(": ").append(machine.statusText()), imageWidth / 2, 68)
    }
}
