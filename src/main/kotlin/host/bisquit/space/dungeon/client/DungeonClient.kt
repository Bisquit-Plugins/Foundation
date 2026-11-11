package host.bisquit.space.dungeon.client

import host.bisquit.space.BisquitSpace
import host.bisquit.space.dungeon.DungeonFeature
import net.minecraft.client.model.geom.ModelLayerLocation
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.EntityRenderersEvent

object DungeonClient {
    val CHEST = ModelLayerLocation(BisquitSpace.id("dungeon_treasure_chest"), "main")
    val LARGE_CHEST = ModelLayerLocation(BisquitSpace.id("dungeon_treasure_chest"), "large")

    fun register(bus: IEventBus) {
        bus.addListener { event: EntityRenderersEvent.RegisterLayerDefinitions ->
            event.registerLayerDefinition(CHEST) { TreasureChestModel.layer(false) }
            event.registerLayerDefinition(LARGE_CHEST) { TreasureChestModel.layer(true) }
        }
        bus.addListener { event: EntityRenderersEvent.RegisterRenderers ->
            event.registerBlockEntityRenderer(DungeonFeature.CHEST.get(), ::TreasureChestRenderer)
        }
    }
}
