package host.bisquit.foundation.map.client

import host.bisquit.foundation.player.client.FoundationKeys
import com.mojang.blaze3d.platform.InputConstants
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.map.OpenMapPayload
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent
import net.neoforged.neoforge.client.settings.KeyConflictContext
import net.neoforged.neoforge.common.NeoForge

internal object MapClient {
    private val openKey = KeyMapping(
        "key.foundation.celestial_map", KeyConflictContext.IN_GAME, InputConstants.Type.KEYBOARD,
        InputConstants.KEY_M, FoundationKeys.CATEGORY,
    )

    fun register(modBus: IEventBus) {
        modBus.addListener { event: RegisterKeyMappingsEvent -> event.register(openKey) }
        NeoForge.EVENT_BUS.addListener { _: ClientTickEvent.Post ->
            val minecraft = Minecraft.getInstance()
            while (openKey.consumeClick()) {
                if (minecraft.player != null && minecraft.gui.screen() == null) minecraft.gui.setScreen(CelestialMapScreen(null))
            }
        }
    }

    /** Shows the travel map, or updates the one already open with the server's latest offer. */
    fun openTravel(payload: OpenMapPayload) {
        val minecraft = Minecraft.getInstance()
        val open = minecraft.gui.screen() as? CelestialMapScreen
        if (open?.travel != null) open.travel = payload else minecraft.gui.setScreen(CelestialMapScreen(payload))
    }
}
