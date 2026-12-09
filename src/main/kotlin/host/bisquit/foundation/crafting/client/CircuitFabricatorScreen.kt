package host.bisquit.foundation.crafting.client

import host.bisquit.foundation.crafting.CircuitFabricatorBlockEntity
import host.bisquit.foundation.machine.MachineMenu
import host.bisquit.foundation.machine.client.MachineScreen
import host.bisquit.foundation.machine.client.blitGui
import host.bisquit.foundation.machine.client.guiTexture
import host.bisquit.foundation.machine.gui
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory

class CircuitFabricatorScreen(menu: MachineMenu<CircuitFabricatorBlockEntity>, inventory: Inventory, title: Component) :
    MachineScreen<CircuitFabricatorBlockEntity>(menu, inventory, title, guiTexture("circuit_fabricator"), if (menu.machine.advanced) 195 else 192) {
    init {
        titleLabelX = 10
        inventoryLabelY = if (machine.advanced) 115 else 99
        batteryInfo(6, 69)
        info(87, 19, 53, 12) { listOf(gui("progress").append(": ${machine.progress * 100 / machine.processTime}%")) }
        if (machine.advanced) {
            info(16, 92, 56, 9) { energyTooltip(machine.energy) }
            info(176, 17, 18, 81) { listOf(gui("crafting.upgrades")) }
        } else {
            energyGauge(18, 89, 176, 0, 4, 88, 176, 7)
        }
    }

    /** The advanced fabricator draws GalaxySpace's modern GUI over the basic background. */
    override fun extractBackground(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        super.extractBackground(graphics, mouseX, mouseY, a)
        if (!machine.advanced) {
            val texture = guiTexture("circuit_fabricator")
            graphics.blitGui(texture, leftPos + 5, topPos + 68, 176, 47, 18, 18)
            graphics.blitGui(texture, leftPos + 17, topPos + 88, 176, 65, 56, 9)
            val energy = (54f * machine.energy.stored / machine.energy.capacity).toInt()
            if (energy > 0) graphics.blitGui(texture, leftPos + 18, topPos + 89, 176, 0, energy, 7)
            val progress = machine.progress * 51 / machine.processTime
            if (progress > 0) graphics.blitGui(texture, leftPos + 88, topPos + 20, 176, 17 + machine.progress % 9 / 3 * 10, progress, 10)
            return
        }
        val texture = guiTexture("modern_gui")
        fun blit(x: Int, y: Int, u: Int, v: Int, width: Int, height: Int) = graphics.blitGui(texture, leftPos + x, topPos + y, u, v, width, height)
        fun stretch(x: Int, y: Int, width: Int, height: Int, u: Int, v: Int, sourceWidth: Int, sourceHeight: Int) =
            graphics.blit(RenderPipelines.GUI_TEXTURED, texture, leftPos + x, topPos + y, u.toFloat(), v.toFloat(), width, height, sourceWidth,
                sourceHeight, 256, 256)
        blit(0, 0, 0, 188, 176, 12)
        stretch(0, 12, 176, 87, 0, 12, 176, 12)
        blit(0, 98, 0, 231, 176, 13)
        blit(0, 110, 0, 175, 176, 12)
        stretch(0, 122, 176, 80, 0, 12, 176, 12)
        blit(0, 195, 0, 48, 176, 13)
        blit(175, 12, 0, 120, 26, 6)
        stretch(175, 18, 26, 80, 0, 126, 26, 12)
        blit(175, 96, 0, 141, 26, 7)
        menu.slots.forEachIndexed { index, slot -> blit(slot.x - 1, slot.y - 1, if (index in 7..10) 84 else if (index == 0) 21 else 0, 62, 18, 18) }
        blit(85, 22, 184, 47, 58, 9)
        graphics.blitGui(OVERLAY, leftPos + 30, topPos + 22, 0, 0, 131, 61)
        val progress = machine.progress * 52 / machine.processTime
        if (progress > 0) graphics.blitGui(OVERLAY, leftPos + 86, topPos + 23, 192, 1 + machine.progress % 9 / 3 * 10, progress, 7)
        blit(5, 92, 180, 56, 9, 8)
        blit(16, 92, 180, 47, 56, 9)
        if (machine.energy.stored > 0) {
            blit(4, 92, 180, 7, 11, 10)
            blit(17, 93, 180, 0, (54f * machine.energy.stored / machine.energy.capacity).toInt(), 7)
        }
    }

    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        val color = if (machine.advanced) 0xFFFFFF else TEXT_COLOR
        graphics.text(title, if (machine.advanced) 88 - font.width(title) / 2 else titleLabelX, if (machine.advanced) 5 else 6, color)
        graphics.text(playerInventoryTitle, if (machine.advanced) 15 else 8, if (machine.advanced) 110 else inventoryLabelY, color)
        val active = if (machine.advanced && machine.energy.stored < machine.powerUsage) gui("status.missing_power_short").withStyle(ChatFormatting.GOLD)
        else gui(if (machine.progress > 0) "status.running" else "status.idle")
            .withStyle(if (machine.progress > 0) ChatFormatting.GREEN else ChatFormatting.GOLD)
        val y = if (machine.advanced) 90 else 80
        graphics.centered(gui("status").append(":"), 115, y, color)
        graphics.centered(machine.status(active, short = true), 115, y + 10)
    }
}

private val OVERLAY = guiTexture("circuit_fabricator_gs")
