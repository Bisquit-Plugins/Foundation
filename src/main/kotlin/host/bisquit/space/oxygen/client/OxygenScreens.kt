package host.bisquit.space.oxygen.client

import host.bisquit.space.machine.MachineMenu
import host.bisquit.space.machine.client.MachineScreen
import host.bisquit.space.machine.client.Fill
import host.bisquit.space.machine.client.guiTexture
import host.bisquit.space.machine.gui
import host.bisquit.space.oxygen.AirLockController
import host.bisquit.space.oxygen.OxygenCollector
import host.bisquit.space.oxygen.OxygenControl
import host.bisquit.space.oxygen.OxygenDistributor
import host.bisquit.space.oxygen.OxygenMachine
import host.bisquit.space.oxygen.OxygenOption
import host.bisquit.space.oxygen.OxygenProcessor
import host.bisquit.space.oxygen.OxygenSealer
import host.bisquit.space.oxygen.OxygenStorage
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory
import net.neoforged.neoforge.network.PacketDistributor

abstract class OxygenScreen<T : OxygenMachine>(menu: MachineMenu<T>, inventory: Inventory, title: Component, texture: String, height: Int = 181) :
    MachineScreen<T>(menu, inventory, title, guiTexture(texture), height) {
    init {
        inventoryLabelY = if (height == 200) 108 else 88
        fluidGauge(113, 20, 54, 7, fill = Fill.RIGHT)
        sprite(100, 19, 187, 0, 10, 10) { machine.oxygen > 0 }
        energyGauge(113, 33, 197, 0, 99, 32, 176, 0)
    }

    protected fun status(graphics: GuiGraphics, value: Component, y: Int = 50) = graphics.centered(value, imageWidth / 2, y)
}

class CollectorScreen(menu: MachineMenu<OxygenCollector>, inventory: Inventory, title: Component) :
    OxygenScreen<OxygenCollector>(menu, inventory, title, "oxygen") {
    init { batteryInfo(32, 22) }
    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) {
        super.renderLabels(graphics, mouseX, mouseY)
        status(graphics, machine.oxygenStatus())
        status(graphics, gui("oxygen.collecting").append(": ${(machine.collected * 20).toInt()}").append(gui("oxygen.per_second")), 62)
    }
}

class ProcessorScreen(menu: MachineMenu<OxygenProcessor>, inventory: Inventory, title: Component) :
    OxygenScreen<OxygenProcessor>(menu, inventory, title, if (menu.machine.decompress) "decompressor" else "compressor") {
    init {
        batteryInfo(if (machine.decompress) 32 else 47, 22)
        info(132, 65, 18, 18) {
            val key = if (machine.decompress) "oxygen.decompressor_slot" else "oxygen.compressor_slot"
            listOf(gui(key), gui("$key.1"))
        }
        if (!machine.decompress) info(16, 21, 18, 18) { listOf(gui("oxygen.supply_slot.0"), gui("oxygen.supply_slot.1")) }
    }
    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) {
        super.renderLabels(graphics, mouseX, mouseY)
        status(graphics, machine.oxygenStatus())
        status(graphics, gui(if (machine.decompress) "oxygen.max_output" else "oxygen.use").append(": ${if (machine.decompress) 2000 else 40}").append(gui("oxygen.per_second")), 62)
    }
}

class StorageScreen(menu: MachineMenu<OxygenStorage>, inventory: Inventory, title: Component) :
    MachineScreen<OxygenStorage>(menu, inventory, title, guiTexture("oxygen_storage_module")) {
    init {
        fluidGauge(52, 52, 72, 3, fill = Fill.RIGHT)
        info(16, 21, 18, 18) { listOf(gui("oxygen.supply_slot.0"), gui("oxygen.supply_slot.1")) }
    }
    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) {
        super.renderLabels(graphics, mouseX, mouseY)
        graphics.centered(Component.literal("${machine.oxygen} / ${machine.fluidTank.capacity}"), 110, 30)
        graphics.centered(gui("oxygen.max_output").append(": ${machine.fluidOutputRate * 20}").append(gui("oxygen.per_second")), 88, 64)
    }
}

class DistributorScreen(menu: MachineMenu<OxygenDistributor>, inventory: Inventory, title: Component) :
    OxygenScreen<OxygenDistributor>(menu, inventory, title, "oxygen_distributor") {
    init {
        batteryInfo(47, 22)
        info(16, 21, 18, 18) { listOf(gui("oxygen.supply_slot.0"), gui("oxygen.supply_slot.1")) }
    }

    private fun bubbleLabel() = gui("oxygen.bubble_visible").append(": ").append(Component.translatable(if (machine.bubbleVisible) "options.on" else "options.off"))

    override fun init() {
        super.init()
        addRenderableWidget(Button.builder(bubbleLabel()) { button ->
            machine.bubbleVisible = !machine.bubbleVisible
            button.message = bubbleLabel()
            PacketDistributor.sendToServer(OxygenControl(menu.containerId, OxygenOption.BUBBLE, if (machine.bubbleVisible) 1 else 0))
        }.bounds(leftPos + 75, topPos + 82, 95, 16).build())
    }
    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) {
        super.renderLabels(graphics, mouseX, mouseY)
        status(graphics, machine.status(gui("status.active"), if (machine.oxygen < 8) gui("oxygen.missing_oxygen") else null))
        status(graphics, gui("oxygen.use").append(": 160").append(gui("oxygen.per_second")), 62)
    }
}

