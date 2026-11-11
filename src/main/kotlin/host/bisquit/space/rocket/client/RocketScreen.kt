package host.bisquit.space.rocket.client

import host.bisquit.space.BisquitSpace
import host.bisquit.space.rocket.RocketMenu
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory

/** 1.12's rocket inventory: cargo rows, the fuel gauge and its fill percentage. */
internal class RocketScreen(menu: RocketMenu, inventory: Inventory, title: Component) : AbstractContainerScreen<RocketMenu>(menu, inventory, title) {
    private val cargo = menu.rocket.cargo.containerSize
    private val texture = BisquitSpace.id("textures/gui/rocket_$cargo.png")
    private val gaugeX = if (cargo == 0) 71 else 72

    init {
        imageHeight = menu.height
    }

    override fun render(graphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        super.render(graphics, mouseX, mouseY, partialTick)
        val x = mouseX - leftPos
        val y = mouseY - topPos
        if (x in gaugeX - 1 until gaugeX + 35 && y in 6 until 46) {
            graphics.renderComponentTooltip(font, listOf(Component.translatable("gui.bisquitspace.fuel_tank.0"), Component.translatable("gui.bisquitspace.fuel_tank.1")), mouseX, mouseY)
        } else renderTooltip(graphics, mouseX, mouseY)
    }

    override fun renderBg(graphics: GuiGraphics, partialTick: Float, mouseX: Int, mouseY: Int) {
        graphics.blit(texture, leftPos, topPos, 0, 0, imageWidth, imageHeight.coerceAtMost(256))
        val rocket = menu.rocket
        val level = rocket.fuel * 38 / rocket.tier.fuelCapacity
        graphics.blit(texture, leftPos + gaugeX, topPos + 45 - level, 176, 38 - level, 42, level)
    }

    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) {
        val dark = 0x404040
        graphics.drawString(font, Component.translatable("gui.bisquitspace.fuel"), 8, 5, dark, false)
        graphics.drawString(font, title, 8, 39, dark, false)
        graphics.drawString(font, Component.translatable("gui.bisquitspace.fuel").append(":"), 125, 18, dark, false)
        val percent = menu.rocket.fuelPercent
        val color = if (percent > 80) ChatFormatting.GREEN else if (percent > 40) ChatFormatting.GOLD else ChatFormatting.DARK_RED
        val fill = Component.literal("$percent% ").append(Component.translatable("gui.bisquitspace.full")).withStyle(color)
        graphics.drawString(font, fill, 117 - fill.string.length / 2, 28, dark, false)
    }
}
