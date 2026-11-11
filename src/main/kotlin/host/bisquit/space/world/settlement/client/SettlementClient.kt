package host.bisquit.space.world.settlement.client

import host.bisquit.space.BisquitSpace
import host.bisquit.space.world.settlement.CrashedProbeMenu
import host.bisquit.space.world.settlement.Settlements
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent
import net.neoforged.neoforge.client.event.EntityRenderersEvent

object SettlementClient {
    fun register(bus: IEventBus) {
        bus.addListener { event: RegisterMenuScreensEvent -> event.register(Settlements.PROBE_MENU.get(), ::ProbeScreen) }
        bus.addListener { event: EntityRenderersEvent.RegisterRenderers -> event.registerEntityRenderer(Settlements.SCHEMATIC.get(), ::SchematicRenderer) }
    }
}
private class ProbeScreen(menu: CrashedProbeMenu, inventory: Inventory, title: Component) : AbstractContainerScreen<CrashedProbeMenu>(menu, inventory, title) {
    init { imageWidth = 176; imageHeight = 133; inventoryLabelY = 39 }
    override fun renderBg(graphics: GuiGraphics, partialTick: Float, mouseX: Int, mouseY: Int) {
        graphics.blit(BisquitSpace.id("textures/gui/crashed_probe.png"), leftPos, topPos, 0, 0, imageWidth, imageHeight)
    }
    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) {
        graphics.drawString(font, title, imageWidth / 2 - font.width(title) / 2, 7, 4210752, false)
        graphics.drawString(font, playerInventoryTitle, 8, 39, 4210752, false)
    }
    override fun render(graphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        super.render(graphics, mouseX, mouseY, partialTick)
        renderTooltip(graphics, mouseX, mouseY)
    }
}
