package host.bisquit.foundation.utility.client

import host.bisquit.foundation.machine.MachineMenu
import host.bisquit.foundation.machine.client.MachineScreen
import host.bisquit.foundation.machine.client.blitGui
import host.bisquit.foundation.machine.client.guiTexture
import host.bisquit.foundation.machine.gui
import host.bisquit.foundation.utility.DeconstructorBlockEntity
import host.bisquit.foundation.utility.MagneticCraftingMenu
import host.bisquit.foundation.utility.PainterBlockEntity
import host.bisquit.foundation.utility.PainterButtonPayload
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.network.chat.Component
import net.minecraft.util.ARGB
import net.minecraft.world.entity.player.Inventory
import net.neoforged.neoforge.client.network.ClientPacketDistributor

class DeconstructorScreen(menu: MachineMenu<DeconstructorBlockEntity>, inventory: Inventory, title: Component) :
    MachineScreen<DeconstructorBlockEntity>(menu, inventory, title, guiTexture("deconstructor"), height = 199) {
    init {
        energyGauge(18, 96, 176, 30, 4, 95, 176, 37)
        batteryInfo(55, 75)
        gauge(53, 36, 176, 13, 54, 17) { machine.progress.toFloat() / DeconstructorBlockEntity.PROCESS_TIME }
        sprite(77, 28, 176, 0, 15, 13) { machine.progress > DeconstructorBlockEntity.PROCESS_TIME / 2 }
        info(53, 28, 52, 25) { listOf(gui("progress").append(": ${machine.progress * 100 / DeconstructorBlockEntity.PROCESS_TIME}%")) }
        titleLabelX = 10
        inventoryLabelY = imageHeight - 93
    }
    override fun extractLabels(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        super.extractLabels(graphics, mouseX, mouseY)
        val status = gui(if (machine.progress > 0) "status.running" else "status.idle")
            .withStyle(if (machine.progress > 0) ChatFormatting.GREEN else ChatFormatting.GOLD)
        graphics.centered(gui("status").append(": ").append(status), 120, 75)
    }
}

class PainterScreen(menu: MachineMenu<PainterBlockEntity>, inventory: Inventory, title: Component) :
    MachineScreen<PainterBlockEntity>(menu, inventory, title, guiTexture("painter"), height = 186) {
    init { titleLabelX = 39; inventoryLabelY = imageHeight - 94 }
    override fun init() {
        super.init()
        fun button(index: Int, x: Int, y: Int, key: String) {
            addRenderableWidget(Button.builder(gui(key)) { ClientPacketDistributor.sendToServer(PainterButtonPayload(index)) }
                .bounds(leftPos + x, topPos + y, 76, 20).build())
        }
        button(0, 92, 45, "paint.apply")
        button(1, 8, 45, "paint.mix")
        button(2, 8, 67, "paint.reset")
    }
    override fun extractBackground(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        super.extractBackground(graphics, mouseX, mouseY, a)
        graphics.fill(leftPos + 79, topPos + 24, leftPos + 97, topPos + 42, ARGB.opaque(machine.color))
    }
}

class MagneticCraftingScreen(menu: MagneticCraftingMenu, inventory: Inventory, title: Component) :
    AbstractContainerScreen<MagneticCraftingMenu>(menu, inventory, title) {
    init { titleLabelX = 28; inventoryLabelY = imageHeight - 94 }
    override fun extractBackground(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        super.extractBackground(graphics, mouseX, mouseY, a)
        graphics.blitGui(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight)
        graphics.item(menu.table.shownMemory, leftPos + 124, topPos + 59)
    }
    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, a: Float) {
        super.extractRenderState(graphics, mouseX, mouseY, a)
        if (mouseX - leftPos in 123..140 && mouseY - topPos in 59..76) graphics.setTooltipForNextFrame(font,
            gui(if (menu.table.remembers) "crafting.memory" else "crafting.no_memory"), mouseX, mouseY)
    }
}

private val TEXTURE = guiTexture("crafting_table")
