package host.bisquit.foundation.rocket.client

import com.mojang.blaze3d.platform.InputConstants
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.player.client.FoundationKeys
import host.bisquit.foundation.rocket.IgniteRocketPayload
import host.bisquit.foundation.rocket.OpenRocketInventoryPayload
import host.bisquit.foundation.rocket.RocketEntity
import host.bisquit.foundation.rocket.RocketFeature
import host.bisquit.foundation.rocket.SteerRocketPayload
import host.bisquit.foundation.vehicle.client.RidingContext
import net.minecraft.client.CameraType
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.client.event.EntityRenderersEvent
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent
import net.neoforged.neoforge.client.network.ClientPacketDistributor
import net.neoforged.neoforge.common.NeoForge

/**
 * Rocket controls as in 1.12: jump launches, strafe keys turn, forward and back pitch once in flight, and the
 * rocket inventory key (F) opens cargo and fuel. Riding switches to a far third-person camera.
 */
internal object RocketClient {
    private val inventoryKey = KeyMapping("key.foundation.rocket_inventory", RidingContext(RocketEntity::class.java), InputConstants.Type.KEYBOARD,
        InputConstants.KEY_F, FoundationKeys.CATEGORY)
    private val sounds = HashMap<RocketEntity, RocketSound>()
    private var riding: RocketEntity? = null
    private var cameraBefore = CameraType.FIRST_PERSON
    private var jumpWasDown = false

    fun register(bus: IEventBus) {
        bus.addListener { event: EntityRenderersEvent.RegisterRenderers -> event.registerEntityRenderer(RocketFeature.rocket.get(), ::RocketRenderer) }
        bus.addListener(RocketParticles::register)
        bus.addListener { event: RegisterMenuScreensEvent -> event.register(RocketFeature.menu.get(), ::RocketScreen) }
        bus.addListener { event: RegisterKeyMappingsEvent -> event.register(inventoryKey) }
        bus.addListener { event: RegisterGuiLayersEvent -> event.registerAboveAll(Foundation.id("rocket"), RocketHud::render) }
        NeoForge.EVENT_BUS.addListener(::onTick)
        NeoForge.EVENT_BUS.addListener { event: CalculateDetachedCameraDistanceEvent ->
            if (!AdminConfig.disableVehicleCameraChanges.get() && Minecraft.getInstance().player?.vehicle is RocketEntity) event.distance = 15f
        }
    }

    /** Client tick of every rocket in view: exhaust and engine sound. */
    fun tick(rocket: RocketEntity) {
        RocketExhaust.tick(rocket)
        if (rocket.phase >= RocketEntity.Phase.IGNITED && rocket.fuel > 0 && rocket !in sounds) {
            sounds[rocket] = RocketSound(rocket).also { Minecraft.getInstance().soundManager.play(it) }
        }
        if (rocket.phase == RocketEntity.Phase.IDLE) sounds.remove(rocket)?.let { Minecraft.getInstance().soundManager.stop(it) }
    }

    private fun onTick(event: ClientTickEvent.Post) {
        val client = Minecraft.getInstance()
        val level = client.level
        sounds.entries.removeIf { (rocket, sound) ->
            (rocket.isRemoved || rocket.level() !== level).also { gone -> if (gone) client.soundManager.stop(sound) }
        }
        val player = client.player ?: return
        val rocket = player.vehicle as? RocketEntity
        if (rocket != riding) {
            if (rocket != null) {
                if (!AdminConfig.disableVehicleCameraChanges.get()) {
                    cameraBefore = client.options.cameraType
                    client.options.cameraType = CameraType.THIRD_PERSON_BACK
                }
                showControls()
            } else if (!AdminConfig.disableVehicleCameraChanges.get()) client.options.cameraType = cameraBefore
            riding = rocket
        }
        val jumping = client.options.keyJump.isDown
        if (rocket != null && jumping && !jumpWasDown) ClientPacketDistributor.sendToServer(IgniteRocketPayload)
        jumpWasDown = jumping
        while (inventoryKey.consumeClick()) if (rocket != null) ClientPacketDistributor.sendToServer(OpenRocketInventoryPayload)
        if (rocket == null || client.gui.screen() != null) return

        val options = client.options
        var yaw = 0f
        var pitch = 0f
        if (options.keyLeft.isDown) yaw -= 1f
        if (options.keyRight.isDown) yaw += 1f
        if (rocket.launched && options.keyUp.isDown) pitch -= 0.7f
        if (rocket.launched && options.keyDown.isDown) pitch += 0.7f
        if (yaw != 0f || pitch != 0f) {
            rocket.steer(rocket.yRot + yaw, rocket.xRot + pitch)
            ClientPacketDistributor.sendToServer(SteerRocketPayload(rocket.yRot, rocket.xRot))
        }
    }

    private fun showControls() {
        val client = Minecraft.getInstance()
        val options = client.options
        fun line(keys: String, action: String) =
            client.player?.sendSystemMessage(Component.literal("$keys  - ").append(Component.translatable(action)))
        line(options.keyJump.translatedKeyMessage.string, "gui.foundation.rocket.launch")
        line("${options.keyLeft.translatedKeyMessage.string} / ${options.keyRight.translatedKeyMessage.string}", "gui.foundation.rocket.turn")
        line("${options.keyUp.translatedKeyMessage.string} / ${options.keyDown.translatedKeyMessage.string}", "gui.foundation.rocket.up_down")
        line(inventoryKey.translatedKeyMessage.string, "gui.foundation.rocket.inventory")
    }
}
