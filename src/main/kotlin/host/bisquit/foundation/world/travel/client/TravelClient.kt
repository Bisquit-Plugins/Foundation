package host.bisquit.foundation.world.travel.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.core.registry.ModSounds
import host.bisquit.foundation.world.travel.ArrivalVehicle
import host.bisquit.foundation.world.travel.CargoHold
import host.bisquit.foundation.world.travel.CargoMenu
import host.bisquit.foundation.world.travel.Lander
import host.bisquit.foundation.world.travel.LanderKey
import host.bisquit.foundation.world.travel.LanderKeysPayload
import host.bisquit.foundation.world.travel.Parachutes
import host.bisquit.foundation.world.travel.Travel
import net.minecraft.ChatFormatting
import net.minecraft.client.CameraType
import net.minecraft.client.DeltaTracker
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.renderer.entity.LivingEntityRenderer
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState
import net.minecraft.network.chat.Component
import net.minecraft.util.ARGB
import net.minecraft.util.context.ContextKey
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Inventory
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.client.event.EntityRenderersEvent
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent
import net.neoforged.neoforge.client.event.RenderLivingEvent
import net.neoforged.neoforge.client.network.ClientPacketDistributor
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent
import net.neoforged.neoforge.common.NeoForge
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Arrival on the client: the vehicles' renderers, a far third-person camera while riding one as in 1.12, the lander's
 * controls and HUD, the parachest screen and the parachute's sound. Riders of a lander sit hidden in its hull.
 */
internal object TravelClient {
    private var riding: ArrivalVehicle? = null
    private var cameraBefore = CameraType.FIRST_PERSON
    private var sentKeys = 0
    private var parachuteOpen = false
    private val inLander = ContextKey<Boolean>(Foundation.id("in_lander"))

    fun register(bus: IEventBus) {
        bus.addListener { event: EntityRenderersEvent.RegisterRenderers ->
            event.registerEntityRenderer(Travel.lander.get(), ::LanderRenderer)
            event.registerEntityRenderer(Travel.landingBalloons.get(), ::BalloonsRenderer)
            event.registerEntityRenderer(Travel.entryPod.get(), ::EntryPodRenderer)
            event.registerEntityRenderer(Travel.venusEntryPod.get(), ::EntryPodRenderer)
            event.registerEntityRenderer(Travel.parachest.get(), ::ParachestRenderer)
        }
        bus.addListener(TravelModels::register)
        bus.addListener(TravelModels::registerStandalone)
        bus.addListener { event: RegisterMenuScreensEvent -> event.register(Travel.cargoMenu.get(), ::CargoScreen) }
        bus.addListener { event: RegisterGuiLayersEvent -> event.registerAboveAll(Foundation.id("lander"), LanderHud::render) }
        bus.addListener { event: RegisterRenderStateModifiersEvent ->
            event.registerEntityModifier<LivingEntity, LivingEntityRenderState>(LivingEntityRenderer::class.java) { entity, state ->
                state.setRenderData(inLander, entity.vehicle is Lander)
            }
        }
        NeoForge.EVENT_BUS.addListener(::onTick)
        NeoForge.EVENT_BUS.addListener(RenderLivingEvent.Pre::class.java) { if (it.renderState.getRenderData(inLander) == true) it.isCanceled = true }
        NeoForge.EVENT_BUS.addListener { event: CalculateDetachedCameraDistanceEvent ->
            if (!AdminConfig.disableVehicleCameraChanges.get() && Minecraft.getInstance().player?.vehicle is ArrivalVehicle) event.distance = 15f
        }
    }

