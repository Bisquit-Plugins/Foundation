package host.bisquit.space.power.client

import host.bisquit.space.energy.formatEnergy
import host.bisquit.space.machine.MachineMenu
import host.bisquit.space.machine.client.Fill
import host.bisquit.space.machine.client.MachineScreen
import host.bisquit.space.machine.client.guiTexture
import host.bisquit.space.power.PowerBlockEntity
import host.bisquit.space.power.PowerKind
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory
import kotlin.math.roundToInt

internal class PowerScreen(menu: MachineMenu<PowerBlockEntity>, inventory: Inventory, title: Component) :
    MachineScreen<PowerBlockEntity>(menu, inventory, title, texture(menu.machine.kind), menu.machine.kind.screenHeight) {
    private val kind = machine.kind
    private val modern = kind == PowerKind.MODERN_SOLAR || kind.wind || kind == PowerKind.PANEL_CONTROLLER || kind.collector

    init {
        if (!kind.collector) {
            if (modern) {
                gauge(95, 25, 180, 0, 54, 7) { machine.energy?.let { it.stored.toFloat() / it.capacity } ?: 0f }
                sprite(82, 24, 180, 7, 11, 10) { (machine.energy?.stored ?: 0) > 0 }
                info(94, 24, 56, 9) { machine.energy?.let(::energyTooltip).orEmpty() }
            } else energyGauge(97, 25, 187, 0, 83, 24, 176, 0)
            batteryInfo(152, if (kind == PowerKind.ARRAY_CONTROLLER) 91 else if (kind.wind) 84 else 83)
            disableButton(52, if (kind == PowerKind.ARRAY_CONTROLLER) 93 else 81, 72)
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
                sprite(if (modern) 51 else 48, 21, if (modern) 203 else 176, if (modern) 201 else 10, 16, 16) { machine.solarStrength > 0 }
                info(47, 20, 22, 22) {
                    val total = if (kind == PowerKind.ARRAY_CONTROLLER) machine.connected else if (kind.collector) 1 else 9
                    listOf(if (machine.solarStrength == 0) text("status.blockedfully") else text("status.sun_visible").append(": ${if (total == 0) 0f else (machine.solarStrength * 1000f / total).roundToInt() / 10f}%"))
                }
            }
        }
    }

    override fun init() {
        super.init()
        titleLabelX = (imageWidth - font.width(title)) / 2
        titleLabelY = 7
        inventoryLabelY = if (modern) 116 else imageHeight - 94
    }

    override fun renderBg(graphics: GuiGraphics, partialTick: Float, mouseX: Int, mouseY: Int) {
        if (!modern) {
            super.renderBg(graphics, partialTick, mouseX, mouseY)
            return
        }
        val texture = texture(kind)
        fun piece(x: Int, y: Int, u: Int, v: Int, width: Int, height: Int) = graphics.blit(texture, leftPos + x, topPos + y, u, v, width, height)
        fun stretch(y: Int, height: Int) = graphics.blit(texture, leftPos, topPos + y, 176, height, 0f, 12f, 176, 12, 256, 256)
        piece(0, 0, 0, if (kind == PowerKind.MODERN_SOLAR) 149 else 0, 176, 12)
        stretch(12, 93)
        piece(0, 104, 0, 231, 176, 13)
        piece(0, 116, 0, 175, 176, 12)
        stretch(128, 80)
        piece(0, 201, 0, 48, 176, 13)
        for ((index, slot) in menu.slots.withIndex()) piece(slot.x - 1, slot.y - 1, if (index == 0 && !kind.collector) 21 else 0, 62, 18, 18)
        if (!kind.collector) {
            piece(83, 24, 180, 56, 9, 8)
            piece(94, 24, 180, 47, 56, 9)
            val energy = machine.energy
            if (energy != null && energy.stored > 0) {
                piece(82, 24, 180, 7, 11, 10)
                piece(95, 25, 180, 0, (54f * energy.stored / energy.capacity).toInt(), 7)
            }
        }
        if (kind.wind) {
            piece(15, 19, 180, 175, 22, 22)
            if (machine.windBoost >= 0.1f) piece(15, 19, 202, 175, 22, 22)
        } else {
            piece(48, 18, 180, 198, 22, 22)
            if (machine.solarStrength > 0) piece(51, 21, 203, 201, 16, 16)
        }
    }

    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) {
        super.renderLabels(graphics, mouseX, mouseY)
        graphics.centered(text("message.generating").append(": ").append(
            if (machine.generateWatts > 0) Component.literal("${formatEnergy(machine.generating)}/t") else text("status.not_generating")), 88, 46)
        graphics.centered(text("message.status").append(": ").append(status()), 88, 57)
        if (kind == PowerKind.GEOTHERMAL) {
            if (!machine.validSpout && !machine.disabled) graphics.centered(text("status.invalid_spout_2").withStyle(ChatFormatting.RED), 88, 68)
        } else {
            val boost = if (kind.wind) machine.windBoost else machine.boost
            graphics.centered(text("message.environment").append(": ${((boost - 1) * 1000).roundToInt() / 10f}%"), 88, 68)
        }
        if (kind == PowerKind.ARRAY_CONTROLLER || kind == PowerKind.PANEL_CONTROLLER)
            graphics.centered(text("message.connected_solar_controller", machine.connected), 88, 79)
    }

    private fun status(): Component {
        val key = when {
            machine.disabled -> "disabled"
            kind == PowerKind.GEOTHERMAL && !machine.validSpout -> "invalid_spout_1"
            kind.wind && machine.windBoost <= 0 -> "nowind"
            !kind.wind && kind != PowerKind.GEOTHERMAL && !machine.daytime -> "blockedfully"
            !kind.wind && kind != PowerKind.GEOTHERMAL && machine.raining -> "raining"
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
        private fun text(key: String, vararg args: Int) = Component.translatable("gui.bisquitspace.power.$key", *args.toTypedArray())
        private fun texture(kind: PowerKind) = guiTexture(when {
            kind == PowerKind.GEOTHERMAL -> "geothermal"
            kind == PowerKind.ARRAY_CONTROLLER -> "solar_array_controller"
            kind == PowerKind.MODERN_SOLAR || kind.wind || kind == PowerKind.PANEL_CONTROLLER || kind.collector -> "modern_gui"
            else -> "solar"
        })
    }
}
