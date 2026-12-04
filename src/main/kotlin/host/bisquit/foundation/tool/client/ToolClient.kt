package host.bisquit.foundation.tool.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.registry.ModSounds
import host.bisquit.foundation.oxygen.Breathability
import host.bisquit.foundation.oxygen.environment
import host.bisquit.foundation.player.GearSlot
import host.bisquit.foundation.player.client.gearOf
import host.bisquit.foundation.space.celestialBody
import host.bisquit.foundation.tool.ChecklistPayload
import host.bisquit.foundation.tool.DungeonTargetPayload
import host.bisquit.foundation.tool.FootprintsPayload
import host.bisquit.foundation.tool.SensorGlassesItem
import host.bisquit.foundation.tool.ToolFeature
import host.bisquit.foundation.tool.dungeonDirection
import host.bisquit.foundation.tool.soundVolume
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.client.resources.sounds.SoundInstance
import net.minecraft.client.resources.sounds.TickableSoundInstance
import net.minecraft.core.BlockPos
import net.minecraft.resources.ResourceLocation
import net.minecraft.sounds.Music
import net.minecraft.sounds.SoundSource
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.phys.Vec3
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent
import net.neoforged.neoforge.client.event.RecipesUpdatedEvent
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent
import net.neoforged.neoforge.client.event.ScreenEvent
import net.neoforged.neoforge.client.event.SelectMusicEvent
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent
import net.neoforged.neoforge.client.settings.KeyConflictContext
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent
import net.neoforged.neoforge.event.level.ChunkEvent
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import com.mojang.blaze3d.platform.InputConstants
import org.lwjgl.glfw.GLFW

internal object ToolClient {
    private val ores = mutableListOf<BlockPos>()
    private var target: DungeonTargetPayload? = null
    private var compassAngle = 0.0
    private var compassVelocity = 0.0
    internal val finderFrame get() = ((compassAngle / (Math.PI * 2) + 1.5) * 32).toInt().mod(32)
    private var tick = 0
    internal val prints = HashMap<Long, ChunkPrints>()
    private var dimension: ResourceLocation? = null
    private val sensorKey = KeyMapping(
        "key.foundation.sensor_toggle", KeyConflictContext.IN_GAME,
        InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.foundation",
    )
    private var advancedSensor = false
    private val hud = Foundation.id("textures/gui/hud.png")
    private val indicator = Foundation.id("textures/gui/indicator.png")

    fun register(modBus: IEventBus) {
        modBus.addListener { event: RegisterGuiLayersEvent -> event.registerAboveAll(Foundation.id("handheld_tools")) { graphics,
            delta -> renderHud(graphics, delta.getGameTimeDeltaPartialTick(false)) } }
        modBus.addListener(::sensorLayers)
        modBus.addListener { event: RegisterKeyMappingsEvent -> event.register(sensorKey) }
        modBus.addListener(::finderModel)
        modBus.addListener(::finderRenderer)
        NeoForge.EVENT_BUS.addListener(::selectMusic)
        NeoForge.EVENT_BUS.addListener(::playSound)
        NeoForge.EVENT_BUS.addListener(::onTick)
        NeoForge.EVENT_BUS.addListener(::renderFootprints)
        NeoForge.EVENT_BUS.addListener { _: ClientPlayerNetworkEvent.LoggingOut -> clear() }
        NeoForge.EVENT_BUS.addListener { _: RecipesUpdatedEvent -> (Minecraft.getInstance().screen as? GuideBookScreen)?.invalidate() }
        NeoForge.EVENT_BUS.addListener { event: ChunkEvent.Unload -> if (event.level.isClientSide) prints.remove(event.chunk.pos.toLong()) }
        NeoForge.EVENT_BUS.addListener { event: ScreenEvent.Opening ->
            if (ToolClientConfig.newMenu.get() && event.newScreen is TitleScreen && event.newScreen !is GalaxyMainMenu) event.newScreen = GalaxyMainMenu()
        }
        NeoForge.EVENT_BUS.addListener { event: PlayerInteractEvent.RightClickItem ->
            if (event.level.isClientSide && BuiltInRegistries.ITEM.getKey(event.itemStack.item) == Foundation.id("guide_book")) {
                Minecraft.getInstance().setScreen(GuideBookScreen())
                event.cancellationResult = InteractionResult.SUCCESS
                event.isCanceled = true
            }
        }
    }

    private fun clear() {
        ores.clear()
        target = null
        prints.clear()
        dimension = null
        compassAngle = 0.0
        compassVelocity = 0.0
    }

    fun checklist(payload: ChecklistPayload) {
        if (payload.open) Minecraft.getInstance().setScreen(ChecklistScreen(payload.state))
    }

    fun dungeon(payload: DungeonTargetPayload) { target = payload }

    fun footprints(payload: FootprintsPayload) {
        if (Minecraft.getInstance().level?.dimension()?.location() != payload.dimension) return
        if (dimension != payload.dimension) {
            prints.clear()
            dimension = payload.dimension
        }
        prints.getOrPut(payload.chunk) { ChunkPrints(payload.chunk) }.apply(payload)
    }

