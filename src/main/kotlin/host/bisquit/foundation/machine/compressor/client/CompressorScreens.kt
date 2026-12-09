package host.bisquit.foundation.machine.compressor.client

import host.bisquit.foundation.machine.MachineMenu
import host.bisquit.foundation.machine.client.Fill
import host.bisquit.foundation.machine.client.MachineScreen
import host.bisquit.foundation.machine.client.guiTexture
import host.bisquit.foundation.machine.compressor.CompressorBlockEntity
import host.bisquit.foundation.machine.compressor.Compressors
import host.bisquit.foundation.machine.compressor.ElectricCompressorBlockEntity
import host.bisquit.foundation.machine.gui
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory

private fun progressLine(progress: Int, total: Int) = listOf<Component>(gui("progress").append(": ${progress * 100 / total}%"))

private fun activity(working: Boolean, active: String) =
    if (working) gui(active).withStyle(ChatFormatting.GREEN) else gui("status.idle").withStyle(ChatFormatting.GOLD)

class CompressorScreen(menu: MachineMenu<CompressorBlockEntity>, inventory: Inventory, title: Component) :
    MachineScreen<CompressorBlockEntity>(menu, inventory, title, guiTexture("ingot_compressor"), height = 192) {
    init {
        info(77, 30, 52, 25) { progressLine(machine.progress, Compressors.PROCESS_TIME) }
        gauge(77, 36, 176, 13, 54, 17) { machine.progress.toFloat() / Compressors.PROCESS_TIME }
        gauge(81, 27, 176, 30, 14, 14, Fill.UP) { if (machine.burnDuration > 0) machine.burnTime.toFloat() / machine.burnDuration else 0f }
        sprite(101, 28, 176, 0, 15, 13) { machine.progress > Compressors.PROCESS_TIME / 2 }
    }

    override fun init() {
        super.init()
        titleLabelX = 10
    }

    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        super.extractLabels(graphics, mouseX, mouseY)
        val fuel = gui("fuel").append(":")
        graphics.text(fuel, 50 - font.width(fuel), 79)
        graphics.centered(gui("status").append(":"), 120, 70)
        graphics.centered(activity(machine.progress > 0, "status.compressing"), 120, 80)
    }
}

class ElectricCompressorScreen(menu: MachineMenu<ElectricCompressorBlockEntity>, inventory: Inventory, title: Component) :
    MachineScreen<ElectricCompressorBlockEntity>(menu, inventory, title, guiTexture("electric_ingot_compressor"), height = 199) {
    init {
        energyGauge(18, 96, 176, 30, iconX = 4, iconY = 95, iconU = 176, iconV = 37)
        batteryInfo(55, 75)
        info(77, 30, 52, 25) { progressLine(machine.progress, machine.processTime) }
        gauge(77, 38, 176, 13, 54, 17) { machine.progress.toFloat() / machine.processTime }
        sprite(101, 30, 176, 0, 15, 13) { machine.progress > machine.processTime / 2 }
        inventoryLabelY = imageHeight - 93
    }

    override fun init() {
        super.init()
        titleLabelX = 10
    }

    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        super.extractLabels(graphics, mouseX, mouseY)
        val status = machine.status(null, activity(machine.progress > 0, "status.running"), short = true)
        graphics.centered(gui("status").append(": ").append(status), 120, 75)
    }
}
