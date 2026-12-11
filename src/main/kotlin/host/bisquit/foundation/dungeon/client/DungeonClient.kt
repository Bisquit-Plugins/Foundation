package host.bisquit.foundation.dungeon.client

import host.bisquit.foundation.core.client.ClientRegistration
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.dungeon.DungeonFeature
import net.minecraft.client.model.geom.ModelLayerLocation
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.EntityRenderersEvent

object DungeonClient {
    val CHEST = ModelLayerLocation(Foundation.id("dungeon_treasure_chest"), "main")
    val LARGE_CHEST = ModelLayerLocation(Foundation.id("dungeon_treasure_chest"), "large")

    fun register(bus: IEventBus) {
        bus.addListener { event: EntityRenderersEvent.RegisterLayerDefinitions ->
            event.registerLayerDefinition(CHEST) { TreasureChestModel.layer(false) }
            event.registerLayerDefinition(LARGE_CHEST) { TreasureChestModel.layer(true) }
        }
        ClientRegistration.renderers(bus) { event ->
            event.registerBlockEntityRenderer(DungeonFeature.CHEST.get(), ::TreasureChestRenderer)
        }
    }
}