class SealerScreen(menu: MachineMenu<OxygenSealer>, inventory: Inventory, title: Component) :
    OxygenScreen<OxygenSealer>(menu, inventory, title, "oxygen_sealer", 200) {
    init {
        batteryInfo(33, 22)
        info(9, 21, 18, 18) { listOf(gui("oxygen.supply_slot.0"), gui("oxygen.supply_slot.1")) }
        disableButton(50, 91, 76, 20) { gui(if (machine.disabled) "oxygen.enable_seal" else "oxygen.disable_seal") }
        info(55, 21, 18, 18) { listOf(gui("oxygen.thermal_slot.0"), gui("oxygen.thermal_slot.1"), gui("oxygen.thermal_slot.2")) }
    }
    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) {
        super.renderLabels(graphics, mouseX, mouseY)
        status(graphics, machine.oxygenStatus())
        status(graphics, gui("oxygen.use").append(": ${machine.oxygenUse * 20}").append(gui("oxygen.per_second")), 62)
        status(graphics, gui("oxygen.thermal_status").append(": ").append(gui(if (machine.thermal) "oxygen.on" else "oxygen.off")), 74)
    }
}

class AirLockScreen(menu: MachineMenu<AirLockController>, inventory: Inventory, title: Component) :
    MachineScreen<AirLockController>(menu, inventory, title, guiTexture("air_lock_controller"), 139) {
    override fun init() {
        super.init()
        imageWidth = 181
        leftPos = (width - imageWidth) / 2
        val editable = machine.owner.isEmpty() || machine.owner == minecraft?.player?.gameProfile?.name
        fun toggle(option: OxygenOption, key: String, x: Int, y: Int, width: Int, value: () -> Boolean, set: (Boolean) -> Unit) {
            val button = Button.builder(label(key, value())) { button ->
                val next = !value()
                set(next)
                button.message = label(key, next)
                PacketDistributor.sendToServer(OxygenControl(menu.containerId, option, if (next) 1 else 0))
            }.bounds(leftPos + x, topPos + y, width, 14).build()
            button.active = editable
            addRenderableWidget(button)
        }
        toggle(OxygenOption.REDSTONE, "redstone", 7, 18, 167, { machine.redstoneActivation }) { machine.redstoneActivation = it }
        toggle(OxygenOption.DISTANCE, "player_within", 7, 33, 106, { machine.playerDistanceActivation }) { machine.playerDistanceActivation = it }
        addRenderableWidget(Button.builder(gui("oxygen.distance.${machine.playerDistanceSelection}")) { button ->
            machine.playerDistanceSelection = (machine.playerDistanceSelection + 1) % AirLockController.DISTANCES.size
            button.message = gui("oxygen.distance.${machine.playerDistanceSelection}")
            PacketDistributor.sendToServer(OxygenControl(menu.containerId, OxygenOption.RANGE, machine.playerDistanceSelection))
        }.bounds(leftPos + 114, topPos + 33, 60, 14).build()).active = editable
        toggle(OxygenOption.NAME_MATCH, "player_name", 23, 49, 151, { machine.playerNameMatches }) { machine.playerNameMatches = it }
        val name = EditBox(font, leftPos + 30, topPos + 65, 120, 14, gui("oxygen.player_name"))
        name.setMaxLength(16)
        name.value = machine.playerToOpenFor
        name.setEditable(editable)
        name.setResponder { value -> PacketDistributor.sendToServer(OxygenControl(menu.containerId, OxygenOption.PLAYER_NAME, text = value)) }
        addRenderableWidget(name)
        toggle(OxygenOption.INVERT, "invert", 7, 81, 167, { machine.invertSelection }) { machine.invertSelection = it }
        toggle(OxygenOption.HORIZONTAL, "horizontal", 7, 97, 167, { machine.horizontalMode }) { machine.horizontalMode = it }
    }

    private fun label(key: String, selected: Boolean) = gui("oxygen.$key").append(": ").append(Component.translatable(if (selected) "options.on" else "options.off"))

    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) {
        graphics.centered(gui("oxygen.air_lock_title", machine.owner), imageWidth / 2, 6)
        graphics.centered(gui(if (machine.active) "oxygen.air_lock_closed" else "oxygen.air_lock_open"), imageWidth / 2, 122)
    }
}
