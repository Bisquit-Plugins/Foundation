package host.bisquit.foundation.beam.client

import host.bisquit.foundation.beam.BeamAction
import host.bisquit.foundation.beam.BeamActionPayload
import host.bisquit.foundation.beam.LaserTurret
import host.bisquit.foundation.beam.Telepad
import host.bisquit.foundation.beam.beamText
import host.bisquit.foundation.machine.MachineMenu
import host.bisquit.foundation.machine.client.GcCheckbox
import host.bisquit.foundation.machine.client.MachineScreen
import host.bisquit.foundation.machine.gui
import host.bisquit.foundation.machine.client.guiTexture
import net.minecraft.ChatFormatting
import host.bisquit.foundation.beam.TelepadStatus
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.input.KeyEvent
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory
import net.neoforged.neoforge.client.network.ClientPacketDistributor
import com.mojang.blaze3d.platform.InputConstants

internal class TelepadScreen(menu: MachineMenu<Telepad>, inventory: Inventory, title: Component) :
    MachineScreen<Telepad>(menu, inventory, title, guiTexture("short_range_telepad"), 209) {
    init {
        titleLabelY = 5
        inventoryLabelY = 115
        disableButton(122, 16, 48)
        gauge(99, 114, 176, 0, 54, 7) { machine.energy.stored.toFloat() / machine.energy.capacity }
        info(98, 113, 56, 9) { energyTooltip(machine.energy) }
        batteryInfo(152, 105)
        info(5, 20, 59, 13) { beamText("address_help").string.split('$').map(Component::literal) }
        info(5, 42, 117, 13) { beamText("destination_help").string.split('$').map(Component::literal) }
    }

    override fun init() {
        super.init()
        address(66, 16, machine.address, BeamAction.ADDRESS)
        address(122, 38, machine.targetAddress, BeamAction.TARGET_ADDRESS)
    }

    private fun address(x: Int, y: Int, initial: Int, action: BeamAction) {
        addRenderableWidget(EditBox(font, leftPos + x, topPos + y, 48, 20, beamText("address")).apply {
            setMaxLength(6)
            value = initial.takeIf { it >= 0 }?.toString() ?: ""
            setEditable(machine.canConfigure(menu.playerInventory.player))
            setResponder { typed ->
                val digits = typed.filter(Char::isDigit)
                if (digits != typed) value = digits
                else ClientPacketDistributor.sendToServer(BeamActionPayload(machine.blockPos, action, digits.ifEmpty { "-1" }))
            }
        })
    }

    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        graphics.centered(title, imageWidth / 2, 5)
        graphics.text(playerInventoryTitle, 8, inventoryLabelY)
        graphics.text(beamText("address").copy().append(":"), 7, 22)
        graphics.text(beamText("dest_address").copy().append(":"), 7, 44)
        val receiving = coloured(false)
        val sending = coloured(true)
        graphics.text(receiving, 7, 66)
        if (receiving != sending) graphics.text(sending, 7, 88)
    }

    private fun coloured(sending: Boolean): Component {
        val status = TelepadStatus.entries[if (sending) machine.targetStatus else machine.receivingStatus]
        val color = when (status) {
            TelepadStatus.VALID -> ChatFormatting.GREEN
            TelepadStatus.DISABLED, TelepadStatus.TARGET_DISABLED -> ChatFormatting.GOLD
            else -> ChatFormatting.RED
        }
        val text = if (sending && status == TelepadStatus.INVALID_ADDRESS) beamText("invalid_target_address") else machine.status(sending)
        return text.copy().withStyle(color)
    }

    override fun keyPressed(event: KeyEvent): Boolean {
        val field = focused as? EditBox
        if (field != null && event.key() != InputConstants.KEY_ESCAPE && event.key() != InputConstants.KEY_TAB) {
            field.keyPressed(event)
            return true
        }
        return super.keyPressed(event)
    }
}

