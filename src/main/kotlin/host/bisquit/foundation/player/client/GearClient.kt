package host.bisquit.foundation.player.client

import com.mojang.blaze3d.platform.InputConstants
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.player.OpenGearPayload
import host.bisquit.foundation.player.PlayerFeature
import host.bisquit.foundation.player.client.render.GearRenderers
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent
import net.neoforged.neoforge.client.event.ScreenEvent
import net.neoforged.neoforge.client.network.ClientPacketDistributor
import net.neoforged.neoforge.client.settings.KeyConflictContext
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent

/** The Controls screen's Foundation category, shared by every feature's key mappings and registered with the gear key. */
object FoundationKeys {
    val CATEGORY = KeyMapping.Category(Foundation.id("main"))
}

internal object GearClient {
    private val openKey = KeyMapping(
        "key.foundation.player_gear", KeyConflictContext.IN_GAME, InputConstants.Type.KEYBOARD, InputConstants.KEY_R, FoundationKeys.CATEGORY,
    )

    fun register(modBus: IEventBus) {
        GearRenderers.register(modBus)
        modBus.addListener { event: RegisterKeyMappingsEvent ->
            event.registerCategory(FoundationKeys.CATEGORY)
            event.register(openKey)
        }
        modBus.addListener { event: RegisterMenuScreensEvent -> event.register(PlayerFeature.menu.get(), ::GearScreen) }
        NeoForge.EVENT_BUS.addListener(::onInit)
        NeoForge.EVENT_BUS.addListener(::onTick)
        NeoForge.EVENT_BUS.addListener { _: ClientPlayerNetworkEvent.LoggingOut -> ClientGear.clear() }
        NeoForge.EVENT_BUS.addListener { event: EntityLeaveLevelEvent ->
            if (event.level.isClientSide) ClientGear.remove(event.entity.uuid)
        }
    }

    private fun onTick(event: ClientTickEvent.Post) {
        val minecraft = Minecraft.getInstance()
        while (openKey.consumeClick()) {
            if (minecraft.player != null && minecraft.gui.screen() == null) open()
        }
    }

    private fun onInit(event: ScreenEvent.Init.Post) {
        val screen = event.screen
        if (screen !is InventoryScreen && screen !is GearScreen) return
        event.addListener(GearTab(screen, false))
        event.addListener(GearTab(screen, true))
    }

    fun open() = ClientPacketDistributor.sendToServer(OpenGearPayload)
}
