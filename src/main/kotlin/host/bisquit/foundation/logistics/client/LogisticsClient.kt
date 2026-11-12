package host.bisquit.foundation.logistics.client

import host.bisquit.foundation.logistics.LogisticsMachines
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent

internal object LogisticsClient {
    fun register(bus: IEventBus) {
        bus.addListener { event: RegisterMenuScreensEvent ->
            event.register(LogisticsMachines.CONTROLLER_MENU.get(), ::LaunchControllerScreen)
            event.register(LogisticsMachines.LOADER_MENU.get(), ::CargoScreen)
            event.register(LogisticsMachines.UNLOADER_MENU.get(), ::CargoScreen)
        }
    }
}
