package host.bisquit.foundation.survival.client

import host.bisquit.foundation.admin.AdminConfig
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.BufferBuilder
import com.mojang.blaze3d.vertex.BufferUploader
import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.blaze3d.vertex.Tesselator
import com.mojang.blaze3d.vertex.VertexFormat
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.oxygen.Air
import host.bisquit.foundation.oxygen.environment
import host.bisquit.foundation.player.GearSlot
import host.bisquit.foundation.player.client.gearOf
import host.bisquit.foundation.space.Atmosphere
import host.bisquit.foundation.space.Environment
import host.bisquit.foundation.survival.RadiationRules
import host.bisquit.foundation.survival.SurvivalFeature
import host.bisquit.foundation.survival.SurvivalState
import host.bisquit.foundation.survival.ThermalRules
import host.bisquit.foundation.survival.displayedTemperature
import host.bisquit.foundation.survival.protectedFromPressure
import host.bisquit.foundation.survival.thermalModifier
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.LayeredDraw
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.client.player.LocalPlayer
import net.minecraft.client.renderer.GameRenderer
import net.minecraft.core.Direction
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.util.Mth
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent
import net.neoforged.neoforge.common.NeoForge
import org.joml.Matrix4f
import kotlin.math.abs
import kotlin.math.sin

/**
 * Oxygen tank gauges, the thermal gauge, the oxygen warning, and the pressure, radiation and temperature
 * detectors, drawn from client-side state only: the synced [SurvivalState], gear and armor.
 */
internal object SurvivalHud {
    private val GUI = Foundation.id("textures/gui/gui.png")
    private val DETECTORS = Foundation.id("textures/gui/gui_ac.png")
    private const val WHITE = -1
    private const val RED = 0xFFFF0000.toInt()
    private const val WARNING_RED = 0xFFFF0A0A.toInt()

    /** Water blocks from the player's feet up to the first air, counted once per client tick. */
    private var waterColumn = 0

    fun register(modBus: IEventBus) {
        NeoForge.EVENT_BUS.addListener { _: ClientTickEvent.Post -> waterColumn = waterColumn() }
        modBus.addListener { event: RegisterGuiLayersEvent ->
            event.registerAboveAll(Foundation.id("oxygen_tanks"), layer { it.tanks() })
            event.registerAboveAll(Foundation.id("environment_detectors"), layer { it.detectors() })
            event.registerAboveAll(Foundation.id("oxygen_warning"), layer { it.oxygenWarning() })
        }
    }

    private class View(val graphics: GuiGraphics, val player: LocalPlayer, val environment: Environment) {
        val minecraft: Minecraft = Minecraft.getInstance()
        val state: SurvivalState = player.getData(SurvivalFeature.state)
        val width = graphics.guiWidth()
        val height = graphics.guiHeight()
        val vacuum = Atmosphere.Gas.OXYGEN !in environment.atmosphere.gases && !environment.atmosphere.breathable
        val inGame = minecraft.screen == null
    }

    /** A layer that draws only in space outside the Overworld, with the HUD shown and no screen but chat open. */
    private fun layer(draw: (View) -> Unit) = LayeredDraw.Layer { graphics, _ ->
        val minecraft = Minecraft.getInstance()
        val player = minecraft.player ?: return@Layer
        val environment = player.level().environment ?: return@Layer
        val screen = minecraft.screen
        if (player.level().dimension() == Level.OVERWORLD || player.isSpectator || minecraft.options.hideGui) return@Layer
        if (minecraft.debugOverlay.showDebugScreen() || screen != null && screen !is ChatScreen) return@Layer
        draw(View(graphics, player, environment))
    }

