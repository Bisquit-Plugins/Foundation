package host.bisquit.foundation.player.client

import host.bisquit.foundation.Foundation
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.AbstractButton
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.narration.NarrationElementOutput
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items

internal class GearTab(private val screen: AbstractContainerScreen<*>, private val gear: Boolean) : AbstractButton(
    screen.guiLeft + if (gear) 28 else 0, screen.guiTop - 28, 28, 32,
    Component.translatable(if (gear) "tab.foundation.player_gear" else "tab.foundation.inventory"),
) {
    private val selected = (screen is GearScreen) == gear
    private val icon = if (gear) ItemStack(BuiltInRegistries.ITEM.get(Foundation.id("oxygen_mask"))) else ItemStack(Items.CRAFTING_TABLE)
    private val sprite = ResourceLocation.withDefaultNamespace(
        "container/creative_inventory/tab_top_${if (selected) "selected" else "unselected"}_${if (gear) 2 else 1}",
    )

    init {
        active = !selected
        tooltip = Tooltip.create(message)
    }

    override fun renderWidget(graphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        x = screen.guiLeft + if (gear) 28 else 0
        y = screen.guiTop - 28
        graphics.blitSprite(sprite, x, y + if (selected) 0 else 3, 28, if (selected) 32 else 25)
        graphics.renderItem(icon, x + 6, y + 8)
    }

    override fun onPress() {
        if (gear) {
            GearClient.open()
        } else {
            val minecraft = Minecraft.getInstance()
            val player = minecraft.player ?: return
            player.closeContainer()
            minecraft.setScreen(InventoryScreen(player))
        }
    }

    override fun updateWidgetNarration(output: NarrationElementOutput) = defaultButtonNarrationText(output)
}
