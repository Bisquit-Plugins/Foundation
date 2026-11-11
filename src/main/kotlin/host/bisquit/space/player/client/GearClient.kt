package host.bisquit.space.player.client

import com.mojang.blaze3d.platform.InputConstants
import host.bisquit.space.player.OpenGearPayload
import host.bisquit.space.player.PlayerFeature
import host.bisquit.space.player.client.render.GearRenderers
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent
import net.neoforged.neoforge.client.event.ScreenEvent
import net.neoforged.neoforge.client.settings.KeyConflictContext
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent
import net.neoforged.neoforge.network.PacketDistributor
import org.lwjgl.glfw.GLFW

internal object GearClient {
    private val openKey = KeyMapping(
        "key.bisquitspace.player_gear", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM,
        GLFW.GLFW_KEY_R, "key.categories.bisquitspace",
    )

    fun register(modBus: IEventBus) {
        GearRenderers.register(modBus)
        modBus.addListener { event: RegisterKeyMappingsEvent -> event.register(openKey) }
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
            if (minecraft.player != null && minecraft.screen == null) open()
        }
    }

    private fun onInit(event: ScreenEvent.Init.Post) {
        val screen = event.screen
        if (screen is InventoryScreen || screen is GearScreen) {
            val inventory = screen as AbstractContainerScreen<*>
            event.addListener(GearTab(inventory, false))
            event.addListener(GearTab(inventory, true))
        }
    }

    fun open() = PacketDistributor.sendToServer(OpenGearPayload)
}
