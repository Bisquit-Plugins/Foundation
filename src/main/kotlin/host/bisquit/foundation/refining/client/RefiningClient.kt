package host.bisquit.foundation.refining.client

import host.bisquit.foundation.core.client.ClientRegistration
import host.bisquit.foundation.oxygen.client.BubbleRenderer
import host.bisquit.foundation.refining.RefiningMachines
import net.neoforged.bus.api.IEventBus

object RefiningClient {
    fun register(bus: IEventBus) {
        ClientRegistration.screens(bus) { event ->
            event.register(RefiningMachines.REFINERY_MENU.get(), ::RefineryScreen)
            event.register(RefiningMachines.LOADER_MENU.get(), ::FuelLoaderScreen)
            event.register(RefiningMachines.LIQUEFIER_MENU.get(), ::LiquefierScreen)
            event.register(RefiningMachines.SYNTHESIZER_MENU.get(), ::SynthesizerScreen)
            event.register(RefiningMachines.ELECTROLYZER_MENU.get(), ::ElectrolyzerScreen)
            event.register(RefiningMachines.TERRAFORMER_MENU.get(), ::TerraformerScreen)
        }
        ClientRegistration.renderers(bus) { event ->
            event.registerBlockEntityRenderer(RefiningMachines.TERRAFORMER.get()) {
                BubbleRenderer(0x6EFF8C) { if (it.bubbleVisible) it.radius else 0f }
            }
        }
    }
}
