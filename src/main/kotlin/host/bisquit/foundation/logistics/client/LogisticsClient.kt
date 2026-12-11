package host.bisquit.foundation.logistics.client

import host.bisquit.foundation.core.client.ClientRegistration
import host.bisquit.foundation.logistics.LogisticsMachines
import net.neoforged.bus.api.IEventBus

internal object LogisticsClient {
    fun register(bus: IEventBus) {
        ClientRegistration.screens(bus) { event ->
            event.register(LogisticsMachines.CONTROLLER_MENU.get(), ::LaunchControllerScreen)
            event.register(LogisticsMachines.LOADER_MENU.get(), ::CargoScreen)
            event.register(LogisticsMachines.UNLOADER_MENU.get(), ::CargoScreen)
        }
    }
}
