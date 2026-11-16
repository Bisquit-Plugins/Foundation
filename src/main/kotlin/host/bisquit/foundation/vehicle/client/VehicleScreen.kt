package host.bisquit.foundation.vehicle.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.vehicle.VehicleMenu
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory

internal class VehicleScreen(menu: VehicleMenu, inventory: Inventory, title: Component) : AbstractContainerScreen<VehicleMenu>(menu, inventory, title) {
    private val texture = Foundation.id("textures/gui/buggy_${menu.cargoSlots}.png")

    init { imageHeight = 145 + menu.cargoSlots * 2 }

    override fun renderBg(graphics: GuiGraphics, partialTick: Float, mouseX: Int, mouseY: Int) {
        graphics.blit(texture, leftPos, topPos, 0, 0, 176, imageHeight)
        val fuel = menu.fuelAmount * 38 / menu.capacity
        graphics.blit(texture, leftPos + 72, topPos + 45 - fuel, 176, 38 - fuel, 42, fuel)
    }

    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) {
        val fuel = Component.translatable("vehicle.foundation.fuel")
        graphics.drawString(font, fuel, 8, 5, 4210752, false)
        graphics.drawString(font, playerInventoryTitle, 8, if (menu.cargoSlots == 0) 50 else 39, 4210752, false)
        graphics.drawString(font, fuel.copy().append(":"), 125, 18, 4210752, false)
        val percentage = menu.fuelAmount * 100 / menu.capacity
        val color = if (percentage > 80) ChatFormatting.GREEN else if (percentage > 40) ChatFormatting.GOLD else ChatFormatting.RED
        val label = Component.literal("$percentage.0% ").append(Component.translatable("vehicle.foundation.full")).withStyle(color)
        graphics.drawString(font, label, 117 - label.string.length / 2, 28, 4210752, false)
    }

    override fun render(graphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        super.render(graphics, mouseX, mouseY, partialTick)
        renderTooltip(graphics, mouseX, mouseY)
        if (mouseX in leftPos + 71 until leftPos + 107 && mouseY in topPos + 6 until topPos + 46) {
            graphics.renderComponentTooltip(font, listOf(Component.translatable("vehicle.foundation.fuel_tank.0"),
                Component.translatable("vehicle.foundation.fuel_tank.1")), mouseX, mouseY)
        }
    }
}
