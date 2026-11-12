package host.bisquit.foundation.power.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.power.PowerBlockEntity
import host.bisquit.foundation.power.PowerFormula
import host.bisquit.foundation.power.PowerKind
import host.bisquit.foundation.space.celestialBody
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer
import net.minecraft.world.inventory.InventoryMenu
import net.minecraft.world.phys.AABB
import java.util.WeakHashMap
import kotlin.math.pow
import net.neoforged.neoforge.client.model.data.ModelData

internal class PowerRenderer : BlockEntityRenderer<PowerBlockEntity> {
    private val solar = PowerModels.solar()
    private val solarWind = PowerModels.solarWind()
    private val wind = PowerModels.wind()
    private val motion = WeakHashMap<PowerBlockEntity, Motion>()

    override fun render(machine: PowerBlockEntity, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int, overlay: Int) {
        val time = (machine.level?.gameTime ?: 0) + partialTick.toDouble()
        val movement = motion.getOrPut(machine) { Motion(time, machine.currentAngle, machine.bladeAngle) }
        val elapsed = (time - movement.time).coerceAtLeast(0.0).toFloat()
        movement.time = time
        movement.panel += (machine.targetAngle - movement.panel) * (1 - 0.95f.pow(elapsed))
        movement.blades = (movement.blades + minOf(machine.blockPos.y / 500f * machine.windBoost * 10, 15f) * elapsed) % 360
        pose.pushPose()
        when (machine.kind) {
            PowerKind.BASIC_SOLAR, PowerKind.ADVANCED_SOLAR -> {
                val texture = Foundation.id("textures/model/solar_panel_${if (machine.kind == PowerKind.BASIC_SOLAR) "basic" else "advanced"}.png")
                val buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(texture))
                pose.translate(0.5, 1.0, 0.5)
                solar.getChild("pole").render(pose, buffer, light, overlay)
                pose.translate(0.0, 1.5, 0.0)
                pose.mulPose(Axis.ZP.rotationDegrees(180f))
                pose.mulPose(Axis.YP.rotationDegrees(-90f))
                pose.mulPose(Axis.XP.rotationDegrees(movement.panel + 0.784690560f * 360))
                solar.getChild("panel").render(pose, buffer, light, overlay)
            }
            PowerKind.SOLAR_WIND -> {
                val buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(Foundation.id("textures/model/solarwind_panel.png")))
                pose.translate(0.5, 1.0, 0.5)
                solarWind.getChild("Pole").render(pose, buffer, light, overlay)
                pose.translate(0.0, 1.5, 0.0)
                pose.mulPose(Axis.ZP.rotationDegrees(-180f))
                pose.mulPose(Axis.YP.rotationDegrees(90f))
                solarWind.getChild("panel").render(pose, buffer, light, overlay)
            }
            PowerKind.MODERN_SOLAR -> {
                pose.translate(0.5, 3.1, 0.48)
                pose.mulPose(Axis.YP.rotationDegrees(-90f))
                obj("modern_solar_base", pose, buffers, light, overlay)
                val retrograde = machine.level?.celestialBody?.value()?.environment?.retrograde == true
                val sky = if (retrograde) {
                    val fraction = PowerFormula.sunFraction(machine.level?.dayTime ?: 0, machine.level?.celestialBody?.value()?.environment?.dayLength ?: 24000)
                    (2 * fraction - 0.784690560f) * 360
                } else -0.784690560f * 360
                pose.mulPose(Axis.XP.rotationDegrees(movement.panel - if (machine.raining) 80f else sky))
                pose.scale(0.9f, 0.9f, 0.9f)
                pose.mulPose(Axis.YP.rotationDegrees(-90f))
                obj("modern_solar_panels", pose, buffers, light, overlay)
            }
            PowerKind.WIND -> {
                val buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(Foundation.id("textures/model/wind_turbine.png")))
                pose.translate(0.49, 3.3, 0.48)
                pose.mulPose(Axis.ZP.rotationDegrees(180f))
                pose.mulPose(Axis.YP.rotationDegrees(machine.facing.get2DDataValue() * 90f + 90))
                pose.scale(0.87f, 0.87f, 0.87f)
                wind.getChild("shape1").render(pose, buffer, light, overlay)
                pose.mulPose(Axis.ZP.rotationDegrees(movement.blades))
                if (machine.fan >= 0) wind.getChild("rotor").render(pose, buffer, light, overlay, fanColor(machine.fan))
            }
            PowerKind.ADVANCED_WIND -> {
                pose.translate(0.5, 1.0, 0.48)
                pose.scale(2f, 1f, 2f)
                obj("wind_base", pose, buffers, light, overlay)
                pose.translate(0.0, 2.0, 0.0)
                obj("wind_base", pose, buffers, light, overlay)
                if (machine.fan >= 0) {
                    pose.mulPose(Axis.YP.rotationDegrees(movement.blades))
                    obj("wind_blades", pose, buffers, light, overlay, machine.fan)
                }
            }
            else -> Unit
        }
        pose.popPose()
    }

    @Suppress("TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS")
    private fun obj(name: String, pose: PoseStack, buffers: MultiBufferSource, light: Int, overlay: Int, fan: Int = -1) {
        val minecraft = Minecraft.getInstance()
        val model = minecraft.modelManager.getModel(PowerClient.objModels.getValue(name))
        val color = fanColor(fan)
        val type = RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS)
        minecraft.blockRenderer.modelRenderer.renderModel(pose.last(), buffers.getBuffer(type), null, model,
            (color shr 16 and 255) / 255f, (color shr 8 and 255) / 255f, (color and 255) / 255f, light, overlay, ModelData.EMPTY, null)
    }

    override fun getRenderBoundingBox(machine: PowerBlockEntity) = AABB(machine.blockPos).inflate(1.0, 0.0, 1.0).expandTowards(0.0,
        if (machine.kind.wind) 5.0 else 3.0, 0.0)
    override fun shouldRenderOffScreen(machine: PowerBlockEntity) = true

    private fun fanColor(fan: Int) = when (fan) {
        0 -> 0xFF9999A5.toInt()
        1 -> 0xFF4C4C66.toInt()
        3 -> 0xFF262626.toInt()
        else -> -1
    }

    private class Motion(var time: Double, var panel: Float, var blades: Float)
}
