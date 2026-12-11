package host.bisquit.foundation.world.settlement.client

import host.bisquit.foundation.core.client.ClientRegistration
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.world.settlement.CrashedProbeMenu
import host.bisquit.foundation.world.settlement.Settlements
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.GuiPipeline
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory
import net.neoforged.bus.api.IEventBus

object SettlementClient {
    fun register(bus: IEventBus) {
        ClientRegistration.screens(bus) { event -> event.register(Settlements.PROBE_MENU.get(), ::ProbeScreen) }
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
    override fun extractBackground(graphics: GuiGraphicsExtractor) {
        super.extractBackground(graphics)
        graphics.blit(GuiPipeline.TEXTURED, TEXTURE, leftPos, topPos, 0f, 0f, imageWidth, imageHeight, 256, 256)
    }
}