    private fun View.tanks() {
        if (!vacuum || player.isCreative) return
        val heat = state.thermalLevel + ThermalRules.LIMIT
        val invalid = abs(state.thermalLevel) >= 10 && !state.thermalNormalising
        val top = if (AdminConfig.oxygenIndicatorBottom.get()) height - 57f else 10.5f
        val bottom = top + 46.5f
        val thermal = if (AdminConfig.oxygenIndicatorLeft.get()) 10f else width - 59f
        val scaled = heat.coerceIn(1, 45)
        val markerTop = minOf(scaled + 2, 45)
        val markerBottom = maxOf(markerTop - 2, 0)
        val gear = gearOf(player)
        val left = thermal + 10f
        val right = thermal + 30f
        graphics.quads(GUI) {
            quad(thermal, top, thermal + 9, bottom, 66f, 94f, 75f, 47f)
            quad(thermal + 1, bottom - markerTop, thermal + 8, bottom - markerBottom, 76f, 93f - scaled, 83f, 93f - scaled)
            if (invalid) quad(thermal - 5, bottom - markerTop - 3, thermal - 1, bottom - markerBottom + 3, 84f, 56f, 89f, 47f, RED)
            quad(right, top, right + 19, bottom, 85f, 0f, 104f, 47f)
            quad(left, top, left + 19, bottom, 85f, 0f, 104f, 47f)
            tankFill(left, top, emptiness(gear.peek(GearSlot.LEFT_TANK)), lineFromTop = true)
            tankFill(right, top, emptiness(gear.peek(GearSlot.RIGHT_TANK)), lineFromTop = false)
        }

        if (invalid) {
            val text = Component.translatable("hud.foundation.invalid_thermal")
            val font = minecraft.font
            graphics.drawString(font, text, left.toInt() - 18 - font.width(text), bottom.toInt() - scaled - font.lineHeight / 2 - 1, WARNING_RED, false)
        }
    }

    /** The empty part of a tank gauge, 0 (full) to 90 (empty). */
    private fun emptiness(tank: ItemStack): Int {
        if (tank.isEmpty || tank.maxDamage == 0) return 90
        val shown = Mth.floor((tank.maxDamage - tank.damageValue) / (tank.maxDamage / 90f))
        return if (shown <= 0) 90 else 90 - shown
    }

    private fun Quads.tankFill(x: Float, top: Float, empty: Int, lineFromTop: Boolean) {
        if (empty <= 0) return
        val half = (empty / 2).toFloat()
        quad(x + 1, top + 1, x + 18, top + 1 + half, 105f, 1f, 122f, half)
        quad(x, top + half, x + 18, top + 1 + half, 66f, if (lineFromTop) 1f else half, 83f, half)
    }

    private fun View.oxygenWarning() {
        if (state.oxygenValid || !vacuum || !inGame || player.isCreative) return
        val font = minecraft.font
        val warning = Component.translatable("hud.foundation.warning")
        val invalid = Component.translatable("hud.foundation.oxygen_invalid")
        val alpha = (200 * (sin(player.tickCount / 1.5f) * 0.5f + 0.5f)).toInt() + 5
        graphics.pose().pushPose()
        graphics.pose().scale(2f, 2f, 1f)
        graphics.drawString(font, warning, width / 4 - font.width(warning) / 2, height / 8 - 20, RED, false)
        graphics.drawString(font, invalid, width / 4 - font.width(invalid) / 2, height / 8, (alpha shl 24) or 0xFF0000, false)
        graphics.pose().popPose()
    }

    private fun View.detectors() {
        if (!player.isCreative) {
            val pressure = environment.atmosphere.pressure
            if (pressure != 0f) pressureIndicator(pressure, pressure > 25 && !protectedFromPressure(player))
            if (environment.radiation) radiationIndicator(state.radiation, state.radiation > RadiationRules.WARNING)
            if (environment.waterPressure > 0 && player.isInWater) {
                val water = waterColumn * 0.1f * environment.waterPressure
                waterPressureIndicator(water, water > 40 && !protectedFromPressure(player))
            }
        }
        temperaturePanel()
    }

    private fun View.pressureIndicator(pressure: Float, invalid: Boolean) {
        val y = if (vacuum) 57.5f else 5.5f
        val x = width - 59f
        val fill = minOf(pressure, 48f) * 0.5f
        graphics.quads(DETECTORS) {
            quad(x, y + 1, x + 49, y + 10, 0f, 0f, 64f, 9f)
            quad(x, y + 2, x + fill, y + 8, 0f, 9f, fill + 14, 15f)
            quad(x, y + 4, x + 50, y + 9, 0f, 15f, 64f, 20f)
        }
        if (invalid) warning("hud.foundation.high_pressure", width - 9, y.toInt() + 14, WARNING_RED)
    }

    private fun View.radiationIndicator(radiation: Int, invalid: Boolean) {
        val y = if (vacuum) 10.5f else 5.5f
        val x = width - 69f
        graphics.quads(DETECTORS) {
            quad(x, y, x + 8, y + 56, 65f, 0f, 73f, 56f)
            quad(x, y + 56 - radiation, x + 8, y + 56, 73f, 56f - radiation, 81f, 56f)
        }
        if (invalid) warning("hud.foundation.high_radiation", width - 71, y.toInt() + 14, 0xFFFFFF0A.toInt())
    }

