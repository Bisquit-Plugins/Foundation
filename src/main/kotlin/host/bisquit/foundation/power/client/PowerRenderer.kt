package host.bisquit.foundation.power.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.QuadInstance
import com.mojang.math.Axis
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.power.PowerBlockEntity
import host.bisquit.foundation.power.PowerKind
import host.bisquit.foundation.space.celestialBody
import net.minecraft.client.Minecraft
import net.minecraft.client.model.geom.ModelPart
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState
import net.minecraft.client.renderer.feature.ModelFeatureRenderer
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.client.renderer.texture.TextureAtlas
import net.minecraft.client.resources.model.geometry.QuadCollection
import net.minecraft.resources.Identifier
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey
import java.util.WeakHashMap
import kotlin.math.pow

internal class PowerRenderState : BlockEntityRenderState() {
    var kind = PowerKind.BASIC_SOLAR
    var panel = 0f
    var blades = 0f
    var turn = 0f
    var fan = -1
    var raining = false
    var sky = 0f
}

internal class PowerRenderer : BlockEntityRenderer<PowerBlockEntity, PowerRenderState> {
    private val solar = PowerModels.solar()
    private val solarPole = solar.getChild("pole")
    private val solarPanel = solar.getChild("panel")
    private val solarWind = PowerModels.solarWind()
    private val solarWindPole = solarWind.getChild("Pole")
    private val solarWindPanel = solarWind.getChild("panel")
    private val wind = PowerModels.wind()
    private val windBody = wind.getChild("shape1")
    private val windRotor = wind.getChild("rotor")
    private val motion = WeakHashMap<PowerBlockEntity, Motion>()
    private val quad = QuadInstance()

    override fun createRenderState() = PowerRenderState()

    /** Panels ease toward their target angle and blades turn between the server's updates, at the 1.12 rates. */
    override fun extractRenderState(machine: PowerBlockEntity, state: PowerRenderState, partialTicks: Float, cameraPosition: Vec3,
        breakProgress: ModelFeatureRenderer.CrumblingOverlay?) {
        super.extractRenderState(machine, state, partialTicks, cameraPosition, breakProgress)
        val level = machine.level
        val time = (level?.gameTime ?: 0) + partialTicks.toDouble()
        val movement = motion.getOrPut(machine) { Motion(time, machine.currentAngle, machine.bladeAngle) }
        val elapsed = (time - movement.time).coerceAtLeast(0.0).toFloat()
        movement.time = time
        movement.panel += (machine.targetAngle - movement.panel) * (1 - 0.95f.pow(elapsed))
        movement.blades = (movement.blades + minOf(machine.blockPos.y / 500f * machine.windBoost * 10, 15f) * elapsed) % 360
        state.kind = machine.kind
        state.panel = movement.panel
        state.blades = movement.blades
        state.turn = machine.facing.get2DDataValue() * 90f + 90
        state.fan = machine.fan
        state.raining = machine.raining
        state.sky = if (level?.celestialBody?.value()?.environment?.retrograde == true) {
            (2 * PowerBlockEntity.sunFraction(level, machine.blockPos) - 0.784690560f) * 360
        } else -0.784690560f * 360
    }

