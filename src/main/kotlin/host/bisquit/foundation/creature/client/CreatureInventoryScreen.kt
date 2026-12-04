package host.bisquit.foundation.creature.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.creature.CreatureMenu
import host.bisquit.foundation.survival.Protection
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory
import kotlin.math.round

internal class CreatureInventoryScreen(menu: CreatureMenu, inventory: Inventory, title: Component) :
    AbstractContainerScreen<CreatureMenu>(menu, inventory, title) {
    init { imageHeight = 210 }

    override fun renderBg(graphics: GuiGraphics, partialTick: Float, mouseX: Int, mouseY: Int) {
        val wolf = menu.wolf
        val texture = Foundation.id("textures/gui/wolf_inventory.png")
        graphics.blit(texture, leftPos, topPos, 0, 0, imageWidth, imageHeight)
        InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, leftPos + 25, topPos + 10, leftPos + 77, topPos + 74,
            30, 0f, mouseX.toFloat(), mouseY.toFloat(), wolf)
        for (slot in menu.slots.take(menu.slots.size - 36)) graphics.blit(texture, leftPos + slot.x - 1, topPos + slot.y - 1, 176, 0, 18, 18)
        graphics.drawString(font, title, leftPos + imageWidth / 2 - "entity.astro_wolf.name".length - 5, topPos + 3, 0xffffff)
        graphics.drawString(font, "${round(wolf.health).toInt()}/${round(wolf.maxHealth).toInt()}", leftPos + 35,
            topPos + 20, 0xffffff)
        fun yesNo(yes: Boolean): Component = Component.translatable(if (yes) "gui.message.yes" else "gui.message.no")
            .withStyle(if (yes) ChatFormatting.GREEN else ChatFormatting.RED)
        val thermal = Component.translatable("gui.message.thermal_status.name").string.take(7)
        graphics.drawString(font, Component.translatable("item.foundation.oxygen_mask").append(": ").append(yesNo(menu.slots[0].hasItem())),
            leftPos + 80, topPos + 20, 0xffffff)
        graphics.drawString(font, Component.literal("$thermal: ").append(yesNo(menu.slots[1].hasItem())), leftPos + 80, topPos + 30, 0xffffff)
        val tank = menu.slots[2].item
        val oxygen = if (tank.isEmpty) Component.translatable("gui.message.no").withStyle(ChatFormatting.DARK_RED)
            else Component.literal(if (tank.isDamageableItem && !tank.`is`(Protection.INFINITE_OXYGEN)) (tank.maxDamage - tank.damageValue).toString() else "∞").withStyle(ChatFormatting.GREEN)
            graphics.drawString(font, Component.translatable("gui.oxygen_storage.desc.1").append(": ").append(oxygen), leftPos + 80, topPos + 40, 0xffffff)
    }

    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) {}
    override fun render(graphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        super.render(graphics, mouseX, mouseY, partialTick)
        renderTooltip(graphics, mouseX, mouseY)
    }
}
