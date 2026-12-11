package host.bisquit.foundation.oxygen.client

import host.bisquit.foundation.core.client.ClientRegistration
import host.bisquit.foundation.oxygen.OxygenFeature
import host.bisquit.foundation.oxygen.OxygenMachines
import net.neoforged.bus.api.IEventBus

object OxygenClient {
    fun register(bus: IEventBus) {
        LeakTrace.register()
        ClientRegistration.screens(bus) { event ->
            event.register(OxygenMachines.COLLECTOR_MENU.get(), ::CollectorScreen)
            event.register(OxygenMachines.PROCESSOR_MENU.get(), ::ProcessorScreen)
            event.register(OxygenMachines.STORAGE_MENU.get()) { menu, inventory, title ->
                if (menu.machine.advanced) ClusterScreen(menu, inventory, title) else StorageScreen(menu, inventory, title)
            }
            event.register(OxygenMachines.DISTRIBUTOR_MENU.get(), ::DistributorScreen)
            event.register(OxygenMachines.SEALER_MENU.get(), ::SealerScreen)
            event.register(OxygenMachines.AIR_LOCK_MENU.get(), ::AirLockScreen)
            event.register(OxygenFeature.detectorMenu.get(), ::OxygenDetectorScreen)
        }
        ClientRegistration.renderers(bus) { event ->
            event.registerBlockEntityRenderer(OxygenMachines.DISTRIBUTOR.get()) {
                BubbleRenderer(0x6EAAFF) { if (it.bubbleVisible) it.radius else 0f }
            }
            event.registerBlockEntityRenderer(OxygenMachines.COLLECTOR.get()) { CollectorAreaRenderer }
        }
    }
}
