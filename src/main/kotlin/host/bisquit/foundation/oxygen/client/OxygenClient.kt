package host.bisquit.foundation.oxygen.client

import host.bisquit.foundation.oxygen.OxygenFeature
import host.bisquit.foundation.oxygen.OxygenMachines
import host.bisquit.foundation.oxygen.oxygenBlock
import net.minecraft.client.renderer.ItemBlockRenderTypes
import net.minecraft.client.renderer.RenderType
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent
import net.neoforged.neoforge.client.event.EntityRenderersEvent
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent

object OxygenClient {
    fun register(bus: IEventBus) {
        LeakTrace.register()
        bus.addListener { event: RegisterMenuScreensEvent ->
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
        bus.addListener { event: EntityRenderersEvent.RegisterRenderers ->
            event.registerBlockEntityRenderer(OxygenMachines.DISTRIBUTOR.get()) {
                BubbleRenderer(0x6EAAFF) { if (it.bubbleVisible) it.radius else 0f }
            }
            event.registerBlockEntityRenderer(OxygenMachines.COLLECTOR.get()) { CollectorAreaRenderer }
        }
        bus.addListener { event: FMLClientSetupEvent ->
            event.enqueueWork {
                listOf("unlit_torch", "unlit_torch_lit", "unlit_wall_torch", "unlit_wall_torch_lit")
                    .forEach { ItemBlockRenderTypes.setRenderLayer(oxygenBlock(it), RenderType.cutout()) }
            }
        }
    }
}
