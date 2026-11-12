package host.bisquit.foundation.creature.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.creature.CreatureMenu
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory
import kotlin.math.round
import java.util.Locale

internal class CreatureInventoryScreen(menu: CreatureMenu, inventory: Inventory, title: Component) :
    AbstractContainerScreen<CreatureMenu>(menu, inventory, title) {
    init { imageHeight = 210 }

    override fun renderBg(graphics: GuiGraphics, partialTick: Float, mouseX: Int, mouseY: Int) {
        val pet = menu.slimeling
        if (pet != null) {
            val texture = Foundation.id("textures/gui/slimeling_panel2.png")
            graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, -0x1000000)
            InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, leftPos + 28, topPos + 5, leftPos + 96, topPos + 48,
                30, 0f, mouseX.toFloat(), mouseY.toFloat(), pet)
            graphics.blit(texture, leftPos, topPos, 0, 0, imageWidth, imageHeight)
            for (index in 0..2) {
                val shift = 16 - index * 8
                val text = String.format(Locale.ROOT, "%.1f%% ", (pet.color shr shift and 255) * 100f / 255f)
                graphics.blit(texture, leftPos + 161, topPos + 9 + index * 13, 176 + index * 9, 0, 9, 9)
                graphics.drawString(font, text, leftPos + 161 - font.width(text), topPos + 10 + index * 13, -0x1000000 or (255 shl shift), false)
            }
            graphics.blit(texture, leftPos + 8, topPos + 8, 176, 9, 18, 18)
            graphics.blit(texture, leftPos + 8, topPos + 29, 176, 9, 18, 18)
            graphics.blit(texture, leftPos + 151, topPos + 108, 176, 27, 18, 18)
            if (pet.cargo.hasCargo) for (row in 0..2) for (column in 0..8) {
                graphics.blit(texture, leftPos + 7 + column * 18, topPos + 53 + row * 18, 176, 9, 18, 18)
            }
        } else {
            val wolf = menu.wolf ?: return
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
                else Component.literal(if (tank.isDamageableItem) (tank.maxDamage - tank.damageValue).toString() else "∞").withStyle(ChatFormatting.GREEN)
            graphics.drawString(font, Component.translatable("gui.oxygen_storage.desc.1").append(": ").append(oxygen), leftPos + 80, topPos + 40, 0xffffff)
        }
    }

    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) {}
    override fun render(graphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        super.render(graphics, mouseX, mouseY, partialTick)
        renderTooltip(graphics, mouseX, mouseY)
    }

    override fun mouseClicked(x: Double, y: Double, button: Int): Boolean {
        val pet = menu.slimeling
        if (pet != null && button == 0 && x >= leftPos + 151 && x < leftPos + 169 && y >= topPos + 108 && y < topPos + 126) {
            minecraft?.player?.closeContainer()
            minecraft?.setScreen(SlimelingScreen(pet))
            return true
        }
        return super.mouseClicked(x, y, button)
    }
}