    private fun onTick(event: ClientTickEvent.Post) {
        val client = Minecraft.getInstance()
        val player = client.player ?: return
        val vehicle = player.vehicle as? ArrivalVehicle
        if (vehicle != riding) {
            if (!AdminConfig.disableVehicleCameraChanges.get()) {
                if (vehicle != null && riding == null && client.options.cameraType != CameraType.THIRD_PERSON_BACK) cameraBefore = client.options.cameraType
                if (vehicle == null) client.options.cameraType = cameraBefore
            }
            riding = vehicle
        }
        if (vehicle != null && !AdminConfig.disableVehicleCameraChanges.get()) client.options.cameraType = CameraType.THIRD_PERSON_BACK

        val keys = if (vehicle is Lander && client.gui.screen() == null) {
            val options = client.options
            listOf(
                LanderKey.FORWARD to options.keyUp, LanderKey.BACK to options.keyDown, LanderKey.LEFT to options.keyLeft,
                LanderKey.RIGHT to options.keyRight, LanderKey.JUMP to options.keyJump, LanderKey.SNEAK to options.keyShift,
            ).sumOf { (key, mapping) -> if (mapping.isDown) key.bit else 0 }
        } else 0
        if (keys != sentKeys && player.vehicle is Lander) ClientPacketDistributor.sendToServer(LanderKeysPayload(keys))
        sentKeys = keys

        val open = Parachutes.deployed(player)
        if (open && !parachuteOpen) player.playSound(ModSounds.PLAYER_PARACHUTE.get(), 0.95f + player.random.nextFloat() * 0.1f, 1f)
        parachuteOpen = open
    }
}

/** 1.12's `GuiParaChest`, for parachests and the holds of arrival vehicles. */
internal class CargoScreen(menu: CargoMenu, inventory: Inventory, title: Component) :
    AbstractContainerScreen<CargoMenu>(menu, inventory, title, 176, 146 + menu.size * 2) {
    private val texture = Foundation.id("textures/gui/chest_${menu.size - 3}.png")

    init {
        titleLabelY = 6
        inventoryLabelY = imageHeight - 103 + if (menu.size == 3) 2 else 4
    }

    override fun extractBackground(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick)
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, leftPos, topPos, 0f, 0f, imageWidth, imageHeight, 256, 256)
        val level = menu.fuelLevel * 28 / CargoHold.CAPACITY
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, leftPos + 17, topPos + (if (menu.size == 3) 40 else 42) - level + menu.size * 2,
            176f, (28 - level).toFloat(), 34, level, 256, 256)
    }
}

/**
 * 1.12's `OverlayLander`: the entry velocity, and a flashing warning to fire the engine when falling too fast to land.
 */
internal object LanderHud {
    fun render(graphics: GuiGraphicsExtractor, delta: DeltaTracker) {
        val client = Minecraft.getInstance()
        val lander = client.player?.vehicle as? Lander ?: return
        if (client.gui.hud.isHidden) return
        val font = client.font
        val width = graphics.guiWidth()
        val height = graphics.guiHeight()
        val speed = lander.deltaMovement.y
        if (speed < -Lander.CRASH_SPEED) {
            graphics.pose().pushMatrix()
            graphics.pose().scale(2f, 2f)
            val warning = Component.translatable("gui.foundation.lander.warning").withStyle(ChatFormatting.RED)
            graphics.text(font, warning, width / 4 - font.width(warning) / 2, height / 8 - 20, -1, false)
            val alpha = (200 * (sin(lander.tickCount.toFloat()) * 0.5f + 0.5f)).toInt() + 5
            val press = Component.translatable("gui.foundation.lander.warning2").append(client.options.keyJump.translatedKeyMessage)
                .append(Component.translatable("gui.foundation.lander.warning3"))
            graphics.text(font, press, width / 4 - font.width(press) / 2, height / 8, ARGB.color(alpha, alpha, alpha, alpha), false)
            graphics.pose().popMatrix()
        }
        if (speed == 0.0) return
        val text = Component.translatable("gui.foundation.lander.velocity").append(": ${(speed * 1000).roundToInt() / 100.0} ")
            .append(Component.translatable("gui.foundation.lander.velocity_unit"))
        val heat = (abs(speed) * 51).toInt().coerceIn(0, 255)
        graphics.text(font, text, width / 2 - font.width(text) / 2, height / 3, ARGB.color(255, heat, 255 - heat, 0), false)
    }
}