    private fun View.waterPressureIndicator(pressure: Float, invalid: Boolean) {
        val top = 10f
        val x = width - 79f
        val marker = minOf(pressure, 52f)
        graphics.quads(DETECTORS) {
            quad(x, top + 0.5f, x + 16, top + 56.5f, 73f, 55f, 89f, 111f)
            quad(x + 1, top + 1.5f + marker, x + 7, top + 2.5f + marker, 16f, 9f, 17f, 10f, RED)
        }
        if (invalid) warning("hud.foundation.high_water_pressure", width - 89, 54, WARNING_RED)
    }

    /** The water pressure gauge reads a tenth of the body's water pressure per block of this column. */
    private fun waterColumn(): Int {
        val player = Minecraft.getInstance().player ?: return 0
        val level = player.level()
        if (!player.isInWater || (level.environment?.waterPressure ?: 0f) <= 0f) return 0
        val pos = player.blockPosition().mutable()
        var blocks = 0
        while (pos.y < level.maxBuildHeight && !level.getBlockState(pos).isAir) {
            blocks++
            pos.move(Direction.UP)
        }
        return blocks
    }

    private fun View.temperaturePanel() {
        val y = (if (vacuum) 67f else 15.5f) + AdminConfig.temperatureOffsetY.get()
        val x = width - 72f + AdminConfig.temperatureOffsetX.get()
        val modifier = environment.thermalModifier(player.level())
        val extreme = modifier > 2f || modifier < -1.2f
        val comfortable = state.air == Air.CONDITIONED || state.air == Air.BREATHABLE && !extreme
        graphics.quads(DETECTORS) {
            quad(x, y + 1, x + 65, y + 27, 0f, 21f, 65f, 43f)
            quad(x + 53, y + 6, x + 65, y + 21, 81f, 0f, 93f, 14f)
        }
        val font = minecraft.font
        if (comfortable) {
            graphics.drawString(font, "20.0${if (AdminConfig.enableRenderDegreeSymbol.get()) "°" else ""}C", x.toInt() + 10, y.toInt() + 10,
                0xFF00FF00.toInt(), false)
        } else {
            graphics.drawString(font, ("%.1f${if (AdminConfig.enableRenderDegreeSymbol.get()) "°" else ""}C").format(displayedTemperature(modifier)),
                x.toInt() + 5, y.toInt() + 10, WHITE, false)
        }
    }

    /** Draws a warning whose right edge is at [right], vertically centred on [centre]. */
    private fun View.warning(key: String, right: Int, centre: Int, color: Int) {
        val text = Component.translatable(key)
        val font = minecraft.font
        graphics.drawString(font, text, right - font.width(text), centre - font.lineHeight / 2 - 1, color, false)
    }

    /** Quads of one 256-unit-square texture, drawn together; (u0, v0)-(u1, v1) maps onto (x0, y0)-(x1, y1), swapped coordinates flip it. */
    private class Quads(private val buffer: BufferBuilder, private val matrix: Matrix4f) {
        fun quad(x0: Float, y0: Float, x1: Float, y1: Float, u0: Float, v0: Float, u1: Float, v1: Float, color: Int = WHITE) {
            buffer.addVertex(matrix, x0, y0, 0f).setUv(u0 / 256, v0 / 256).setColor(color)
            buffer.addVertex(matrix, x0, y1, 0f).setUv(u0 / 256, v1 / 256).setColor(color)
            buffer.addVertex(matrix, x1, y1, 0f).setUv(u1 / 256, v1 / 256).setColor(color)
            buffer.addVertex(matrix, x1, y0, 0f).setUv(u1 / 256, v0 / 256).setColor(color)
        }
    }

    /** Draws every quad [draw] adds in one call, in the order added; text drawn afterwards lands on top as before. */
    private inline fun GuiGraphics.quads(texture: ResourceLocation, draw: Quads.() -> Unit) {
        RenderSystem.setShaderTexture(0, texture)
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader)
        RenderSystem.enableBlend()
        RenderSystem.defaultBlendFunc()
        val buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR)
        Quads(buffer, pose().last().pose()).draw()
        buffer.build()?.let(BufferUploader::drawWithShader)
    }
}