    private fun selectMusic(event: SelectMusicEvent) {
        val level = Minecraft.getInstance().level ?: return
        val destination = level.celestialBody?.value()?.destination ?: return
        if (level.dimension().location().namespace == Foundation.ID)
            event.music = Music(destination.music ?: ModSounds.MUSIC_SPACE, 12000, 24000, true)
    }

    /** Muffles positional sounds in thin air by wrapping them. Jukebox songs are left alone: they are stopped by instance, which would miss a wrapper. */
    private fun playSound(event: PlaySoundEvent) {
        val sound = event.sound ?: return
        if (sound is ReducedSound || sound is ReducedTickableSound) return
        val player = Minecraft.getInstance().player ?: return
        val level = player.level()
        val atmosphere = level.environment?.atmosphere ?: return
        val positional = sound.attenuation != SoundInstance.Attenuation.NONE && !sound.isRelative && sound.source != SoundSource.MUSIC
        if (!positional || sound.source == SoundSource.RECORDS) return
        val module = !gearOf(player).peek(GearSlot.FREQUENCY_MODULE).isEmpty
        val bothInAir = Breathability.isBreathable(level, player.eyePosition) && Breathability.isBreathable(level, Vec3(sound.x, sound.y, sound.z))
        val factor = soundVolume(1f, atmosphere.soundVolume, module, positional, bothInAir)
        if (factor == 1f) return
        event.sound = if (sound is TickableSoundInstance) ReducedTickableSound(sound, factor) else ReducedSound(sound, factor)
    }

    private fun onTick(event: ClientTickEvent.Post) {
        val minecraft = Minecraft.getInstance()
        val player = minecraft.player ?: return
        val level = minecraft.level ?: return
        if (dimension != level.dimension().location()) {
            clear()
            dimension = level.dimension().location()
        }
        while (sensorKey.consumeClick()) advancedSensor = !advancedSensor
        if (minecraft.isPaused) return
        tick++
        if (tick % 20 == 0) prints.values.removeIf { it.expire(level.gameTime); it.prints.isEmpty() }
        if (tick % 20 == 0) {
            ores.clear()
            if (player.getItemBySlot(EquipmentSlot.HEAD).item is SensorGlassesItem) {
                val center = player.blockPosition()
                for (pos in BlockPos.betweenClosed(center.offset(-4, -4, -4), center.offset(4, 4, 4))) {
                    if (level.getBlockState(pos).`is`(ToolFeature.sensorDetectable)) ores += pos.immutable()
                }
            }
        }
        val destination = target?.takeIf { it.dimension == level.dimension().location() }?.target
        val desired = if (destination != null) dungeonDirection(player.position(), destination, player.yRot) else Math.random() * Math.PI * 2.0
        var difference = (desired - compassAngle) % (Math.PI * 2)
        if (difference < -Math.PI) difference += Math.PI * 2
        if (difference >= Math.PI) difference -= Math.PI * 2
        compassVelocity = (compassVelocity + difference.coerceIn(-1.0, 1.0) * 0.1) * 0.8
        compassAngle += compassVelocity
    }

    /** The visor swells at the original per-frame rate, taken as 60 frames a second. */
    private fun renderHud(graphics: GuiGraphics, partialTick: Float) {
        val minecraft = Minecraft.getInstance()
        val player = minecraft.player ?: return
        if (minecraft.options.hideGui) return
        val width = graphics.guiWidth()
        val height = graphics.guiHeight()
        if (player.getItemBySlot(EquipmentSlot.HEAD).item is SensorGlassesItem) {
            val swell = sin((player.tickCount + partialTick) * 3f / 80f) * 0.1f + 0.1f
            graphics.blit(hud, (width / 2 - height - swell * 80).toInt(), (-swell * 40).toInt(), (height * 2 + swell * 160).toInt(),
                (height + swell * 80).toInt(), 0f, 0f, 256, 256, 256, 256)
            if (ores.isNotEmpty()) {
                val mode = Component.translatable(if (advancedSensor) "gui.foundation.sensor.advanced_on" else "gui.foundation.sensor.advanced_off")
                graphics.drawString(minecraft.font, Component.translatable("gui.foundation.sensor.advanced").append(": ").append(mode),
                    width / 2 - 50, 4, 0x03b88f, false)
            }
            for (pos in ores) {
                val delta = pos.center.subtract(player.position())
                val distance = delta.length() * 0.5
                if (distance >= 4.0) continue
                val bearing = dungeonDirection(player.position(), pos, player.yRot)
                val radius = if (advancedSensor) distance * 16 else sqrt(delta.x * delta.x + delta.z * delta.z) * 8
                val x = width / 2 + sin(bearing) * radius
                val y = height / 2 - cos(bearing) * radius
                graphics.setColor(0f, 1f, 198f / 255f, ((distance - 1) * 0.1).coerceIn(0.2, 1.0).toFloat())
                graphics.blit(indicator, x.toInt() - 4, y.toInt() - 4, 8, 8, 0f, 0f, 8, 8, 8, 8)
            }
            graphics.setColor(1f, 1f, 1f, 1f)
        }
    }
}

private class ReducedSound(private val original: SoundInstance, private val factor: Float) : SoundInstance by original {
    override fun getVolume() = original.volume * factor
}

private class ReducedTickableSound(private val original: TickableSoundInstance, private val factor: Float) : TickableSoundInstance by original {
    override fun getVolume() = original.volume * factor
}
