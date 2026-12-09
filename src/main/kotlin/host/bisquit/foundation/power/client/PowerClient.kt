package host.bisquit.foundation.power.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.power.PowerMachines
import net.minecraft.client.resources.model.geometry.QuadCollection
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.EntityRenderersEvent
import net.neoforged.neoforge.client.event.ModelEvent
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey

internal object PowerClient {
    private val objIds = listOf("modern_solar_base", "modern_solar_panels", "wind_base", "wind_blades")
        .associateWith { Foundation.id("block/power/$it") }
    val objModels = objIds.mapValues { (_, id) -> StandaloneModelKey<QuadCollection> { id.toString() } }

    fun register(bus: IEventBus) {
        bus.addListener { event: RegisterMenuScreensEvent -> PowerMachines.menus.values.forEach { event.register(it.get(), ::PowerScreen) } }
        bus.addListener { event: EntityRenderersEvent.RegisterRenderers ->
            PowerMachines.types.filterKeys { it.animated }.values.forEach { event.registerBlockEntityRenderer(it.get()) { PowerRenderer() } }
        }
        bus.addListener { event: ModelEvent.RegisterStandalone ->
            objModels.forEach { (name, key) -> event.register(key, SimpleUnbakedStandaloneModel.quadCollection(objIds.getValue(name))) }
        }
    }
}
