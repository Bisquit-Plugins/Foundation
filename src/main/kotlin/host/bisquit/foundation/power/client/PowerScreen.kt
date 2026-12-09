package host.bisquit.foundation.power.client

import host.bisquit.foundation.energy.formatEnergy
import host.bisquit.foundation.machine.MachineMenu
import host.bisquit.foundation.machine.client.Fill
import host.bisquit.foundation.machine.client.MachineScreen
import host.bisquit.foundation.machine.client.blitGui
import net.minecraft.client.renderer.RenderPipelines
import host.bisquit.foundation.machine.client.guiTexture
import host.bisquit.foundation.power.PowerBlockEntity
import host.bisquit.foundation.power.PowerKind
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory
import kotlin.math.roundToInt

internal class PowerScreen(menu: MachineMenu<PowerBlockEntity>, inventory: Inventory, title: Component) :
    MachineScreen<PowerBlockEntity>(menu, inventory, title, texture(menu.machine.kind), menu.machine.kind.screenHeight) {
    private val kind = machine.kind
    private val modern = kind == PowerKind.MODERN_SOLAR || kind.wind || kind.collector
    private val color = if (modern) 0xFFFFFF else TEXT_COLOR
    private val energyX = if (kind.wind) 55 else 83
    private val energyY = if (kind.wind) 25 else 24
    private val panels = kind == PowerKind.PANEL_CONTROLLER
    private val sunVisible get() = if (panels) machine.generateWatts > 0 else machine.solarStrength > 0

    init {
        if (!kind.collector) {
            if (modern) {
                info(energyX + 10, energyY, 56, 9) { machine.energy?.let(::energyTooltip).orEmpty() }
            } else energyGauge(97, 25, 187, 0, 83, 24, 176, 0)
            batteryInfo(152, if (kind == PowerKind.ARRAY_CONTROLLER) 91 else if (kind.wind) 84 else if (panels) 83 + EXTRA else 83)
            if (panels) {
                menuButton(7, 81 + EXTRA, 70, 20, PowerBlockEntity.SHOW_AREA_BUTTON) { text(if (machine.showArea) "button.hide_area" else "button.show_area") }
                disableButton(79, 81 + EXTRA, 70)
            } else disableButton(52, if (kind == PowerKind.ARRAY_CONTROLLER) 93 else 81, 72)
        }
        when {
            kind.wind -> {
                sprite(15, 19, 180, 175, 22, 22) { true }
                sprite(15, 19, 202, 175, 22, 22) { machine.windBoost >= 0.1f }
                info(15, 19, 22, 22) { listOf(text(if (machine.windBoost > 0) "status.wind" else "status.nowind").append(": ${machine.windBoost}")) }
                info(151, 21, 18, 18) { listOf(text("rotor_slot.0"), text("rotor_slot.1")) }
            }
            kind == PowerKind.GEOTHERMAL -> gauge(33, 21, 176, 10, 46, 16, Fill.UP) { machine.generateWatts / 199f }
            else -> {
                sprite(if (modern) 51 else 48, 21, if (modern) 203 else 176, if (modern) 201 else 10, 16, 16) { sunVisible }
                if (panels) info(47, 20, 22, 22) {
                    listOf(text("message.attached_panels", machine.connected, machine.solarStrength), text("message.panel_range"))
                } else info(47, 20, 22, 22) {
                    val total = if (kind == PowerKind.ARRAY_CONTROLLER) machine.connected else if (kind.collector) 1 else 9
                    listOf(if (machine.solarStrength == 0) text("status.blockedfully") else text("status.sun_visible")
                        .append(": ${if (total == 0) 0f else (machine.solarStrength * 1000f / total).roundToInt() / 10f}%"))
                }
            }
        }
    }

    override fun init() {
        super.init()
        titleLabelX = (imageWidth - font.width(title)) / 2
        titleLabelY = if (modern) 5 else 7
        inventoryLabelX = if (modern) 15 else 8
        inventoryLabelY = if (modern) 116 else imageHeight - 94
    }

    override fun extractBackground(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        if (panels) {
            super.extractBackground(graphics, mouseX, mouseY, a)
            val texture = texture(kind)
            graphics.blitGui(texture, leftPos, topPos + SPLIT, 0, 46, imageWidth, EXTRA)
            graphics.blitGui(texture, leftPos, topPos + SPLIT + EXTRA, 0, SPLIT, imageWidth, imageHeight - SPLIT - EXTRA)
            return
        }
        if (!modern) {
            super.extractBackground(graphics, mouseX, mouseY, a)
            return
        }
        val texture = texture(kind)
        fun piece(x: Int, y: Int, u: Int, v: Int, width: Int, height: Int, color: Int = -1) =
            graphics.blit(RenderPipelines.GUI_TEXTURED, texture, leftPos + x, topPos + y, u.toFloat(), v.toFloat(), width, height, 256, 256, color)
        fun stretch(y: Int, height: Int) = graphics.blit(RenderPipelines.GUI_TEXTURED, texture, leftPos, topPos + y, 0f, 12f, 176, height, 176, 12, 256, 256)
        piece(0, 0, 0, if (kind == PowerKind.MODERN_SOLAR) 149 else 0, 176, 12)
        stretch(12, 93)
        piece(0, 104, 0, 231, 176, 13)
        piece(0, 116, 0, 175, 176, 12)
        stretch(128, 80)
        piece(0, 201, 0, 48, 176, 13)
        for ((index, slot) in menu.slots.withIndex()) piece(slot.x - 1, slot.y - 1, if (index == 0 && !kind.collector) 21 else 0, 62, 18, 18)
        if (!kind.collector) {
            piece(energyX, energyY, 180, 56, 9, 8)
            piece(energyX + 11, energyY, 180, 47, 56, 9)
            val energy = machine.energy
            if (energy != null && energy.stored > 0) {
                piece(energyX - 1, energyY, 180, 7, 11, 10)
                piece(energyX + 12, energyY + 1, 180, 0, (54f * energy.stored / energy.capacity).toInt(), 7)
            }
        }
        if (kind.wind) {
            piece(15, 19, 180, 175, 22, 22)
            piece(15, 19, 202, 175, 22, 22, if (machine.windBoost < 0.1f) 0xFF000000.toInt() else -1)
        } else {
            piece(48, 18, 180, 198, 22, 22)
            if (sunVisible) piece(51, 21, 203, 201, 16, 16)
        }
    }

    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        graphics.text(title, titleLabelX, titleLabelY, color)
        graphics.text(playerInventoryTitle, inventoryLabelX, inventoryLabelY, color)
        val lines = listOf(46, 57, 68, 79)
        graphics.centered(text("message.generating").append(": ").append(
            if (machine.generateWatts > 0) Component.literal("${formatEnergy(machine.generating)}/t") else text("status.not_generating")), 88, lines[0], color)
        graphics.centered(text("message.status").append(": ").append(status()), 88, lines[1], color)
        if (kind == PowerKind.GEOTHERMAL) {
            if (!machine.validSpout && !machine.disabled) graphics.centered(text("status.invalid_spout_2").withStyle(ChatFormatting.RED), 88, lines[2])
        } else {
            val boost = if (kind.wind) machine.windBoost else machine.boost
            graphics.centered(text("message.environment").append(": ${((boost - 1) * 1000).roundToInt() / 10f}%"), 88, lines[2], color)
        }
        if (kind == PowerKind.ARRAY_CONTROLLER) graphics.centered(text("message.connected_solar_controller", machine.connected), 88, lines[3], color)
        if (panels) graphics.centered(text("message.attached_panels", machine.connected, machine.solarStrength), 88, lines[3], color)
    }

    private fun status(): Component {
        val key = when {
            machine.disabled -> "disabled"
            kind == PowerKind.GEOTHERMAL && !machine.validSpout -> "invalid_spout_1"
            kind.wind && machine.windBoost <= 0 -> "nowind"
            !kind.wind && kind != PowerKind.GEOTHERMAL && !machine.daytime -> "blockedfully"
            !kind.wind && kind != PowerKind.GEOTHERMAL && machine.raining -> "raining"
            kind == PowerKind.PANEL_CONTROLLER && machine.connected == 0 -> "no_panels"
            kind != PowerKind.GEOTHERMAL && !kind.wind && kind != PowerKind.PANEL_CONTROLLER && machine.solarStrength == 0 -> "blockedfully"
            kind.animated && !kind.wind && machine.solarStrength < 9 -> "blockedpartial"
            machine.generateWatts > 0 || kind.collector && machine.solarStrength > 0 -> "collectingenergy"
            else -> "unknown"
        }
        return text("status.$key").withStyle(when (key) {
            "disabled", "unknown" -> ChatFormatting.GOLD
            "collectingenergy" -> ChatFormatting.DARK_GREEN
            else -> ChatFormatting.DARK_RED
        })
    }

    companion object {
        /** The panel controller's classic background is stretched by [EXTRA] rows of plain body inserted at [SPLIT], below every overlay. */
        private const val SPLIT = 80
        private const val EXTRA = 11
        private fun text(key: String, vararg args: Int) = Component.translatable("gui.foundation.power.$key", *args.toTypedArray())
        private fun texture(kind: PowerKind) = guiTexture(when {
            kind == PowerKind.GEOTHERMAL -> "geothermal"
            kind == PowerKind.ARRAY_CONTROLLER -> "solar_array_controller"
            kind == PowerKind.MODERN_SOLAR || kind.wind || kind.collector -> "modern_gui"
            else -> "solar"
        })
    }
}
