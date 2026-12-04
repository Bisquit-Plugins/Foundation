package host.bisquit.foundation.vehicle.client

import com.mojang.blaze3d.platform.InputConstants
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.vehicle.GroundVehicle
import host.bisquit.foundation.vehicle.MarsRover
import host.bisquit.foundation.vehicle.VehicleFeature
import host.bisquit.foundation.vehicle.VehicleInput
import host.bisquit.foundation.vehicle.VehicleInputPayload
import net.minecraft.client.CameraType
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.server.packs.resources.ResourceManagerReloadListener
import net.minecraft.world.entity.Entity
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.client.event.EntityRenderersEvent
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent
import net.neoforged.neoforge.client.settings.IKeyConflictContext
import net.neoforged.neoforge.client.settings.KeyConflictContext
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.network.PacketDistributor
import org.lwjgl.glfw.GLFW

/** Active only in game while riding [vehicle], so a riding key can share a default with keys used on foot. */
internal class RidingContext(private val vehicle: Class<out Entity>) : IKeyConflictContext {
    override fun isActive() = KeyConflictContext.IN_GAME.isActive() && vehicle.isInstance(Minecraft.getInstance().player?.vehicle)
    override fun conflicts(other: IKeyConflictContext) = other === this || other === KeyConflictContext.IN_GAME
}

internal object VehicleClient {
    private val inventoryKey = KeyMapping("key.foundation.vehicle_inventory", RidingContext(GroundVehicle::class.java), InputConstants.Type.KEYSYM,
        GLFW.GLFW_KEY_F, "key.categories.foundation.vehicle")
    private var previousCamera: CameraType? = null
    private var ridingRover = false
    private var previousVehicle: GroundVehicle? = null
    /** The server keeps the last input until the driver leaves, so input is only sent when it changes. */
    private var sentInput: VehicleInput? = null

    fun register(bus: IEventBus) {
        bus.addListener { event: EntityRenderersEvent.RegisterRenderers ->
            event.registerEntityRenderer(VehicleFeature.buggy.get()) { VehicleRenderer(it, 1f) }
            event.registerEntityRenderer(VehicleFeature.rover.get()) { VehicleRenderer(it, 2.2f) }
        }
        bus.addListener { event: RegisterMenuScreensEvent ->
            event.register(VehicleFeature.buggyMenu.get(), ::VehicleScreen)
            event.register(VehicleFeature.roverMenu.get(), ::VehicleScreen)
        }
        bus.addListener { event: RegisterKeyMappingsEvent -> event.register(inventoryKey) }
        bus.addListener { event: RegisterClientReloadListenersEvent ->
            event.registerReloadListener(ResourceManagerReloadListener { VehicleObjModels.clear() })
        }
        NeoForge.EVENT_BUS.addListener(::tick)
        NeoForge.EVENT_BUS.addListener { event: CalculateDetachedCameraDistanceEvent ->
            if (!AdminConfig.disableVehicleCameraChanges.get() && event.camera.entity.vehicle is MarsRover) event.distance = 15f
        }
    }

    private fun tick(event: ClientTickEvent.Pre) {
        val client = Minecraft.getInstance()
        val vehicle = client.player?.vehicle as? GroundVehicle
        if (vehicle != null && previousVehicle !== vehicle) {
            val options = client.options
            val controls = listOf(
                options.keyLeft.translatedKeyMessage.copy().append(" / ").append(options.keyRight.translatedKeyMessage) to "turn",
                options.keyUp.translatedKeyMessage to "accelerate",
                options.keyDown.translatedKeyMessage to "decelerate",
                inventoryKey.translatedKeyMessage to "inventory",
            )
            for ((key, action) in controls) client.player?.displayClientMessage(
                key.copy().append("  - ").append(Component.translatable("vehicle.foundation.$action")), false,
            )
        }
        if (previousVehicle !== vehicle) sentInput = null
        previousVehicle = vehicle
        val rover = vehicle is MarsRover
        if (rover && !ridingRover && !AdminConfig.disableVehicleCameraChanges.get()) {
            previousCamera = client.options.cameraType
            client.options.cameraType = CameraType.THIRD_PERSON_BACK
        } else if (!rover && ridingRover) {
            if (!AdminConfig.disableVehicleCameraChanges.get()) previousCamera?.let { client.options.cameraType = it }
            previousCamera = null
        }
        ridingRover = rover
        var open = false
        while (inventoryKey.consumeClick()) open = true
        if (vehicle == null || vehicle.firstPassenger !== client.player) {
            sentInput = null
            return
        }
        val options = client.options
        val input = if (client.screen == null) VehicleInput(
            options.keyUp.isDown, options.keyDown.isDown, options.keyLeft.isDown, options.keyRight.isDown, options.keyJump.isDown,
        )
            else VehicleInput()
        val openInventory = open && client.screen == null
        if (input == sentInput && !openInventory) return
        sentInput = input
        PacketDistributor.sendToServer(VehicleInputPayload(input, openInventory))
    }
}