    override fun submit(state: PowerRenderState, pose: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        val light = state.lightCoords
        fun part(part: ModelPart, texture: Identifier, color: Int = -1) =
            collector.submitModelPart(part, pose, RenderTypes.entityCutout(texture), light, OverlayTexture.NO_OVERLAY, null, color)
        fun obj(name: String, fan: Int = -1) = submitObj(PowerClient.objModels.getValue(name), pose, collector, light, fanColor(fan))
        pose.pushPose()
        when (state.kind) {
            PowerKind.BASIC_SOLAR, PowerKind.ADVANCED_SOLAR -> {
                val texture = if (state.kind == PowerKind.BASIC_SOLAR) BASIC_SOLAR else ADVANCED_SOLAR
                pose.translate(0.5, 1.0, 0.5)
                part(solarPole, texture)
                pose.translate(0.0, 1.5, 0.0)
                pose.rotateDegrees(Axis.ZP, 180f)
                pose.rotateDegrees(Axis.YP, -90f)
                pose.rotateDegrees(Axis.XP, state.panel + 0.784690560f * 360)
                part(solarPanel, texture)
            }
            PowerKind.SOLAR_WIND -> {
                pose.translate(0.5, 1.0, 0.5)
                part(solarWindPole, SOLAR_WIND)
                pose.translate(0.0, 1.5, 0.0)
                pose.rotateDegrees(Axis.ZP, -180f)
                pose.rotateDegrees(Axis.YP, 90f)
                part(solarWindPanel, SOLAR_WIND)
            }
            PowerKind.MODERN_SOLAR -> {
                pose.translate(0.5, 3.1, 0.48)
                pose.rotateDegrees(Axis.YP, -90f)
                obj("modern_solar_base")
                pose.rotateDegrees(Axis.XP, state.panel - if (state.raining) 80f else state.sky)
                pose.scale(0.9f, 0.9f, 0.9f)
                pose.rotateDegrees(Axis.YP, -90f)
                obj("modern_solar_panels")
            }
            PowerKind.WIND -> {
                pose.translate(0.49, 3.3, 0.48)
                pose.rotateDegrees(Axis.ZP, 180f)
                pose.rotateDegrees(Axis.YP, state.turn)
                pose.scale(0.87f, 0.87f, 0.87f)
                part(windBody, WIND)
                pose.rotateDegrees(Axis.ZP, state.blades)
                if (state.fan >= 0) part(windRotor, WIND, fanColor(state.fan))
            }
            PowerKind.ADVANCED_WIND -> {
                pose.translate(0.5, 1.0, 0.48)
                pose.scale(2f, 1f, 2f)
                obj("wind_base")
                pose.translate(0.0, 2.0, 0.0)
                obj("wind_base")
                if (state.fan >= 0) {
                    pose.rotateDegrees(Axis.YP, state.blades)
                    obj("wind_blades", state.fan)
                }
            }
            else -> Unit
        }
        pose.popPose()
    }

    /** Submits the quads of one of the standalone OBJ models, every vertex multiplied by [color]. */
    private fun submitObj(key: StandaloneModelKey<QuadCollection>, pose: PoseStack, collector: SubmitNodeCollector, light: Int, color: Int) {
        val quads = Minecraft.getInstance().modelManager.getStandaloneModel(key)?.all ?: return
        collector.submitCustomGeometry(pose, OBJ) { at, buffer ->
            quad.setColor(color)
            quad.setLightCoords(light)
            quad.setOverlayCoords(OverlayTexture.NO_OVERLAY)
            quads.forEach { buffer.putBakedQuad(at, it, quad) }
        }
    }

    override fun getRenderBoundingBox(machine: PowerBlockEntity) = AABB(machine.blockPos).inflate(1.0, 0.0, 1.0).expandTowards(0.0,
        if (machine.kind.wind) 5.0 else 3.0, 0.0)
    override fun shouldRenderOffScreen() = true

    private fun fanColor(fan: Int) = when (fan) {
        0 -> 0xFF9999A5.toInt()
        1 -> 0xFF4C4C66.toInt()
        3 -> 0xFF262626.toInt()
        else -> -1
    }

    private class Motion(var time: Double, var panel: Float, var blades: Float)

    private companion object {
        val BASIC_SOLAR = Foundation.id("textures/model/solar_panel_basic.png")
        val ADVANCED_SOLAR = Foundation.id("textures/model/solar_panel_advanced.png")
        val SOLAR_WIND = Foundation.id("textures/model/solarwind_panel.png")
        val WIND = Foundation.id("textures/model/wind_turbine.png")
        val OBJ = RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS)
    }
}
