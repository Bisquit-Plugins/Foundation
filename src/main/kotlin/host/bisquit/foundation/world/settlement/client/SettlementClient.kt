package host.bisquit.foundation.world.settlement.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.world.settlement.CrashedProbeMenu
import host.bisquit.foundation.world.settlement.Settlements
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent

object SettlementClient {
    fun register(bus: IEventBus) {
        bus.addListener { event: RegisterMenuScreensEvent -> event.register(Settlements.PROBE_MENU.get(), ::ProbeScreen) }
    }
}
private val TEXTURE = Foundation.id("textures/gui/crashed_probe.png")

private class ProbeScreen(menu: CrashedProbeMenu, inventory: Inventory, title: Component) :
    AbstractContainerScreen<CrashedProbeMenu>(menu, inventory, title, 176, 133) {
    override fun init() {
        super.init()
        titleLabelX = (imageWidth - font.width(title)) / 2
        titleLabelY = 7
        inventoryLabelY = 39
    }
    override fun extractBackground(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick)
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, leftPos, topPos, 0f, 0f, imageWidth, imageHeight, 256, 256)
    }
}
