package host.bisquit.foundation.utility.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.utility.PlatformBlockEntity
import host.bisquit.foundation.utility.PlatformMovePayload
import host.bisquit.foundation.utility.UtilityMachines
import host.bisquit.foundation.utility.UtilityRegistries
import net.minecraft.client.Minecraft
import net.minecraft.server.packs.resources.ResourceManagerReloadListener
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.client.event.EntityRenderersEvent
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent
import net.neoforged.neoforge.client.network.ClientPacketDistributor
import net.neoforged.neoforge.common.NeoForge

object UtilityClient {
    private var jumpHeld = false
    private var sneakHeld = false

    fun register(bus: IEventBus) {
        bus.addListener { event: RegisterMenuScreensEvent ->
            event.register(UtilityMachines.DECONSTRUCTOR_MENU.get(), ::DeconstructorScreen)
            event.register(UtilityMachines.PAINTER_MENU.get(), ::PainterScreen)
            event.register(UtilityRegistries.CRAFTING_MENU.get(), ::MagneticCraftingScreen)
        }
        bus.addListener { event: EntityRenderersEvent.RegisterRenderers ->
            event.registerBlockEntityRenderer(UtilityRegistries.ARC_LAMP.get()) { ArcLampRenderer() }
            event.registerBlockEntityRenderer(UtilityRegistries.EMERGENCY_POST.get()) { EmergencyPostRenderer() }
            event.registerBlockEntityRenderer(UtilityRegistries.PLATFORM.get()) { PlatformRenderer() }
            event.registerBlockEntityRenderer(UtilityRegistries.CRYOGENIC_CHAMBER.get()) { CryogenicRenderer() }
        }
        bus.addListener(CryogenicRenderer.models::register)
        bus.addListener(CryogenicView::register)
        bus.addListener { event: AddClientReloadListenersEvent ->
            event.addListener(Foundation.id("utility_obj_models"), ResourceManagerReloadListener { UtilityObj.clear() })
        }
        PainterColors.register(bus)
        NeoForge.EVENT_BUS.addListener(::onTick)
    }

    private fun onTick(event: ClientTickEvent.Post) {
        val client = Minecraft.getInstance()
        val player = client.player ?: return
        val jump = client.options.keyJump.isDown
        val sneak = client.options.keyShift.isDown
        if (client.gui.screen() == null && PlatformBlockEntity.under(player) != null) {
            if (sneak && !sneakHeld) ClientPacketDistributor.sendToServer(PlatformMovePayload(-1))
            else if (jump && !jumpHeld) ClientPacketDistributor.sendToServer(PlatformMovePayload(1))
        }
        jumpHeld = jump
        sneakHeld = sneak
        PainterColors.tick(client)
    }
}
