package host.bisquit.space.gadget.client

import host.bisquit.space.BisquitSpace
import host.bisquit.space.gadget.GadgetFeature
import host.bisquit.space.gadget.Schematics
import net.minecraft.client.model.geom.ModelLayerLocation
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.EntityRenderersEvent
import net.neoforged.neoforge.client.event.ModelEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent

internal object GadgetClient {
    val FLAG = ModelLayerLocation(BisquitSpace.id("flag"), "main")
    val METEOR = ModelLayerLocation(BisquitSpace.id("meteor_chunk"), "main")

    fun register(bus: IEventBus) {
        bus.addListener { event: EntityRenderersEvent.RegisterLayerDefinitions ->
            event.registerLayerDefinition(FLAG, GadgetModels::flag)
            event.registerLayerDefinition(METEOR, GadgetModels::meteor)
        }
        bus.addListener { event: EntityRenderersEvent.RegisterRenderers ->
            event.registerEntityRenderer(GadgetFeature.flag.get(), ::FlagRenderer)
            event.registerEntityRenderer(GadgetFeature.hangingSchematic.get(), ::SchematicRenderer)
            event.registerEntityRenderer(GadgetFeature.meteorChunk.get(), ::MeteorChunkRenderer)
            event.registerEntityRenderer(GadgetFeature.grapple.get(), ::GrappleRenderer)
            event.registerEntityRenderer(GadgetFeature.smallAsteroid.get(), ::SmallAsteroidRenderer)
        }
        bus.addListener { _: ModelEvent.BakingCompleted -> GrappleGeometry.clear() }
        NeoForge.EVENT_BUS.addListener { event: ItemTooltipEvent ->
            val id = BuiltInRegistries.ITEM.getKey(event.itemStack.item)
            if (id.namespace == BisquitSpace.ID && id.path in Schematics.items) {
                event.toolTip += Component.translatable("tooltip.bisquitspace.${id.path}")
            }
        }
    }
}
