package host.bisquit.foundation.utility.client

import host.bisquit.foundation.utility.PlatformBlockEntity
import host.bisquit.foundation.utility.PlatformMovePayload
import host.bisquit.foundation.utility.UtilityMachines
import host.bisquit.foundation.utility.UtilityRegistries
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.utility.EmergencyPostBlock
import host.bisquit.foundation.utility.utilityItem
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.world.item.ItemStack
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.neoforged.neoforge.client.IItemDecorator
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.client.event.EntityRenderersEvent
import net.neoforged.neoforge.client.event.ModelEvent
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.network.PacketDistributor
import net.minecraft.server.packs.resources.ResourceManagerReloadListener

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
        bus.addListener { event: RegisterItemDecorationsEvent ->
            event.register(BuiltInRegistries.ITEM.get(Foundation.id("emergency_post")), IItemDecorator(::drawKit))
        }
        bus.addListener { event: ModelEvent.RegisterAdditional -> CryogenicRenderer.models.forEach(event::register) }
        bus.addListener { event: RegisterClientReloadListenersEvent -> event.registerReloadListener(ResourceManagerReloadListener { UtilityObj.clear() }) }
        PainterColors.register(bus)
        NeoForge.EVENT_BUS.addListener(::onTick)
        NeoForge.EVENT_BUS.addListener(CryogenicView::onRenderPlayer)
    }

    /** A prefilled emergency post shows a small emergency kit in the corner of its slot. */
    private fun drawKit(graphics: GuiGraphics, font: Font, stack: ItemStack, x: Int, y: Int): Boolean {
        if (stack.get(DataComponents.BLOCK_STATE)?.get(EmergencyPostBlock.KIT) != true) return false
        val pose = graphics.pose()
        pose.pushPose()
        pose.translate(x + 7f, y + 7f, 100f)
        pose.scale(0.5625f, 0.5625f, 1f)
        graphics.renderItem(utilityItem("emergency_kit"), 0, 0)
        pose.popPose()
        return false
    }

    private fun onTick(event: ClientTickEvent.Post) {
        val client = Minecraft.getInstance()
        val player = client.player ?: return
        val jump = client.options.keyJump.isDown
        val sneak = client.options.keyShift.isDown
        if (client.screen == null && PlatformBlockEntity.under(player) != null) {
            if (sneak && !sneakHeld) PacketDistributor.sendToServer(PlatformMovePayload(-1))
            else if (jump && !jumpHeld) PacketDistributor.sendToServer(PlatformMovePayload(1))
        }
        jumpHeld = jump
        sneakHeld = sneak
        PainterColors.tick(client)
    }
}
