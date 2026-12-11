package host.bisquit.foundation.crafting.client

import host.bisquit.foundation.core.client.ClientRegistration
import host.bisquit.foundation.crafting.CraftingFeature
import host.bisquit.foundation.crafting.Fabricators
import net.neoforged.bus.api.IEventBus

internal object CraftingClient {
    fun register(modBus: IEventBus) {
        ClientRegistration.screens(modBus) { event ->
            event.register(Fabricators.BASIC_MENU.get(), ::CircuitFabricatorScreen)
            event.register(Fabricators.ADVANCED_MENU.get(), ::CircuitFabricatorScreen)
            event.register(CraftingFeature.workbenchMenu.get(), ::WorkbenchScreen)
        }
    }
}
