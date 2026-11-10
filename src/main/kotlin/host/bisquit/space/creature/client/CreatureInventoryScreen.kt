package host.bisquit.space.creature.client

import host.bisquit.space.BisquitSpace
import host.bisquit.space.creature.CreatureMenu
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory

internal class CreatureInventoryScreen(menu: CreatureMenu, inventory: Inventory, title: Component) :
    AbstractContainerScreen<CreatureMenu>(menu, inventory, title) {
    init { imageHeight = 210 }

    override fun renderBg(graphics: GuiGraphics, partialTick: Float, mouseX: Int, mouseY: Int) {
        val pet = menu.slimeling
        if (pet != null) {
            val texture = BisquitSpace.id("textures/gui/slimeling_panel2.png")
            graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, -0x1000000)
            InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, leftPos + 28, topPos + 5, leftPos + 96, topPos + 48,
                30, 0f, mouseX.toFloat(), mouseY.toFloat(), pet)
            graphics.blit(texture, leftPos, topPos, 0, 0, imageWidth, imageHeight)
            for (index in 0..2) {
                val shift = 16 - index * 8
                val text = String.format(java.util.Locale.ROOT, "%.1f%% ", (pet.color shr shift and 255) * 100f / 255f)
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
            graphics.blit(BisquitSpace.id("textures/gui/wolf_inventory.png"), leftPos, topPos, 0, 0, imageWidth, imageHeight)
            InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, leftPos + 25, topPos + 10, leftPos + 77, topPos + 74,
                30, 0f, mouseX.toFloat(), mouseY.toFloat(), wolf)
            graphics.drawCenteredString(font, title, leftPos + imageWidth / 2, topPos + 3, 0xffffff)
            graphics.drawString(font, "${kotlin.math.round(wolf.health).toInt()}/${kotlin.math.round(wolf.maxHealth).toInt()}", leftPos + 35, topPos + 20, 0xffffff, false)
            for ((index, label) in listOf("item.bisquitspace.oxygen_mask", "gui.message.thermal_status.name").withIndex()) {
                val value = Component.translatable(if (menu.slots[index].hasItem()) "gui.message.yes" else "gui.message.no")
                graphics.drawString(font, Component.translatable(label).append(": ").append(value), leftPos + 80, topPos + 20 + index * 10, 0xffffff, false)
            }
            val tank = menu.slots[2].item
            val oxygen = if (tank.isEmpty) Component.translatable("gui.message.no")
                else Component.literal(if (tank.isDamageableItem) (tank.maxDamage - tank.damageValue).toString() else "∞")
            graphics.drawString(font, Component.translatable("gui.oxygen_storage.desc.1").append(": ").append(oxygen), leftPos + 80, topPos + 40, 0xffffff, false)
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
