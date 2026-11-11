package host.bisquit.space.gsmachine.client

import host.bisquit.space.gsmachine.*
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.EntityRenderersEvent
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent
import net.neoforged.neoforge.client.event.ModelEvent

internal object GsMachineClient {
    fun register(bus: IEventBus) {
        bus.addListener { event: ModelEvent.RegisterAdditional -> event.register(AreaRenderer.MODEL) }
        bus.addListener { event: RegisterMenuScreensEvent ->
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
            event.registerBlockEntityRenderer(GsHydroponics.FARM.get(), ::HydroponicRenderer)
            event.registerBlockEntityRenderer(GsAreas.RADIATION.get()) { AreaRenderer() }
            event.registerBlockEntityRenderer(GsAreas.SHIELD.get()) { AreaRenderer() }
            event.registerBlockEntityRenderer(GsAreas.GRAVITY.get()) { GravityBorderRenderer() }
        }
    }
}
