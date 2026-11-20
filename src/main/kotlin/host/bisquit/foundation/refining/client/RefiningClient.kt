package host.bisquit.foundation.refining.client

import host.bisquit.foundation.oxygen.client.BubbleRenderer
import host.bisquit.foundation.refining.RefiningMachines
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.EntityRenderersEvent
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent

object RefiningClient {
    fun register(bus: IEventBus) {
        bus.addListener { event: RegisterMenuScreensEvent ->
            event.register(RefiningMachines.REFINERY_MENU.get(), ::RefineryScreen)
            event.register(RefiningMachines.LOADER_MENU.get(), ::FuelLoaderScreen)
            event.register(RefiningMachines.LIQUEFIER_MENU.get(), ::LiquefierScreen)
            event.register(RefiningMachines.SYNTHESIZER_MENU.get(), ::SynthesizerScreen)
            event.register(RefiningMachines.ELECTROLYZER_MENU.get(), ::ElectrolyzerScreen)
            event.register(RefiningMachines.TERRAFORMER_MENU.get(), ::TerraformerScreen)
        }
        bus.addListener { event: EntityRenderersEvent.RegisterRenderers ->
            event.registerBlockEntityRenderer(RefiningMachines.TERRAFORMER.get()) {
                BubbleRenderer(0x6EFF8C) { if (it.bubbleVisible) it.radius else 0f }
            }
        }
    }
}