internal class TurretScreen(menu: MachineMenu<LaserTurret>, inventory: Inventory, title: Component) :
    MachineScreen<LaserTurret>(menu, inventory, title, guiTexture("laser_turret"), 219) {
    private enum class Page { MAIN, PLAYERS, ENTITIES, PRIORITIES }
    private var page = Page.MAIN
    private var selected = 0
    private var entry: EditBox? = null
    private val labels = mutableListOf<Pair<Button, () -> Component>>()

    init {
        sprite(101, 106, 176, 51, 67, 9) { true }
        sprite(81, 102, 176, 33, 18, 18) { true }
        sprite(100, 107, 230, 0, 11, 8) { machine.energy.stored > 0 }
        gauge(113, 107, 176, 0, 54, 7) { machine.energy.stored.toFloat() / machine.energy.capacity }
        info(112, 106, 56, 9) { energyTooltip(machine.energy) }
        batteryInfo(82, 103)
        titleLabelY = 7
    }

    private fun send(action: BeamAction, value: String = "") = ClientPacketDistributor.sendToServer(BeamActionPayload(machine.blockPos, action, value))

    private fun button(x: Int, y: Int, width: Int, label: () -> Component, action: () -> Unit) {
        val button = addRenderableWidget(Button.builder(label()) { action() }.bounds(leftPos + x, topPos + y, width, 20).build())
        labels += button to label
    }

    private fun show(page: Page) {
        this.page = page
        selected = 0
        rebuildWidgets()
    }

    override fun init() {
        labels.clear()
        entry = null
        super.init()
        titleLabelX = (imageWidth - font.width(title)) / 2
        button(7, 100, 72, { beamText(if (machine.disabled) "enable" else "disable") }) {
            minecraft.gameMode?.handleInventoryButtonClick(menu.containerId, MachineMenu.DISABLE_BUTTON)
        }
        when (page) {
            Page.MAIN -> {
                addRenderableWidget(GcCheckbox(leftPos + 7, topPos + 26, beamText("blacklist_mode"), 0x4B4B4B,
                    { machine.blacklistMode }) { send(BeamAction.LIST_MODE) })
                addRenderableWidget(GcCheckbox(leftPos + 7, topPos + 40, beamText("target_meteors"), 0x4B4B4B,
                    { machine.targetMeteors }) { send(BeamAction.METEORS) })
                button(47, 55, 82, { beamText(if (machine.blacklistMode) "edit_blacklist" else "edit_whitelist") }) { show(Page.PLAYERS) }
                button(47, 78, 82, { beamText("edit_priority") }) { show(Page.PRIORITIES) }
            }
            Page.PLAYERS, Page.ENTITIES -> {
                entry = addRenderableWidget(EditBox(font, leftPos + 7, topPos + 29, 162, 18, beamText("add"))).apply { setMaxLength(256) }
                button(7, 51, 79, { beamText("add") }) { entry?.value?.let { send(if (page == Page.PLAYERS) BeamAction.PLAYER else BeamAction.ENTITY, it) } }
                button(90, 51, 79, { beamText("remove") }) {
                    listed(selected)?.let { send(if (page == Page.PLAYERS) BeamAction.PLAYER else BeamAction.ENTITY, it) }
                }
                button(7, 72, 162, { Component.literal(listed(selected) ?: "...") }) {
                    selected = (selected + 1) % maxOf(if (page == Page.PLAYERS) machine.players.size else machine.entities.size, 1)
                }
                button(100, 113, 69, { beamText("back") }) { show(Page.MAIN) }
                if (page == Page.PLAYERS) button(7, 113, 90, { beamText("entities") }) { show(Page.ENTITIES) }
                else button(7, 113, 90, { beamText("players") }) { show(Page.PLAYERS) }
            }
            Page.PRIORITIES -> {
                button(7, 28, 162, { beamText("priority_closest").copy().append(" ${machine.priorityClosest}") }) { send(BeamAction.CLOSEST) }
                button(7, 50, 162, { beamText("priority_health_low").copy().append(" ${machine.priorityLowestHealth}") }) { send(BeamAction.LOW_HEALTH) }
                button(7, 72, 162, { beamText("priority_health_high").copy().append(" ${machine.priorityHighestHealth}") }) { send(BeamAction.HIGH_HEALTH) }
                button(100, 113, 69, { beamText("back") }) { show(Page.MAIN) }
            }
        }
        if (page != Page.MAIN) {
            button(-100, 28, 96, { beamText("ignore_team").copy().append(if (machine.ignoreTeam) " [x]" else " [ ]") }) { send(BeamAction.TEAM) }
            button(-100, 50, 96,
                { beamText("power_side").copy().append(": ").append(beamText("side.${machine.energyInput.name.lowercase()}")) }) { send(BeamAction.POWER_SIDE) }
        }
    }

    private fun listed(index: Int) = if (page == Page.PLAYERS) machine.players.elementAtOrNull(index) else machine.entities.elementAtOrNull(index)?.toString()

    override fun keyPressed(event: KeyEvent): Boolean {
        val field = focused as? EditBox
        if (field != null && event.key() != InputConstants.KEY_ESCAPE && event.key() != InputConstants.KEY_TAB) {
            field.keyPressed(event)
            return true
        }
        return super.keyPressed(event)
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        labels.forEach { (button, label) -> button.message = label() }
        super.extractRenderState(graphics, mouseX, mouseY, a)
    }

    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        super.extractLabels(graphics, mouseX, mouseY)
        graphics.centered(gui("status").append(": ").append(beamText(when {
            machine.disabled -> "disabled"
            machine.energy.stored <= LaserTurret.SHOT_COST -> "no_energy"
            machine.targetId >= 0 -> "active"
            else -> "idle"
        })), 88, 18)
    }
}
