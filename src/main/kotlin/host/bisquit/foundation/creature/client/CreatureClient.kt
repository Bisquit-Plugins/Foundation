package host.bisquit.foundation.creature.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.creature.CreatureFeature
import net.minecraft.client.model.geom.ModelLayerLocation
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.EntityRenderersEvent
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent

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
        bus.addListener { event: EntityRenderersEvent.RegisterRenderers ->
            event.registerEntityRenderer(CreatureFeature.alienVillager.get(), ::AlienVillagerRenderer)
            event.registerEntityRenderer(CreatureFeature.astroWolf.get(), ::AstroWolfRenderer)
        }
        bus.addListener { event: RegisterMenuScreensEvent ->
            event.register(CreatureFeature.wolfMenu.get(), ::CreatureInventoryScreen)
        }
    }
}
