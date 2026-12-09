package host.bisquit.foundation.machine.storage.client

import host.bisquit.foundation.energy.formatEnergy
import host.bisquit.foundation.machine.MachineMenu
import host.bisquit.foundation.machine.client.MachineScreen
import host.bisquit.foundation.machine.client.guiTexture
import host.bisquit.foundation.machine.gui
import host.bisquit.foundation.machine.storage.EnergyStorageBlockEntity
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory

class EnergyStorageScreen(menu: MachineMenu<EnergyStorageBlockEntity>, inventory: Inventory, title: Component) :
    MachineScreen<EnergyStorageBlockEntity>(menu, inventory, title, guiTexture("energy_storage_module")) {
    private val energy = machine.energy

    init {
        gauge(87, 52, 176, 0, 72, 3) { energy.stored.toFloat() / energy.capacity }
    }

    override fun init() {
        super.init()
        titleLabelX = (imageWidth - font.width(title)) / 2
    }

    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        super.extractLabels(graphics, mouseX, mouseY)
        graphics.centered(Component.literal(formatEnergy(energy.stored)), 122, 25)
        graphics.centered(gui("of").append(" ${formatEnergy(energy.capacity)}"), 122, 34)
        graphics.centered(gui("max_output").append(": ${formatEnergy(energy.maxExtract)}/t"), 114, 64)
    }
}
