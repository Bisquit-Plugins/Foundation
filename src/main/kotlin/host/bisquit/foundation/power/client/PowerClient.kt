package host.bisquit.foundation.power.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.power.PowerMachines
import net.minecraft.client.resources.model.ModelResourceLocation
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.EntityRenderersEvent
import net.neoforged.neoforge.client.event.ModelEvent
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent

internal object PowerClient {
    val objModels = listOf("modern_solar_base", "modern_solar_panels", "wind_base", "wind_blades")
        .associateWith { ModelResourceLocation.standalone(Foundation.id("block/power/$it")) }

    fun register(bus: IEventBus) {
        bus.addListener { event: RegisterMenuScreensEvent -> PowerMachines.menus.values.forEach { event.register(it.get(), ::PowerScreen) } }
        bus.addListener { event: EntityRenderersEvent.RegisterRenderers ->
            PowerMachines.types.filterKeys { it.animated }.values.forEach { event.registerBlockEntityRenderer(it.get()) { PowerRenderer() } }
        }
        bus.addListener { event: ModelEvent.RegisterAdditional -> objModels.values.forEach(event::register) }
    }
}
