package host.bisquit.foundation.logistics.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.logistics.AutoLaunch
import host.bisquit.foundation.logistics.ControllerSetting
import host.bisquit.foundation.logistics.ControllerSettingPayload
import host.bisquit.foundation.logistics.LaunchController
import host.bisquit.foundation.logistics.logisticsGui
import host.bisquit.foundation.machine.MachineMenu
import host.bisquit.foundation.machine.client.GcCheckbox
import host.bisquit.foundation.machine.client.MachineScreen
import host.bisquit.foundation.machine.gui
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.CycleButton
import net.minecraft.client.gui.components.EditBox
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory
import net.neoforged.neoforge.client.network.ClientPacketDistributor

/** The controller's basic frequency page and advanced scheduling page share the original texture and inventory. */
internal class LaunchControllerScreen(menu: MachineMenu<LaunchController>, inventory: Inventory, title: Component) :
    MachineScreen<LaunchController>(menu, inventory, title, Foundation.id("textures/gui/launch_controller.png"), 209) {
    private var advanced = false
    private var initializedFields = false
    private var frequency: EditBox? = null
    private var destination: EditBox? = null
    private var hideButton: Button? = null
    private var enableButton: Button? = null

    init {
        inventoryLabelY = 115
        batteryInfo(152, 105)
        gauge(99, 114, 176, 0, 54, 7) { machine.energy.stored.toFloat() / machine.energy.capacity }
        info(98, 113, 56, 9) { energyTooltip(machine.energy) }
        info(5, 20, 109, 13) { if (advanced) emptyList() else listOf(logisticsGui("controller_desc_0")) }
        info(5, 42, 87, 13) { if (advanced) emptyList() else listOf(logisticsGui("controller_desc_1")) }
        info(27, 20, 13, 13) { if (advanced) listOf(logisticsGui("controller_desc_2")) else emptyList() }
        info(52, 53, 99, 13) { if (advanced) listOf(logisticsGui("controller_desc_3")) else emptyList() }
    }

    override fun init() {
        super.init()
        frequency = null
        destination = null
        hideButton = null
        enableButton = null
        if (advanced) {
            addRenderableWidget(Button.builder(Component.literal("<")) { advanced = false; rebuildWidgets() }
                .bounds(leftPos + 5, topPos + 5, 20, 20).build())
            checkbox("remove_pad", 27, 20, { !machine.padRemovalDisabled }, ControllerSetting.REMOVE_PAD)
            checkbox("launch_when", 27, 38, { machine.schedulingEnabled }, ControllerSetting.SCHEDULING)
            val initial = AutoLaunch.entries.getOrElse(machine.launchSelection) { AutoLaunch.CARGO_IS_UNLOADED }
            addRenderableWidget(CycleButton.builder({ condition: AutoLaunch -> logisticsGui(condition.key) }, initial)
                .withValues(AutoLaunch.entries).displayOnlyValue()
                .create(leftPos + 52, topPos + 52, 99, 20, logisticsGui("launch_when")) { _, condition -> send(ControllerSetting.CONDITION,
                    condition.ordinal) }).active = owner
            return
        }
        frequency = frequencyField(66, 16, ControllerSetting.FREQUENCY, machine.frequency)
        destination = frequencyField(45, 38, ControllerSetting.DESTINATION, machine.destinationFrequency)
        enableButton = addRenderableWidget(Button.builder(gui(if (machine.disabled) "button.enable" else "button.disable")) {
            minecraft?.gameMode?.handleInventoryButtonClick(menu.containerId, MachineMenu.DISABLE_BUTTON)
        }.bounds(leftPos + 122, topPos + 16, 48, 20).build())
        hideButton = addRenderableWidget(Button.builder(hideLabel()) {
            send(ControllerSetting.HIDE_DESTINATION, if (machine.hideDestination) 0 else 1)
        }.bounds(leftPos + 95, topPos + 38, 39, 20).build())
        addRenderableWidget(Button.builder(logisticsGui("advanced")) { advanced = true; rebuildWidgets() }
            .bounds(leftPos + 48, topPos + 62, 80, 20).build())
        initializedFields = false
    }

    private fun checkbox(key: String, x: Int, y: Int, selected: () -> Boolean, setting: ControllerSetting) {
        addRenderableWidget(GcCheckbox(leftPos + x, topPos + y, logisticsGui(key), selected = selected) { send(setting,
            if (selected()) 0 else 1) }).active = owner
    }

    private fun frequencyField(x: Int, y: Int, setting: ControllerSetting, initial: Int) =
        addRenderableWidget(DigitBox(leftPos + x, topPos + y, logisticsGui(if (setting == ControllerSetting.FREQUENCY) "frequency" else "dest_frequency")).apply {
            setMaxLength(6)
            setEditable(owner)
            value = initial.takeIf { it >= 0 }?.toString().orEmpty()
            setResponder { send(setting, it.toIntOrNull() ?: -1) }
        })

    override fun containerTick() {
        super.containerTick()
        if (!initializedFields) {
            frequency?.value = machine.frequency.takeIf { it >= 0 }?.toString().orEmpty()
            destination?.value = machine.destinationFrequency.takeIf { it >= 0 }?.toString().orEmpty()
            initializedFields = true
        }
        destination?.visible = owner || !machine.hideDestination
        hideButton?.message = hideLabel()
        enableButton?.message = gui(if (machine.disabled) "button.enable" else "button.disable")
        hideButton?.active = owner
        enableButton?.active = owner
    }

    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        graphics.text(playerInventoryTitle, 8, 115)
        if (!advanced) {
            graphics.centered(title, imageWidth / 2, 5)
            graphics.text(logisticsGui("frequency"), 7, 22)
            graphics.text(logisticsGui("dest_frequency"), 7, 44)
            graphics.centered(machine.statusText(), imageWidth / 2, 86)
            graphics.mark(machine.frequencyValid, 115, 22)
            graphics.mark(machine.destinationValid, 138, 44)
        }
    }

    private fun GuiGraphicsExtractor.mark(valid: Boolean, x: Int, y: Int) =
        text(font, if (valid) "✓" else "×", x, y, if (valid) 0xFF00AA00.toInt() else 0xFFAA0000.toInt(), false)

    /** A frequency field: typed or pasted text keeps only its digits. */
    private inner class DigitBox(x: Int, y: Int, label: Component) : EditBox(font, x, y, 48, 20, label) {
        override fun insertText(input: String) = super.insertText(input.filter(Char::isDigit))
    }

    private fun hideLabel() = logisticsGui(if (machine.hideDestination) "unhide_dest" else "hide_dest")
    private val owner get() = machine.canConfigure(menu.playerInventory.player)
    private fun send(setting: ControllerSetting, value: Int) = ClientPacketDistributor.sendToServer(ControllerSettingPayload(menu.containerId, setting, value))
}
