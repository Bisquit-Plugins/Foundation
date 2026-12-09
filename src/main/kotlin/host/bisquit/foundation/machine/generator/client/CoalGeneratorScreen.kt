package host.bisquit.foundation.machine.generator.client

import host.bisquit.foundation.energy.formatEnergy
import host.bisquit.foundation.machine.MachineMenu
import host.bisquit.foundation.machine.client.MachineScreen
import host.bisquit.foundation.machine.client.guiTexture
import host.bisquit.foundation.machine.generator.CoalGeneratorBlockEntity
import host.bisquit.foundation.machine.gui
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory

class CoalGeneratorScreen(menu: MachineMenu<CoalGeneratorBlockEntity>, inventory: Inventory, title: Component) :
    MachineScreen<CoalGeneratorBlockEntity>(menu, inventory, title, guiTexture("coal_generator")) {
    override fun init() {
        super.init()
        titleLabelX = 55
    }

    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        super.extractLabels(graphics, mouseX, mouseY)
        val heat = machine.heat
        val warm = heat >= CoalGeneratorBlockEntity.MIN_HEAT
        graphics.centered(gui(if (warm) "status.generating" else "status.not_generating"), 122, 33)
        val detail = if (warm) Component.literal("${formatEnergy(machine.generating)}/t")
        else gui("status.hull_heat").append(": ${(heat / CoalGeneratorBlockEntity.MIN_HEAT * 100).toInt()}%")
        graphics.centered(detail, 122, 45)
    }
}
