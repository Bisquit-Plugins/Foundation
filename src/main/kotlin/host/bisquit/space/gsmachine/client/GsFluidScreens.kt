package host.bisquit.space.gsmachine.client

import host.bisquit.space.energy.formatEnergy
import host.bisquit.space.gsmachine.*
import host.bisquit.space.machine.MachineBlockEntity
import host.bisquit.space.machine.MachineMenu
import host.bisquit.space.machine.MachineTank
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.Button
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory
import net.neoforged.neoforge.network.PacketDistributor

internal fun fluidText(key: String) = Component.translatable("gsfluid.$key")

abstract class GsFluidScreen<T : MachineBlockEntity>(menu: MachineMenu<T>, inventory: Inventory, title: Component,
    height: Int, header: Int = -1, upgrades: Boolean = false) : GsScreen<T>(menu, inventory, title, height, header, upgrades) {
    protected fun fluid(x: Int, y: Int, tank: MachineTank = checkNotNull(machine.fluidTank)) {
        sprite(x, y, 180, 67, 20, 42) { true }
        fluidGauge(x + 1, y + 1, 16, 38, tank)
        sprite(x, y, 200, 67, 20, 42) { true }
    }

    protected fun status(graphics: GuiGraphics, running: Boolean, x: Int, y: Int) {
        val text = machine.status(fluidText(if (running) "gui.status.running.name" else "gui.status.idle.name"))
        graphics.drawString(font, text, x, y, 0xFFFFFF, false)
    }
}

class FluidGeneratorScreen(menu: MachineMenu<FluidGeneratorBlockEntity>, inventory: Inventory, title: Component) :
    GsFluidScreen<FluidGeneratorBlockEntity>(menu, inventory, title, 170, 4) {
    init {
        fluid(15, 35)
        progress(45, 40, 15) { if (machine.generating > 0) 1f else 0f }
        info(72, 22, 100, 58) { energyTooltip(machine.energy) }
    }

    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) {
        super.renderLabels(graphics, mouseX, mouseY)
        val key = when {
            machine.fluidTank.isEmpty -> "gui.status.nofuelgenerator.name"
            machine.energy.space == 0 -> "gui.status.energy_storage_is_full.name"
            machine.generating > 0 -> "gui.status.generating.name"
            else -> "gui.status.not_generating.name"
        }
        graphics.drawWordWrap(font, fluidText(key).append(if (machine.generating > 0) " ${formatEnergy(machine.generating)}/t" else ""), 72, 22, 100, 0xFFFFFF)
        graphics.centered(fluidText("gui.max_output.desc").append(": ${formatEnergy(machine.outputRate)}/t"), 116, 72)
    }
}

class GasCollectorScreen(menu: MachineMenu<GasCollectorBlockEntity>, inventory: Inventory, title: Component) :
    GsFluidScreen<GasCollectorBlockEntity>(menu, inventory, title, 204, upgrades = true) {
    init {
        fluid(69, 18)
        power(7, 102)
        batteryInfo(79, 101)
        info(5, 17, 18, 18) { listOf(fluidText("gui.atmospheric_value_work.desc")) }
    }

    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) {
        super.renderLabels(graphics, mouseX, mouseY)
        status(graphics, machine.active, 100, 104)
    }
}

class LiquidExtractorScreen(menu: MachineMenu<LiquidExtractorBlockEntity>, inventory: Inventory, title: Component) :
    GsFluidScreen<LiquidExtractorBlockEntity>(menu, inventory, title, 190, upgrades = true) {
    init {
        fluid(68, 18)
        power(30, 84)
        batteryInfo(10, 80)
        for (x in listOf(45, 105)) for (y in listOf(36, 56)) sprite(x, y, 221, 87, 22, 22) { true }
    }

    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) {
        super.renderLabels(graphics, mouseX, mouseY)
        status(graphics, machine.progress > 0, 100, 84)
    }
}

class LiquidSeparatorScreen(menu: MachineMenu<LiquidSeparatorBlockEntity>, inventory: Inventory, title: Component) :
    GsFluidScreen<LiquidSeparatorBlockEntity>(menu, inventory, title, 205, upgrades = true) {
    private var reverseButton: Button? = null

    init {
        fluid(68, 38)
        fluid(124, 38, machine.firstTank)
        fluid(9, 38, machine.secondTank)
        power(6, 95)
        batteryInfo(79, 91)
        sprite(110, 44, 192, 109, 26, 15) { !machine.reverse }
        sprite(35, 44, 181, 142, 26, 15) { !machine.reverse }
        sprite(35, 44, 192, 109, 26, 15) { machine.reverse }
        sprite(110, 44, 181, 142, 26, 15) { machine.reverse }
        gauge(110, 44, 192, 125, 26, 15) { machine.progress / 50f }
        gauge(35, 44, 181, 158, 26, 15) { machine.progress / 50f }
    }

    override fun init() {
        super.init()
        reverseButton = addRenderableWidget(Button.builder(Component.literal(if (machine.reverse) "R-" else "R+")) {
            PacketDistributor.sendToServer(MachineAction(machine.blockPos, 0))
        }.bounds(leftPos + 110, topPos + 65, 20, 20).build())
    }

    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) {
        super.renderLabels(graphics, mouseX, mouseY)
        reverseButton?.message = Component.literal(if (machine.reverse) "R-" else "R+")
        status(graphics, machine.progress > 0, 102, 95)
    }
}

/** The old burner had no GUI; its battery and tank use the shared GalaxySpace machine atlas. */
class GasBurnerScreen(menu: MachineMenu<GasBurnerBlockEntity>, inventory: Inventory, title: Component) :
    GsFluidScreen<GasBurnerBlockEntity>(menu, inventory, title, 205) {
    init { fluid(68, 38); power(6, 95); batteryInfo(79, 91) }

    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) {
        super.renderLabels(graphics, mouseX, mouseY)
        status(graphics, machine.active, 102, 95)
    }
}
