package host.bisquit.foundation.vehicle.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.vehicle.GroundVehicle
import host.bisquit.foundation.vehicle.VehicleKind
import net.minecraft.client.renderer.LightTexture
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.culling.Frustum
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.util.Mth
import kotlin.math.cos
import kotlin.math.sin

internal class VehicleRenderer<T : GroundVehicle>(context: EntityRendererProvider.Context, shadow: Float) : EntityRenderer<T>(context) {
    init { shadowRadius = shadow }
    override fun getTextureLocation(entity: T) = Foundation.id("textures/model/${if (entity.kind == VehicleKind.BUGGY) "buggy_main" else "mars_rover"}.png")

    override fun shouldRender(entity: T, camera: Frustum, x: Double, y: Double, z: Double) =
        entity.shouldRender(x, y, z) && camera.isVisible(entity.boundingBox.inflate(2.0, 1.0, 2.0))

    override fun render(entity: T, yaw: Float, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int) {
        pose.pushPose()
        pose.mulPose(Axis.YP.rotationDegrees(180f - yaw))
        pose.mulPose(Axis.ZP.rotationDegrees(-Mth.lerp(partialTick, entity.xRotO, entity.xRot)))
        if (entity.kind == VehicleKind.BUGGY) buggy(entity, partialTick, pose, buffers, light) else rover(entity, partialTick, pose, buffers, light)
        pose.popPose()
        super.render(entity, yaw, partialTick, pose, buffers, light)
    }

    private fun buggy(entity: T, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int) {
        pose.scale(0.41f, 0.41f, 0.41f)
        fun draw(group: String) = VehicleObjModels.draw("buggy", group, pose, buffers, light)
        for (right in listOf(true, false)) for (front in listOf(true, false)) {
            pose.pushPose()
            val x = (if (front) 1.25f else 1.9f) * if (right) 1 else -1
            pose.translate(x, 0.976f, if (front) -2.727f else 2.727f)
            pose.mulPose(Axis.YP.rotationDegrees(entity.steering * if (front) 1 else -1))
            val side = if (right) "Right" else "Left"
            if (front) draw("Wheel_${side}_Cover")
            pose.mulPose(Axis.XP.rotationDegrees(entity.wheelRotation(partialTick)))
            draw("Wheel_$side")
            pose.popPose()
        }
        draw("MainBody")
        pose.pushPose()
        pose.translate(-1.178f, 4.1f, -2.397f)
        val ticks = entity.tickCount + entity.id * 10000
        pose.mulPose(Axis.XP.rotationDegrees(sin(ticks * 0.05).toFloat() * 50f))
        pose.mulPose(Axis.ZP.rotationDegrees(cos(ticks * 0.1).toFloat() * 50f))
        draw("RadarDish_Dish")
        pose.popPose()
        if (entity.variant > 0) draw("CargoLeft")
        if (entity.variant > 1) draw("CargoMid")
        if (entity.variant > 2) draw("CargoRight")
    }

    /** The groups come from tools/rover_model.py: front and rear wheels steer opposite ways, the dish keeps turning. */
    private fun rover(entity: T, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int) {
        fun draw(group: String, light: Int, translucent: Boolean = false) =
            VehicleObjModels.draw("mars_rover", group, pose, buffers, light, translucent)
        draw("body", light)
        draw("lights", LightTexture.FULL_BRIGHT)
        val spin = entity.wheelRotation(partialTick)
        for ((z, steering) in listOf(-2.4f to entity.steering, 0f to 0f, 2.4f to -entity.steering)) for (left in listOf(false, true)) {
            pose.pushPose()
            pose.translate(if (left) -2f else 2f, 0.8f, z)
            pose.mulPose(Axis.YP.rotationDegrees(steering + if (left) 180f else 0f))
            draw("fork", light)
            pose.mulPose(Axis.XP.rotationDegrees(if (left) -spin else spin))
            draw("wheel", light)
            pose.popPose()
        }
        pose.pushPose()
        pose.translate(-0.95f, 5f, -1f)
        pose.mulPose(Axis.YP.rotationDegrees((entity.tickCount + partialTick) * 1.5f))
        pose.mulPose(Axis.XP.rotationDegrees(-30f))
        draw("dish", light)
        pose.popPose()
        draw("glass", light, translucent = true)
    }
}
