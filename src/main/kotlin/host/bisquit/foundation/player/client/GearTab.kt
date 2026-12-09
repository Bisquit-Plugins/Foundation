package host.bisquit.foundation.player.client

import host.bisquit.foundation.Foundation
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractButton
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.narration.NarrationElementOutput
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.client.input.InputWithModifiers
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items

internal class GearTab(private val screen: AbstractContainerScreen<*>, private val gear: Boolean) : AbstractButton(
    screen.leftPos + if (gear) 28 else 0, screen.topPos - 28, 28, 32,
    Component.translatable(if (gear) "tab.foundation.player_gear" else "tab.foundation.inventory"),
) {
    private val selected = (screen is GearScreen) == gear
    private val icon = if (gear) ItemStack(BuiltInRegistries.ITEM.getValue(Foundation.id("oxygen_mask"))) else ItemStack(Items.CRAFTING_TABLE)
    private val sprite = Identifier.withDefaultNamespace(
        "container/creative_inventory/tab_top_${if (selected) "selected" else "unselected"}_${if (gear) 2 else 1}",
    )

    init {
        active = !selected
        setTooltip(Tooltip.create(message))
    }

    override fun extractContents(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        x = screen.leftPos + if (gear) 28 else 0
        y = screen.topPos - 28
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y + if (selected) 0 else 3, 28, if (selected) 32 else 25)
        graphics.item(icon, x + 6, y + 8)
    }

    override fun onPress(input: InputWithModifiers) {
        if (gear) {
            GearClient.open()
        } else {
            val minecraft = Minecraft.getInstance()
            val player = minecraft.player ?: return
            player.closeContainer()
            minecraft.gui.setScreen(InventoryScreen(player))
        }
    }

    override fun updateWidgetNarration(output: NarrationElementOutput) = defaultButtonNarrationText(output)
}
