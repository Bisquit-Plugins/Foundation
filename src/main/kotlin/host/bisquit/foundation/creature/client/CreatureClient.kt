package host.bisquit.foundation.creature.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.client.ClientRegistration
import host.bisquit.foundation.creature.CreatureFeature
import net.minecraft.client.model.geom.ModelLayerLocation
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.EntityRenderersEvent

internal object CreatureClient {
    val ALIEN = ModelLayerLocation(Foundation.id("alien_villager"), "main")
    val WOLF = ModelLayerLocation(Foundation.id("astro_wolf"), "main")
    val WOLF_BABY = ModelLayerLocation(Foundation.id("astro_wolf"), "baby")
    val WOLF_GEAR = ModelLayerLocation(Foundation.id("astro_wolf"), "gear")

    fun register(bus: IEventBus) {
        bus.addListener { event: EntityRenderersEvent.RegisterLayerDefinitions ->
            event.registerLayerDefinition(ALIEN, AlienVillagerModel::layer)
            event.registerLayerDefinition(WOLF, AstroWolfModel::layer)
            event.registerLayerDefinition(WOLF_BABY, AstroWolfModel::babyLayer)
            event.registerLayerDefinition(WOLF_GEAR, AstroWolfGearModel::layer)
        }
        ClientRegistration.renderers(bus) { event ->
            event.registerEntityRenderer(CreatureFeature.alienVillager.get(), ::AlienVillagerRenderer)
            event.registerEntityRenderer(CreatureFeature.astroWolf.get(), ::AstroWolfRenderer)
        }
        ClientRegistration.screens(bus) { event ->
            event.register(CreatureFeature.wolfMenu.get(), ::CreatureInventoryScreen)
        }
    }
}
