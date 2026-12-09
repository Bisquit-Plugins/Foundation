package host.bisquit.foundation.crafting.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.crafting.SchematicPages
import host.bisquit.foundation.crafting.UnlockedSchematics
import host.bisquit.foundation.crafting.WorkbenchMenu
import host.bisquit.foundation.machine.client.blitGui
import host.bisquit.foundation.machine.client.guiTexture
import host.bisquit.foundation.machine.gui
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.network.chat.Component
import net.minecraft.util.ARGB
import net.minecraft.world.entity.player.Inventory

class WorkbenchScreen(menu: WorkbenchMenu, inventory: Inventory, title: Component) :
    AbstractContainerScreen<WorkbenchMenu>(menu, inventory, title, menu.page.width, menu.page.height) {
    private val page = menu.page
    private val texture = Foundation.id(page.texture)
    private var unlockButton: Button? = null

    init {
        titleLabelX = 7
        titleLabelY = if (page == SchematicPages.add) -22 else 7
        inventoryLabelX = page.inventoryX
        inventoryLabelY = if (page == SchematicPages.add) 56 else page.inventoryY - 11
    }

    override fun init() {
        super.init()
        val x = width / 2 - if (page.galaxySpace) 140 else 130
        val y = height / 2 - if (page.galaxySpace) 15 else 110
        button(WorkbenchMenu.PREVIOUS, gui("crafting.back"), x, y, 40)
        button(WorkbenchMenu.NEXT, gui("crafting.next"), x, y + if (page.galaxySpace) 24 else 25, 40)
        if (page == SchematicPages.add) unlockButton = button(WorkbenchMenu.UNLOCK, gui("crafting.unlock"), width / 2 - 46, height / 2 - 52, 92)
    }

    private fun button(id: Int, title: Component, x: Int, y: Int, width: Int): Button = addRenderableWidget(
        Button.builder(title) { minecraft.gameMode?.handleInventoryButtonClick(menu.containerId, id) }.bounds(x, y, width, 20).build(),
    )

    override fun extractBackground(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        super.extractBackground(graphics, mouseX, mouseY, a)
        if (page == SchematicPages.add) {
            graphics.blitGui(texture, leftPos, (height - 220) / 2, 0, 0, imageWidth, 220)
        } else graphics.blitGui(texture, leftPos, topPos, 0, page.textureY, imageWidth, imageHeight)
        if (page.galaxySpace) {
            menu.slots.forEachIndexed { index, slot ->
                if (index == 0 || page.name == "tier_2_rocket" && index == 25) {
                    graphics.blitGui(texture, leftPos + slot.x - 9, topPos + slot.y - 9, 192, 21, 34, 34)
                    if (index == 25) graphics.blitGui(texture, leftPos + slot.x - 9, topPos + slot.y - 9, 192, 56, 34, 34)
                } else graphics.blitGui(texture, leftPos + slot.x - 2, topPos + slot.y - 2, 192, 0, 20, 21)
            }
        }
        page.decoration?.let { sprite ->
            graphics.blitGui(PARTS, leftPos + sprite.x, topPos + sprite.y, sprite.u, sprite.v, sprite.width, sprite.height)
        }
    }

    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        val color = ARGB.opaque(if (page.galaxySpace) 0xFFFFFF else 0x404040)
        graphics.text(font, page.title, titleLabelX, titleLabelY, color, false)
        graphics.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, color, false)
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        unlockButton?.active = SchematicPages.forItem(menu.matrix.getItem(0))?.let { !UnlockedSchematics.of(menu.playerInventory.player).canOpen(it) } == true
        super.extractRenderState(graphics, mouseX, mouseY, a)
        val hovered = hoveredSlot
        if (page == SchematicPages.add && hovered?.container === menu.matrix && !hovered.hasItem()) {
            graphics.setComponentTooltipForNextFrame(font, (0..3).map { gui("crafting.schematic_slot.$it") }, mouseX, mouseY)
        }
    }
}

private val PARTS = guiTexture("schematics/schematic_parts")
