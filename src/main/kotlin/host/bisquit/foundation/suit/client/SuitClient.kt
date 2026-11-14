package host.bisquit.foundation.suit.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import com.mojang.blaze3d.systems.RenderSystem
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.gsmachine.SuitModule
import host.bisquit.foundation.suit.*
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.LayeredDraw
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.phys.Vec3
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.common.Tags
import net.neoforged.neoforge.network.PacketDistributor
import org.lwjgl.glfw.GLFW
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

internal object SuitClient {
    private val keys = listOf("togglehelmet", "togglechest", "togglelegs", "toggleboots")
        .zip(listOf(GLFW.GLFW_KEY_F, GLFW.GLFW_KEY_G, GLFW.GLFW_KEY_H, GLFW.GLFW_KEY_J))
        .map { (name, key) -> KeyMapping("suit.foundation.key.$name", key, "key.categories.foundation") }
    private val panel = Foundation.id("textures/gui/gui_ac.png")
    private val sensorHud = Foundation.id("textures/gui/hud.png")
    private val indicator = Foundation.id("textures/gui/indicator.png")
    private var previousHeld = -1
    private var previousPlayer: Player? = null
    private var scanLines = emptyList<Component>()
    private var scanIcons = emptyList<ItemStack>()
    private var scanTicks = 0
    private var ores = emptyList<BlockPos>()
    /** Whether the local player's sensor helmet is working, updated each client tick for the HUD and the mob overlay. */
    var sensorActive = false
        private set

    fun register(modBus: IEventBus) {
        modBus.addListener(ItemLooks::setup)
        modBus.addListener { event: RegisterKeyMappingsEvent -> keys.forEach(event::register) }
        modBus.addListener(::sensorLayers)
        modBus.addListener { event: RegisterGuiLayersEvent ->
            event.registerAboveAll(Foundation.id("space_suit"), LayeredDraw.Layer { graphics, _ -> render(graphics) })
        }
        NeoForge.EVENT_BUS.addListener(::tick)
    }

    fun scan(result: ScanResult) {
        scanLines = result.lines
        scanIcons = result.icons
        scanTicks = result.ticks
    }

    private fun tick(event: ClientTickEvent.Post) {
        val client = Minecraft.getInstance()
        val player = client.player
        if (player == null) {
            previousHeld = -1
            previousPlayer = null
            scanTicks = 0
            ores = emptyList()
            sensorActive = false
            return
        }
        var toggles = 0
        keys.forEachIndexed { index, key -> while (key.consumeClick()) if (client.screen == null) toggles = toggles xor (1 shl index) }
        val input = client.screen == null && !player.isSpectator
        val held = (if (input && client.options.keyJump.isDown) 1 else 0) or (if (input && client.options.keyUp.isDown) 2 else 0)
        if (previousPlayer !== player || held != previousHeld || toggles != 0) {
            PacketDistributor.sendToServer(SuitKeys(held, toggles))
            previousHeld = held
            previousPlayer = player
        }
        if (scanTicks > 0) scanTicks--
        val helmet = player.getItemBySlot(EquipmentSlot.HEAD)
        sensorActive = SuitModule.SENSOR in modules(helmet) && enabled(helmet) && energy(helmet) >= gj(2)
        if (!sensorActive) {
            ores = emptyList()
        } else if (player.tickCount % 20 == 0) {
            ores = BlockPos.betweenClosed(player.blockPosition().offset(-4, -4, -4), player.blockPosition().offset(4, 4, 4))
                .filter { player.level().getBlockState(it).`is`(Tags.Blocks.ORES) }.map(BlockPos::immutable)
        }
    }

    private fun render(graphics: GuiGraphics) {
        val client = Minecraft.getInstance()
        val player = client.player ?: return
        if (client.options.hideGui || player.isSpectator || client.screen != null) return
        RenderSystem.enableBlend()
        RenderSystem.defaultBlendFunc()
        val rows = suitSlots.mapIndexedNotNull { index, slot ->
            val stack = player.getItemBySlot(slot)
            if (stack.item !is SpaceSuitItem) return@mapIndexedNotNull null
            val module = modules(stack).lastOrNull { it.active } ?: return@mapIndexedNotNull null
            Triple(index, stack, module)
        }.reversed()
        val y = when (AdminConfig.spaceSuitPosition.get()) {
            "up", "top" -> 95
            "down", "bottom" -> graphics.guiHeight() - 10
            else -> graphics.guiHeight() - 140
        }
        if (rows.isNotEmpty() && AdminConfig.enableSpaceSuitHUD.get()) {
            val max = keys.maxOf { it.translatedKeyMessage.string.length }
            graphics.blit(panel, 0, y - 78, 50 + max * client.font.lineHeight, 86, 0f, 43f, 30, 65, 256, 256)
            rows.forEachIndexed { row, (key, stack, module) ->
                val top = y - row * 20 - 15
                graphics.renderItem(module.material(), 5, top)
                graphics.renderItemDecorations(client.font, stack, 5, top)
                val color = when { energy(stack) == 0 -> 0xFFFFA500.toInt(); enabled(stack) -> 0xFF00FF00.toInt(); else -> 0xFFFF0000.toInt() }
                graphics.drawString(client.font, Component.literal("[").append(keys[key].translatedKeyMessage).append("]"), 25, top + 5, color, false)
            }
        }
        if (scanTicks > 0) {
            val top = graphics.guiHeight() / 2 - 50
            graphics.drawString(client.font, suitText("scanner.title"), 10, top - 10, -1)
            scanLines.forEachIndexed { index, line ->
                graphics.fill(10, top + index * 24, 190, top + index * 24 + 22, 0x96000000.toInt())
                scanIcons.getOrNull(index)?.let { graphics.renderItem(it, 13, top + index * 24 + 3) }
                graphics.drawString(client.font, line, 35, top + index * 24 + 6, -1)
            }
        }
        if (sensorActive) sensor(graphics)
        RenderSystem.disableBlend()
    }

    private fun sensor(graphics: GuiGraphics) {
        val player = Minecraft.getInstance().player ?: return
        val width = graphics.guiWidth()
        val height = graphics.guiHeight()
        graphics.blit(sensorHud, width / 2 - height, 0, height * 2, height, 0f, 0f, 256, 256, 256, 256)
        for (pos in ores) {
            val delta = player.position().subtract(Vec3.atCenterOf(pos))
            val distance = sqrt(delta.x * delta.x + delta.z * delta.z) * 0.5
            if (delta.length() * 0.5 >= 4.0) continue
            val angle = atan2(delta.x, delta.z) + Math.toRadians(player.yRot.toDouble())
            val x = width / 2 + (sin(angle) * distance * 16).toInt() - 4
            val y = height / 2 - (cos(angle) * distance * 16).toInt() - 4
            graphics.blit(indicator, x, y, 0f, 0f, 8, 8, 8, 8)
        }
    }
}
