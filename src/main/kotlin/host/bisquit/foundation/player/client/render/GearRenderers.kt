package host.bisquit.foundation.player.client.render

import net.minecraft.client.renderer.entity.player.PlayerRenderer
import net.minecraft.server.packs.resources.ResourceManagerReloadListener
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.EntityRenderersEvent
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent

internal object GearRenderers {
    fun register(modBus: IEventBus) {
        modBus.addListener(GearModels::register)
        modBus.addListener(::addLayers)
        modBus.addListener { event: RegisterClientReloadListenersEvent ->
            event.registerReloadListener(ResourceManagerReloadListener { GearObjModels.clear() })
        }
    }

    private fun addLayers(event: EntityRenderersEvent.AddLayers) {
        for (skin in event.skins) {
            val renderer = event.getSkin<PlayerRenderer>(skin) ?: continue
            val models = event.entityModels
            renderer.addLayer(LayerOxygenTanks(renderer, models))
            renderer.addLayer(LayerGalaxyOxygenTank(renderer, models))
            renderer.addLayer(LayerOxygenGear(renderer, models))
            renderer.addLayer(LayerOxygenMask(renderer, models))
            renderer.addLayer(LayerOxygenParachute(renderer, models))
            renderer.addLayer(LayerFrequencyModule(renderer))
            renderer.addLayer(SpaceSuitLayer(renderer, models))
            renderer.addLayer(LayerThermalPadding(renderer, models, false))
            renderer.addLayer(LayerThermalPadding(renderer, models, true))
            renderer.addLayer(LayerShield(renderer, models))
        }
    }
}
