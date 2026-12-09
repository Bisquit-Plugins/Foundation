package host.bisquit.foundation.oxygen.client

import host.bisquit.foundation.machine.MachineMenu
import host.bisquit.foundation.machine.client.GcCheckbox
import host.bisquit.foundation.machine.client.MachineScreen
import host.bisquit.foundation.machine.client.Fill
import host.bisquit.foundation.machine.client.blitGui
import host.bisquit.foundation.machine.client.guiTexture
import host.bisquit.foundation.machine.gui
import host.bisquit.foundation.oxygen.AirLockController
import host.bisquit.foundation.oxygen.OxygenCollector
import host.bisquit.foundation.oxygen.OxygenControl
import host.bisquit.foundation.oxygen.OxygenDistributor
import host.bisquit.foundation.oxygen.OxygenMachine
import host.bisquit.foundation.oxygen.OxygenOption
import host.bisquit.foundation.oxygen.OxygenProcessor
import host.bisquit.foundation.oxygen.OxygenSealer
import host.bisquit.foundation.oxygen.OxygenStorage
import host.bisquit.foundation.gsmachine.client.GsScreen
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory
import net.neoforged.neoforge.client.network.ClientPacketDistributor

abstract class OxygenScreen<T : OxygenMachine>(menu: MachineMenu<T>, inventory: Inventory, title: Component, texture: String, height: Int = 181) :
    MachineScreen<T>(menu, inventory, title, guiTexture(texture), height) {
    init {
        titleLabelY = 5
        inventoryLabelY = if (height == 200) 108 else 88
        fluidGauge(113, 20, 54, 7, fill = Fill.RIGHT)
        sprite(100, 19, 187, 0, 10, 10) { machine.oxygen > 0 }
        energyGauge(113, 33, 197, 0, 99, 32, 176, 0)
    }

    /** Status positions account for the texture's 5-pixel vertical offset. */
    protected fun status(graphics: GuiGraphicsExtractor, value: Component, y: Int = 45) = graphics.centered(value, imageWidth / 2, y)

    /** The "In:" or "Out:" labels left of the oxygen and energy bars. */
    protected fun GuiGraphicsExtractor.barLabels(oxygen: String = "in", oxygenY: Int = 21, energyY: Int = 33) {
        for ((key, y) in listOf(oxygen to oxygenY, "in" to energyY)) {
            val label = gui("oxygen.$key").append(":")
            text(label, 99 - font.width(label), y)
        }
    }

    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        super.extractLabels(graphics, mouseX, mouseY)
        graphics.barLabels()
    }
}

class CollectorScreen(menu: MachineMenu<OxygenCollector>, inventory: Inventory, title: Component) :
    OxygenScreen<OxygenCollector>(menu, inventory, title, "oxygen") {
    init { batteryInfo(32, 22) }

    override fun init() {
        super.init()
        addRenderableWidget(GcCheckbox(leftPos + 85, topPos + 82, gui("oxygen.area_visible"), selected = { machine.areaVisible }) {
            machine.areaVisible = !machine.areaVisible
            ClientPacketDistributor.sendToServer(OxygenControl(menu.containerId, OxygenOption.AREA, if (machine.areaVisible) 1 else 0))
        })
    }

    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        graphics.text(title, titleLabelX, titleLabelY)
        graphics.text(playerInventoryTitle, inventoryLabelX, inventoryLabelY)
        graphics.barLabels("out", 20, 32)
        status(graphics, gui("status").append(": ").append(machine.oxygenStatus()))
        status(graphics, gui("oxygen.collecting").append(": ${(machine.collected * 20).toInt()}").append(gui("oxygen.per_second")), 55)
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
    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        super.extractLabels(graphics, mouseX, mouseY)
        status(graphics, gui("status").append(": ").append(machine.oxygenStatus()))
        status(graphics, gui(if (machine.decompress) "oxygen.max_output" else "oxygen.use").append(": ${if (machine.decompress) 2000 else 40}")
            .append(gui("oxygen.per_second")), 55)
    }
}

