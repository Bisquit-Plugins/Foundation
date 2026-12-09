package host.bisquit.foundation.refining.client

import host.bisquit.foundation.machine.MachineMenu
import host.bisquit.foundation.machine.client.GcCheckbox
import host.bisquit.foundation.machine.client.MachineScreen
import host.bisquit.foundation.machine.client.guiTexture
import host.bisquit.foundation.machine.gui
import host.bisquit.foundation.refining.FluidMachine
import host.bisquit.foundation.refining.FuelLoader
import host.bisquit.foundation.refining.GasLiquefier
import host.bisquit.foundation.refining.MethaneSynthesizer
import host.bisquit.foundation.refining.Refinery
import host.bisquit.foundation.refining.RefiningControl
import host.bisquit.foundation.refining.Terraformer
import host.bisquit.foundation.refining.WaterElectrolyzer
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory
import net.neoforged.neoforge.client.network.ClientPacketDistributor

abstract class ProcessingScreen<T : FluidMachine>(menu: MachineMenu<T>, inventory: Inventory, title: Component, texture: String) :
    MachineScreen<T>(menu, inventory, title, guiTexture(texture), 168) {
    init { inventoryLabelY = 75 }

    protected fun status(graphics: GuiGraphicsExtractor, value: Component, x: Int = 56, valueX: Int = x + 6, valueY: Int = 60) {
        graphics.text(gui("refining.status").append(":"), x, 50)
        graphics.text(value, valueX, valueY)
    }

    /** The Mars and Venus machines say "Low energy" where the core machines say they lack power. */
    protected fun planetStatus(value: Component): Component =
        if (!machine.redstoneOff && !machine.hasEnoughEnergyToRun) gui("refining.low_energy").withStyle(ChatFormatting.RED) else value
}

class RefineryScreen(menu: MachineMenu<Refinery>, inventory: Inventory, title: Component) :
    ProcessingScreen<Refinery>(menu, inventory, title, "refinery") {
    init {
        fluidGauge(7, 28, 16, 38, machine.oilTank)
        fluidGauge(153, 28, 16, 38, machine.fuelTank)
        batteryInfo(38, 51)
        energyGauge(63, 17, 176, 38, 49, 16, 208, 0)
        disableButton(49, 28) { gui(if (machine.disabled) "refining.refine" else "refining.stop_refining") }
        info(152, 6, 18, 18) { listOf(gui("refining.fuel_output.0"), gui("refining.fuel_output.1"), gui("refining.fuel_output.2")) }
    }
    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        graphics.centered(title, imageWidth / 2, 5)
        graphics.text(playerInventoryTitle, 8, inventoryLabelY)
        status(graphics, machine.refiningStatus(), 60, 60, 61)
    }
}

class FuelLoaderScreen(menu: MachineMenu<FuelLoader>, inventory: Inventory, title: Component) :
    MachineScreen<FuelLoader>(menu, inventory, title, guiTexture("fuel_loader"), 180, textureY = 5) {
    init {
        inventoryLabelY = 75
        fluidGauge(7, 33, 16, 38)
        batteryInfo(51, 55)
        energyGauge(113, 66, 192, 0, 99, 65, 192, 7)
        disableButton(90, 41) { gui(if (machine.disabled) "refining.load_fuel" else "refining.stop_loading") }
    }
    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        graphics.text(title, 60, 10)
        graphics.text(gui("refining.status").append(": ").append(machine.loadingStatus()), 28, 22)
        graphics.text(playerInventoryTitle, 8, inventoryLabelY)
    }
}

class LiquefierScreen(menu: MachineMenu<GasLiquefier>, inventory: Inventory, title: Component) :
    ProcessingScreen<GasLiquefier>(menu, inventory, title, "gas_liquefier") {
    init {
        fluidGauge(7, 28, 16, 38, machine.gasTank)
        fluidGauge(132, 28, 16, 38, machine.liquidTank)
        batteryInfo(34, 50)
        energyGauge(42, 17, 176, 38, 28, 16, 208, 0)
        disableButton(39, 28) { gui(if (machine.disabled) "refining.liquefy" else "refining.stop_liquefying") }
        info(6, 6, 18, 18) { legacyLines("gas_input.0", "gas_input.1") }
        info(131, 6, 39, 18) { listOf(gui("refining.liquid_output")) }
    }
    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        graphics.text(title, 40, 5)
        graphics.text(playerInventoryTitle, 8, inventoryLabelY)
        status(graphics, planetStatus(machine.liquefyingStatus()))
    }
}

