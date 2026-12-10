package host.bisquit.foundation.player.client.render

import host.bisquit.foundation.Foundation
import net.minecraft.client.entity.ClientAvatarEntity
import net.minecraft.client.player.AbstractClientPlayer
import net.minecraft.client.renderer.entity.player.AvatarRenderer
import net.minecraft.client.renderer.entity.state.AvatarRenderState
import net.minecraft.server.packs.resources.ResourceManagerReloadListener
import net.minecraft.world.entity.Avatar
import net.minecraft.world.entity.EquipmentSlot
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent
import net.neoforged.neoforge.client.event.EntityRenderersEvent
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent

internal object GearRenderers {
    fun register(modBus: IEventBus) {
        modBus.addListener(GearModels::register)
        modBus.addListener(::addLayers)
        modBus.addListener { event: RegisterRenderStateModifiersEvent ->
            event.registerAvatarEntityModifier(object : AvatarRenderStateModifier() {
                override fun <T> accept(avatar: T, renderState: AvatarRenderState) where T : Avatar, T : ClientAvatarEntity {
                    if (avatar is AbstractClientPlayer) {
                        val gear = GearState.of(avatar)
                        renderState.setRenderData(GearState.KEY, gear)
                        if (suitAppearance(gear.armor.getValue(EquipmentSlot.HEAD)) != null) renderState.headItem.clear()
                    }
                }
            })
        }
        modBus.addListener { event: AddClientReloadListenersEvent ->
            event.addListener(Foundation.id("gear_obj_models"), ResourceManagerReloadListener { GearObjModels.clear() })
        }
    }

    private fun addLayers(event: EntityRenderersEvent.AddLayers) {
        val models = event.entityModels
        for (skin in event.skins) {
            val renderer = event.getPlayerRenderer<AvatarRenderer<AbstractClientPlayer>>(skin) ?: continue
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