class StorageScreen(menu: MachineMenu<OxygenStorage>, inventory: Inventory, title: Component) :
    MachineScreen<OxygenStorage>(menu, inventory, title, guiTexture("oxygen_storage_module")) {
    init {
        fluidGauge(52, 52, 72, 3, fill = Fill.RIGHT)
        info(16, 21, 18, 18) { listOf(gui("oxygen.supply_slot.0"), gui("oxygen.supply_slot.1")) }
    }
    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        super.extractLabels(graphics, mouseX, mouseY)
        graphics.centered(Component.literal("${machine.oxygen} ").append(gui("of")), 87, 30)
        graphics.centered(Component.literal("${machine.fluidTank.capacity}"), 87, 40)
        graphics.centered(gui("oxygen.max_output").append(": ${machine.fluidOutputRate * 20}").append(gui("oxygen.per_second")), 87, 60)
    }
}

class DistributorScreen(menu: MachineMenu<OxygenDistributor>, inventory: Inventory, title: Component) :
    OxygenScreen<OxygenDistributor>(menu, inventory, title, "oxygen_distributor") {
    init {
        batteryInfo(47, 22)
        info(16, 21, 18, 18) { listOf(gui("oxygen.supply_slot.0"), gui("oxygen.supply_slot.1")) }
    }

    override fun init() {
        super.init()
        addRenderableWidget(GcCheckbox(leftPos + 85, topPos + 82, gui("oxygen.bubble_visible"), selected = { machine.bubbleVisible }) {
            machine.bubbleVisible = !machine.bubbleVisible
            ClientPacketDistributor.sendToServer(OxygenControl(menu.containerId, OxygenOption.BUBBLE, if (machine.bubbleVisible) 1 else 0))
        })
    }
    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        super.extractLabels(graphics, mouseX, mouseY)
        status(graphics, gui("status").append(": ").append(machine.status(gui("status.active"),
            if (machine.oxygen < 8) gui("oxygen.missing_oxygen") else null)))
        status(graphics, gui("oxygen.use").append(": 160").append(gui("oxygen.per_second")), 55)
    }
}

class SealerScreen(menu: MachineMenu<OxygenSealer>, inventory: Inventory, title: Component) :
    OxygenScreen<OxygenSealer>(menu, inventory, title, "oxygen_sealer", 200) {
    init {
        batteryInfo(33, 22)
        info(9, 21, 18, 18) { listOf(gui("oxygen.supply_slot.0"), gui("oxygen.supply_slot.1")) }
        disableButton(50, 86, 76, 20) { gui(if (machine.disabled) "oxygen.enable_seal" else "oxygen.disable_seal") }
        info(55, 21, 18, 18) { listOf(gui("oxygen.thermal_slot.0"), gui("oxygen.thermal_slot.1"), gui("oxygen.thermal_slot.2")) }
    }
    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        super.extractLabels(graphics, mouseX, mouseY)
        val color = when {
            machine.ventBlocked -> ChatFormatting.DARK_RED
            machine.disabled -> ChatFormatting.GOLD
            machine.energy.stored < machine.energyUsage -> if (machine.energy.stored == 0) ChatFormatting.DARK_RED else ChatFormatting.GOLD
            machine.oxygen < machine.oxygenUse -> ChatFormatting.DARK_RED
            machine.checking -> ChatFormatting.GOLD
            machine.sealed -> ChatFormatting.DARK_GREEN
            machine.cooldown > 0 && machine.roomSize == 0 -> ChatFormatting.GOLD
            else -> ChatFormatting.DARK_RED
        }
        status(graphics, gui("status").append(": ").append(machine.oxygenStatus().copy().withStyle(color)))
        status(graphics, gui("oxygen.use").append(": ${machine.oxygenUse * 20}").append(gui("oxygen.per_second")), 55)
        status(graphics, gui("oxygen.thermal_status").append(": ").append(gui(if (machine.thermal) "oxygen.on" else "oxygen.off")), 65)
        status(graphics, if (machine.sealed) gui("oxygen.room_size", machine.roomSize) else gui("oxygen.room_size_none"), 75)
    }
}

