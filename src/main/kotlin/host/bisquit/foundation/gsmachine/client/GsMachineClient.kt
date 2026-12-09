package host.bisquit.foundation.gsmachine.client

import host.bisquit.foundation.gsmachine.*
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.EntityRenderersEvent
import net.neoforged.neoforge.client.event.ModelEvent
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent

internal object GsMachineClient {
    fun register(bus: IEventBus) {
        bus.addListener { event: ModelEvent.RegisterStandalone -> event.register(AreaRenderer.MODEL, AreaRenderer.UNBAKED) }
        bus.addListener { event: RegisterMenuScreensEvent ->
            event.register(GsFluidMachines.FUEL_MENU.get(), ::FluidGeneratorScreen)
            event.register(GsFluidMachines.GAS_MENU.get(), ::FluidGeneratorScreen)
            event.register(GsFluidMachines.COLLECTOR_MENU.get(), ::GasCollectorScreen)
            event.register(GsFluidMachines.BURNER_MENU.get(), ::GasBurnerScreen)
            event.register(GsFluidMachines.EXTRACTOR_MENU.get(), ::LiquidExtractorScreen)
            event.register(GsFluidMachines.SEPARATOR_MENU.get(), ::LiquidSeparatorScreen)
            event.register(GsProcessing.ASSEMBLER_MENU.get(), ::AssemblyScreen)
            event.register(GsProcessing.ROCKET_MENU.get(), ::AssemblyScreen)
            event.register(GsProcessing.RECYCLER_MENU.get(), ::RecyclerScreen)
            event.register(GsUtility.STORAGE_MENU.get(), ::ModernStorageScreen)
            event.register(GsAreas.GRAVITY_MENU.get(), ::AreaScreen)
            event.register(GsAreas.RADIATION_MENU.get(), ::AreaScreen)
            event.register(GsAreas.SHIELD_MENU.get(), ::AreaScreen)
            event.register(GsHydroponics.MENU.get(), ::HydroponicScreen)
            event.register(GsModification.MENU.get(), ::ModificationScreen)
        }
        bus.addListener { event: EntityRenderersEvent.RegisterRenderers ->
            event.registerBlockEntityRenderer(GsFluidMachines.COLLECTOR.get()) { GsGasEffects<GasCollectorBlockEntity>() }
            event.registerBlockEntityRenderer(GsFluidMachines.BURNER.get()) { GsGasEffects<GasBurnerBlockEntity>() }
            event.registerBlockEntityRenderer(GsHydroponics.FARM.get(), ::HydroponicRenderer)
            event.registerBlockEntityRenderer(GsAreas.RADIATION.get()) { AreaRenderer() }
            event.registerBlockEntityRenderer(GsAreas.SHIELD.get()) { AreaRenderer() }
            event.registerBlockEntityRenderer(GsAreas.GRAVITY.get()) { GravityBorderRenderer() }
        }
    }
}
