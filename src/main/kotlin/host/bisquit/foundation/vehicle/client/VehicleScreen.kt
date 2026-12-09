package host.bisquit.foundation.vehicle.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.vehicle.VehicleMenu
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory

internal class VehicleScreen(menu: VehicleMenu, inventory: Inventory, title: Component) :
    AbstractContainerScreen<VehicleMenu>(menu, inventory, title, 176, 145 + menu.cargoSlots * 2) {
    private val texture = Foundation.id("textures/gui/buggy_${menu.cargoSlots}.png")

    override fun extractBackground(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick)
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, leftPos, topPos, 0f, 0f, 176, imageHeight, 256, 256)
        val fuel = menu.fuelAmount * 38 / menu.capacity
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, leftPos + 72, topPos + 45 - fuel, 176f, 38f - fuel, 42, fuel, 256, 256)
    }

    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        val fuel = Component.translatable("vehicle.foundation.fuel")
        graphics.text(font, fuel, 8, 5, DARK, false)
        graphics.text(font, playerInventoryTitle, 8, if (menu.cargoSlots == 0) 50 else 39, DARK, false)
        graphics.text(font, fuel.copy().append(":"), 125, 18, DARK, false)
        val percentage = menu.fuelAmount * 100 / menu.capacity
        val color = if (percentage > 80) ChatFormatting.GREEN else if (percentage > 40) ChatFormatting.GOLD else ChatFormatting.RED
        val label = Component.literal("$percentage.0% ").append(Component.translatable("vehicle.foundation.full")).withStyle(color)
        graphics.text(font, label, 117 - label.string.length / 2, 28, DARK, false)
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick)
        if (mouseX in leftPos + 71 until leftPos + 107 && mouseY in topPos + 6 until topPos + 46) {
            graphics.setComponentTooltipForNextFrame(font, listOf(Component.translatable("vehicle.foundation.fuel_tank.0"),
                Component.translatable("vehicle.foundation.fuel_tank.1")), mouseX, mouseY)
        }
    }

    private companion object {
        const val DARK = 0xFF404040.toInt()
    }
}
