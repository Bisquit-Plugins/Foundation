package host.bisquit.foundation.vehicle.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.vehicle.GroundVehicle
import host.bisquit.foundation.vehicle.VehicleKind
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.culling.Frustum
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.util.Mth
import kotlin.math.cos
import kotlin.math.sin

internal class VehicleRenderer<T : GroundVehicle>(context: EntityRendererProvider.Context) : EntityRenderer<T>(context) {
    init { shadowRadius = 1f }
    override fun getTextureLocation(entity: T) = Foundation.id("textures/model/${if (entity.kind == VehicleKind.BUGGY) "buggy_main" else "mars_rover"}.png")

    override fun shouldRender(entity: T, camera: Frustum, x: Double, y: Double, z: Double) =
        entity.shouldRender(x, y, z) && camera.isVisible(entity.boundingBox.inflate(2.0, 1.0, 2.0))

    override fun render(entity: T, yaw: Float, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int) {
        pose.pushPose()
        pose.mulPose(Axis.YP.rotationDegrees(180f - yaw))
        pose.mulPose(Axis.ZP.rotationDegrees(-Mth.lerp(partialTick, entity.xRotO, entity.xRot)))
        if (entity.kind == VehicleKind.BUGGY) buggy(entity, pose, buffers, light) else rover(entity, pose, buffers, light)
        pose.popPose()
        super.render(entity, yaw, partialTick, pose, buffers, light)
    }

    private fun buggy(entity: T, pose: PoseStack, buffers: MultiBufferSource, light: Int) {
        pose.scale(0.41f, 0.41f, 0.41f)
        fun draw(group: String) = VehicleObjModels.draw("buggy", group, pose, buffers, light)
        for (right in listOf(true, false)) for (front in listOf(true, false)) {
            pose.pushPose()
            val x = (if (front) 1.25f else 1.9f) * if (right) 1 else -1
            pose.translate(x, 0.976f, if (front) -2.727f else 2.727f)
            pose.mulPose(Axis.YP.rotationDegrees(entity.steering * if (front) 1 else -1))
            val side = if (right) "Right" else "Left"
            if (front) draw("Wheel_${side}_Cover")
            pose.mulPose(Axis.XP.rotationDegrees(entity.wheelRotation))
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

    private fun rover(entity: T, pose: PoseStack, buffers: MultiBufferSource, light: Int) {
        fun draw(group: String) = VehicleObjModels.draw("mars_rover", group, pose, buffers, light)
        pose.translate(-1.5f, -2f, 0f)
        for (group in listOf("base", "ltL", "ltL.001", "ltR", "ltR.001", "antBase", "solarBaseL", "solarL")) draw(group)
        pose.pushPose()
        pose.mulPose(Axis.XP.rotationDegrees(-35f))
        pose.translate(0f, -0.75f, 4.35f)
        draw("ant")
        pose.popPose()
        for (front in listOf(true, false)) for (right in listOf(true, false)) {
            pose.pushPose()
            pose.translate(0f, 2.7f, if (front) -1.75f else 1.9f)
            if (front) pose.mulPose(Axis.YP.rotationDegrees(entity.steering))
            pose.mulPose(Axis.XP.rotationDegrees(entity.wheelRotation))
            pose.translate(0f, if (front || right) -2.75f else -2.76f, if (right) 1.75f else if (front) 1.8f else 1.79f)
            draw(if (right) "frontWheelR" else "frontWheelL")
            pose.popPose()
        }
        pose.pushPose()
        pose.mulPose(Axis.YP.rotationDegrees(entity.steering))
        draw("frontbase")
        pose.popPose()
        draw("backbase")
    }
}
