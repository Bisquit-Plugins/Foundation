package host.bisquit.foundation.creature.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.creature.CreatureMenu
import host.bisquit.foundation.survival.Protection
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory
import kotlin.math.round

internal class CreatureInventoryScreen(menu: CreatureMenu, inventory: Inventory, title: Component) :
    AbstractContainerScreen<CreatureMenu>(menu, inventory, title, 176, 210) {

    override fun extractBackground(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick)
        val wolf = menu.wolf
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, leftPos, topPos, 0f, 0f, imageWidth, imageHeight, 256, 256)
        InventoryScreen.extractEntityInInventoryFollowsMouse(graphics, leftPos + 25, topPos + 10, leftPos + 77, topPos + 74,
            30, 0f, mouseX.toFloat(), mouseY.toFloat(), wolf)
        for (slot in menu.slots.take(menu.slots.size - 36)) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, leftPos + slot.x - 1, topPos + slot.y - 1, 176f, 0f, 18, 18, 256, 256)
        }
        graphics.text(font, title, leftPos + imageWidth / 2 - "entity.astro_wolf.name".length - 5, topPos + 3, WHITE)
        graphics.text(font, "${round(wolf.health).toInt()}/${round(wolf.maxHealth).toInt()}", leftPos + 35, topPos + 20, WHITE)
        fun yesNo(yes: Boolean): Component = Component.translatable(if (yes) "gui.message.yes" else "gui.message.no")
            .withStyle(if (yes) ChatFormatting.GREEN else ChatFormatting.RED)
        val thermal = Component.translatable("gui.message.thermal_status.name").string.take(7)
        graphics.text(font, Component.translatable("item.foundation.oxygen_mask").append(": ").append(yesNo(menu.slots[0].hasItem())),
            leftPos + 80, topPos + 20, WHITE)
        graphics.text(font, Component.literal("$thermal: ").append(yesNo(menu.slots[1].hasItem())), leftPos + 80, topPos + 30, WHITE)
        val tank = menu.slots[2].item
        val oxygen = if (tank.isEmpty) Component.translatable("gui.message.no").withStyle(ChatFormatting.DARK_RED)
            else Component.literal(if (tank.isDamageableItem && !tank.`is`(Protection.INFINITE_OXYGEN)) (tank.maxDamage - tank.damageValue).toString() else "∞")
                .withStyle(ChatFormatting.GREEN)
        graphics.text(font, Component.translatable("gui.oxygen_storage.desc.1").append(": ").append(oxygen), leftPos + 80, topPos + 40, WHITE)
    }

    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {}

    private companion object {
        val TEXTURE = Foundation.id("textures/gui/wolf_inventory.png")
        const val WHITE = -1
    }
}
