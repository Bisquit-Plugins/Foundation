package host.bisquit.foundation.gadget.client

import host.bisquit.foundation.core.client.ClientRegistration
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.gadget.GadgetFeature
import host.bisquit.foundation.gadget.Schematics
import net.minecraft.client.Minecraft
import net.minecraft.client.model.geom.ModelLayerLocation
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.client.event.EntityRenderersEvent
import net.neoforged.neoforge.client.event.ModelEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent

internal object GadgetClient {
    val FLAG = ModelLayerLocation(Foundation.id("flag"), "main")
    val METEOR = ModelLayerLocation(Foundation.id("meteor_chunk"), "main")

    fun register(bus: IEventBus) {
        bus.addListener { event: EntityRenderersEvent.RegisterLayerDefinitions ->
            event.registerLayerDefinition(FLAG, GadgetModels::flag)
            event.registerLayerDefinition(METEOR, GadgetModels::meteor)
        }
        ClientRegistration.renderers(bus) { event ->
            event.registerEntityRenderer(GadgetFeature.flag.get(), ::FlagRenderer)
            event.registerEntityRenderer(GadgetFeature.hangingSchematic.get(), ::SchematicRenderer)
            event.registerEntityRenderer(GadgetFeature.meteorChunk.get(), ::MeteorChunkRenderer)
            event.registerEntityRenderer(GadgetFeature.grapple.get(), ::GrappleRenderer)
            event.registerEntityRenderer(GadgetFeature.smallAsteroid.get(), ::SmallAsteroidRenderer)
        }
        bus.addListener { event: ModelEvent.RegisterStandalone ->
            event.register(GrappleRenderer.GRAPPLE_MODEL, GrappleRenderer.GRAPPLE_UNBAKED)
        }
        NeoForge.EVENT_BUS.addListener { _: ClientTickEvent.Post -> FlagTextures.prune(Minecraft.getInstance().level) }
        NeoForge.EVENT_BUS.addListener { event: ItemTooltipEvent ->
            val id = BuiltInRegistries.ITEM.getKey(event.itemStack.item)
            if (id.namespace == Foundation.ID && id.path in Schematics.items) {
                event.toolTip += Component.translatable("tooltip.foundation.${id.path}")
            }
        }
    }
}