class SynthesizerScreen(menu: MachineMenu<MethaneSynthesizer>, inventory: Inventory, title: Component) :
    ProcessingScreen<MethaneSynthesizer>(menu, inventory, title, "methane_synthesizer") {
    init {
        fluidGauge(7, 28, 16, 38, machine.hydrogenTank)
        fluidGauge(28, 28, 16, 20, machine.carbonDioxideTank)
        fluidGauge(153, 28, 16, 38, machine.methaneTank)
        batteryInfo(53, 53)
        energyGauge(66, 17, 176, 38, 52, 16, 208, 0)
        disableButton(60, 28) { gui(if (machine.disabled) "refining.liquefy" else "refining.stop_liquefying") }
        info(27, 52, 18, 18) { listOf(gui("refining.carbon_slot")) }
        info(6, 6, 18, 18) { listOf(gui("refining.hydrogen_input.0"), gui("refining.hydrogen_input.1")) }
        info(27, 6, 18, 18) { listOf(Component.translatable("item.foundation.atmospheric_valve")) }
        info(152, 6, 18, 18) { listOf(gui("refining.methane_output")) }
    }
    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        graphics.text(title, 47, 5)
        graphics.text(playerInventoryTitle, 8, inventoryLabelY)
        status(graphics, planetStatus(machine.synthesizingStatus()), 72, 75)
    }
}

class ElectrolyzerScreen(menu: MachineMenu<WaterElectrolyzer>, inventory: Inventory, title: Component) :
    ProcessingScreen<WaterElectrolyzer>(menu, inventory, title, "gas_liquefier") {
    init {
        fluidGauge(7, 28, 16, 38, machine.waterTank)
        fluidGauge(132, 28, 16, 38, machine.oxygenTank)
        fluidGauge(153, 28, 16, 38, machine.hydrogenTank)
        batteryInfo(34, 50)
        energyGauge(42, 17, 176, 38, 28, 16, 208, 0)
        disableButton(39, 28) { gui(if (machine.disabled) "refining.liquefy" else "refining.stop_liquefying") }
        info(6, 6, 18, 18) { listOf(gui("refining.water_bucket")) }
    }
    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        graphics.text(title, 30, 5)
        graphics.text(playerInventoryTitle, 8, inventoryLabelY)
        status(graphics, planetStatus(machine.electrolyzingStatus()))
    }
}

private fun legacyLines(vararg keys: String) = keys.flatMap { key -> gui("refining.$key").string.split('$').map(Component::literal) }

class TerraformerScreen(menu: MachineMenu<Terraformer>, inventory: Inventory, title: Component) :
    MachineScreen<Terraformer>(menu, inventory, title, guiTexture("terraformer"), 237) {
    private val controls = mutableListOf<Pair<Button, () -> Component>>()
    init {
        inventoryLabelY = 144
        fluidGauge(56, 18, 39, 26)
        gauge(45, 48, 176, 26, 54, 7) { machine.energy.stored.toFloat() / machine.energy.capacity }
        info(44, 47, 56, 9) { energyTooltip(machine.energy) }
        batteryInfo(25, 39)
        info(85, 132, 85, 13) { listOf(gui("refining.show_bubble")) }
    }

    override fun init() {
        super.init()
        controls.clear()
        fun button(option: Int, x: Int, y: Int, width: Int, height: Int, label: () -> Component) {
            val button = addRenderableWidget(Button.builder(label()) {
                ClientPacketDistributor.sendToServer(RefiningControl(menu.containerId, option))
            }.bounds(leftPos + x, topPos + y, width, height).build())
            controls += button to label
        }
        button(0, 98, 85, 72, 20) { gui(if (machine.treesDisabled) "button.enable" else "button.disable").append(" ").append(gui("refining.trees")) }
        button(1, 98, 109, 72, 20) { gui(if (machine.grassDisabled) "button.enable" else "button.disable").append(" ").append(gui("refining.grass")) }
        addRenderableWidget(GcCheckbox(leftPos + 85, topPos + 132, gui("refining.bubble_visible"), selected = { machine.bubbleVisible }) {
            ClientPacketDistributor.sendToServer(RefiningControl(menu.containerId, 2))
        })
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        controls.forEach { (button, label) -> button.message = label() }
        super.extractRenderState(graphics, mouseX, mouseY, a)
    }

    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        graphics.centered(title, imageWidth / 2, 5)
        graphics.text(playerInventoryTitle, 8, inventoryLabelY)
        graphics.textWithWordWrap(font, machine.terraformingStatus(), 105, 24, imageWidth - 105, TEXT_COLOR, false)
    }
}