class AirLockScreen(menu: MachineMenu<AirLockController>, inventory: Inventory, title: Component) :
    MachineScreen<AirLockController>(menu, inventory, title, guiTexture("air_lock_controller"), 139) {
    init { sprite(11, 51, 181, 0, 7, 9) { true } }

    /** The panel is five pixels wider than the 176 machine screens share. */
    override fun init() {
        super.init()
        leftPos = (width - WIDTH) / 2
        val editable = machine.owner.isEmpty() || machine.owner == minecraft.player?.plainTextName
        fun toggle(option: OxygenOption, key: String, x: Int, y: Int, value: () -> Boolean, set: (Boolean) -> Unit) {
            val label = gui("oxygen.$key").append(if (option == OxygenOption.DISTANCE || option == OxygenOption.NAME_MATCH) ": " else "")
            addRenderableWidget(GcCheckbox(leftPos + x, topPos + y, label, selected = value) {
                val next = !value()
                set(next)
                ClientPacketDistributor.sendToServer(OxygenControl(menu.containerId, option, if (next) 1 else 0))
            }).active = editable
        }
        toggle(OxygenOption.REDSTONE, "redstone", 7, 18, { machine.redstoneActivation }) { machine.redstoneActivation = it }
        toggle(OxygenOption.DISTANCE, "player_within", 7, 33, { machine.playerDistanceActivation }) { machine.playerDistanceActivation = it }
        addRenderableWidget(Button.builder(gui("oxygen.distance.${machine.playerDistanceSelection}")) { button ->
            machine.playerDistanceSelection = (machine.playerDistanceSelection + 1) % AirLockController.DISTANCES.size
            button.message = gui("oxygen.distance.${machine.playerDistanceSelection}")
            ClientPacketDistributor.sendToServer(OxygenControl(menu.containerId, OxygenOption.RANGE, machine.playerDistanceSelection))
        }.bounds(leftPos + 99, topPos + 32, 60, 13).build()).active = editable
        toggle(OxygenOption.NAME_MATCH, "player_name", 23, 49, { machine.playerNameMatches }) { machine.playerNameMatches = it }
        val name = EditBox(font, leftPos + 30, topPos + 64, 110, 15, gui("oxygen.player_name"))
        name.setMaxLength(16)
        name.value = machine.playerToOpenFor
        name.setEditable(editable)
        name.setResponder { value -> ClientPacketDistributor.sendToServer(OxygenControl(menu.containerId, OxygenOption.PLAYER_NAME, text = value)) }
        addRenderableWidget(name)
        toggle(OxygenOption.INVERT, "invert", 7, 80, { machine.invertSelection }) { machine.invertSelection = it }
    }

    override fun extractBackground(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        super.extractBackground(graphics, mouseX, mouseY, a)
        graphics.blitGui(guiTexture("air_lock_controller"), leftPos + imageWidth, topPos, imageWidth, 0, WIDTH - imageWidth, imageHeight)
    }

    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        graphics.centered(gui("oxygen.air_lock_title", machine.owner), WIDTH / 2, 4)
        graphics.centered(gui("status").append(":"), WIDTH / 2, 114)
        graphics.centered(gui(if (machine.active) "oxygen.air_lock_closed" else "oxygen.air_lock_open")
            .withStyle(if (machine.active) ChatFormatting.RED else ChatFormatting.GREEN), WIDTH / 2, 124)
    }

    private companion object {
        const val WIDTH = 181
    }
}

/** The GalaxySpace oxygen storage cluster keeps that mod's own GUI style. */
class ClusterScreen(menu: MachineMenu<OxygenStorage>, inventory: Inventory, title: Component) :
    GsScreen<OxygenStorage>(menu, inventory, title, 166) {
    init {
        sprite(52, 52, 180, 226, 72, 5) { true }
        gauge(53, 53, 180, 222, 72, 3) { machine.oxygen.toFloat() / machine.fluidTank.capacity }
        info(16, 21, 18, 18) { listOf(gui("oxygen.supply_slot.0"), gui("oxygen.supply_slot.1")) }
    }

    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        super.extractLabels(graphics, mouseX, mouseY)
        graphics.centered(Component.literal("${machine.oxygen} ").append(gui("of")).withStyle(ChatFormatting.YELLOW), 87, 30, 0xFFFFFF)
        graphics.centered(Component.literal("${machine.fluidTank.capacity}"), 87, 40, 0xFFFFFF)
        graphics.centered(gui("oxygen.max_output").append(": ${machine.fluidOutputRate * 20}").append(gui("oxygen.per_second")), 87, 60, 0xFFFFFF)
    }
}
