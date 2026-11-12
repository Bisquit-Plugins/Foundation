package host.bisquit.foundation.crafting.client

import host.bisquit.foundation.crafting.CraftingFeature
import host.bisquit.foundation.crafting.Fabricators
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent

internal object CraftingClient {
    fun register(modBus: IEventBus) {
        modBus.addListener { event: RegisterMenuScreensEvent ->
            event.register(Fabricators.BASIC_MENU.get(), ::CircuitFabricatorScreen)
            event.register(Fabricators.ADVANCED_MENU.get(), ::CircuitFabricatorScreen)
            event.register(CraftingFeature.workbenchMenu.get(), ::WorkbenchScreen)
        }
    }
}
