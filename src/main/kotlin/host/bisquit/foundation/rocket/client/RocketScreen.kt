package host.bisquit.foundation.rocket.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.rocket.RocketEntity
import host.bisquit.foundation.rocket.RocketMenu
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory

/** 1.12's rocket inventory: cargo rows, the fuel gauge and its fill percentage. */
internal class RocketScreen(menu: RocketMenu, inventory: Inventory, title: Component) :
    AbstractContainerScreen<RocketMenu>(menu, inventory, title, 176, menu.height) {
    private val cargo = menu.rocket.cargo.containerSize
    private val texture = Foundation.id("textures/gui/rocket_$cargo.png")
    private val gaugeX = if (cargo == 0) 71 else 72

    override fun init() {
        super.init()
        if (menu.rocket.unmanned) addRenderableWidget(Button.builder(Component.translatable("gui.foundation.rocket.launch")) {
            minecraft.gameMode?.handleInventoryButtonClick(menu.containerId, 0)
        }.bounds(leftPos + 116, topPos + 26, 50, 20).build())
    }

    override fun containerTick() {
        super.containerTick()
        if (menu.rocket.unmanned && menu.launchStatus == 3 && menu.launchDelay in 1..3) onClose()
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick)
        val x = mouseX - leftPos
        val y = mouseY - topPos
        if (x in gaugeX - 1 until gaugeX + 35 && y in 6 until 46) {
            graphics.setComponentTooltipForNextFrame(font, listOf(Component.translatable("gui.foundation.fuel_tank.0"),
                Component.translatable("gui.foundation.fuel_tank.1")), mouseX, mouseY)
        }
    }

    override fun extractBackground(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick)
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, leftPos, topPos, 0f, 0f, imageWidth, imageHeight.coerceAtMost(256), 256, 256)
        val rocket = menu.rocket
        val level = rocket.fuel * 38 / rocket.tier.fuelCapacity
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, leftPos + gaugeX, topPos + 45 - level, 176f, 38f - level, 42, level, 256, 256)
    }

    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        if (menu.rocket.unmanned) {
            val lines = when {
                menu.launchDelay > 0 && menu.launchStatus == 1 -> listOf("gui.message.not_enough.name" to "Not Enough", "gui.foundation.fuel" to "Fuel")
                menu.launchDelay > 0 && menu.launchStatus == 2 -> listOf("gui.message.frequency.name" to "Frequency", "gui.message.not_set.name" to "Not Set")
                menu.launchDelay > 0 && menu.launchStatus == 3 -> listOf("gui.message.success.name" to "Success")
                menu.rocket.phase != RocketEntity.Phase.IDLE -> listOf("gui.cargorocket.status.launched.0" to "Already",
                    "gui.cargorocket.status.launched.1" to "Launched")
                else -> listOf("gui.cargorocket.status.waiting.0" to "Waiting for", "gui.cargorocket.status.waiting.1" to "ignition")
            }
            graphics.text(font, Component.translatableWithFallback("gui.message.status.name", "Status").append(":"), 8, 9, DARK, false)
            val color = if (menu.launchDelay == 0) 0xFFFFFF55 else if (menu.launchStatus == 3) 0xFF55FF55 else 0xFFFF5555
            lines.forEachIndexed { index, (key, fallback) ->
                graphics.text(font, Component.translatableWithFallback(key, fallback), 8, 18 + index * 9, color.toInt(), false)
            }
            graphics.text(font, Component.translatable("gui.foundation.fuel").append(": ${menu.rocket.fuelPercent}%"), 116, 5, DARK, false)
            return
        }
        graphics.text(font, Component.translatable("gui.foundation.fuel"), 8, 5, DARK, false)
        graphics.text(font, title, 8, 39, DARK, false)
        graphics.text(font, Component.translatable("gui.foundation.fuel").append(":"), 125, 18, DARK, false)
        val percent = menu.rocket.fuelPercent
        val color = if (percent > 80) ChatFormatting.GREEN else if (percent > 40) ChatFormatting.GOLD else ChatFormatting.DARK_RED
        val fill = Component.literal("$percent% ").append(Component.translatable("gui.foundation.full")).withStyle(color)
        graphics.text(font, fill, 117 - fill.string.length / 2, 28, DARK, false)
    }

    private companion object {
        const val DARK = 0xFF404040.toInt()
    }
}
