package host.bisquit.foundation.vehicle.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.vehicle.GroundVehicle
import host.bisquit.foundation.vehicle.VehicleKind
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.entity.state.EntityRenderState
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.util.LightCoordsUtil
import net.minecraft.world.phys.AABB
import kotlin.math.cos
import kotlin.math.sin

internal class VehicleRenderState : EntityRenderState() {
    var kind = VehicleKind.BUGGY
    var yRot = 0f
    var xRot = 0f
    var steering = 0f
    var wheelRotation = 0f
    /** Drives the buggy's radar dish, offset per vehicle so dishes do not turn in step. */
    var dishTicks = 0
}

internal class VehicleRenderer(context: EntityRendererProvider.Context, shadow: Float) : EntityRenderer<GroundVehicle, VehicleRenderState>(context) {
    init { shadowRadius = shadow }

    override fun createRenderState() = VehicleRenderState()

    override fun extractRenderState(entity: GroundVehicle, state: VehicleRenderState, partialTicks: Float) {
        super.extractRenderState(entity, state, partialTicks)
        state.kind = entity.kind
        state.yRot = entity.getYRot(partialTicks)
        state.xRot = entity.getXRot(partialTicks)
        state.steering = entity.steering
        state.wheelRotation = entity.wheelRotation(partialTicks)
        state.dishTicks = entity.tickCount + entity.id * 10000
    }

    override fun getBoundingBoxForCulling(entity: GroundVehicle, partialTicks: Float): AABB =
        super.getBoundingBoxForCulling(entity, partialTicks).inflate(2.0, 1.0, 2.0)

    override fun submit(state: VehicleRenderState, pose: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        pose.pushPose()
        pose.rotateDegrees(Axis.YP, 180f - state.yRot)
        pose.rotateDegrees(Axis.ZP, -state.xRot)
        if (state.kind == VehicleKind.BUGGY) buggy(state, pose, collector) else rover(state, pose, collector)
        pose.popPose()
        super.submit(state, pose, collector, camera)
    }

    private fun buggy(state: VehicleRenderState, pose: PoseStack, collector: SubmitNodeCollector) {
        pose.scale(0.41f, 0.41f, 0.41f)
        fun draw(group: String) = VehicleObjModels.draw("buggy", group, pose, collector, state.lightCoords)
        for (right in listOf(true, false)) for (front in listOf(true, false)) {
            pose.pushPose()
            val x = (if (front) 1.25f else 1.9f) * if (right) 1 else -1
            pose.translate(x, 0.976f, if (front) -2.727f else 2.727f)
            pose.rotateDegrees(Axis.YP, state.steering * if (front) 1 else -1)
            val side = if (right) "Right" else "Left"
            if (front) draw("Wheel_${side}_Cover")
            pose.rotateDegrees(Axis.XP, state.wheelRotation)
            draw("Wheel_$side")
            pose.popPose()
        }
        draw("MainBody")
        pose.pushPose()
        pose.translate(-1.178f, 4.1f, -2.397f)
        val ticks = state.dishTicks
        pose.rotateDegrees(Axis.XP, sin(ticks * 0.05).toFloat() * 50f)
        pose.rotateDegrees(Axis.ZP, cos(ticks * 0.1).toFloat() * 50f)
        draw("RadarDish_Dish")
        pose.popPose()
        draw("CargoLeft")
        draw("CargoMid")
        draw("CargoRight")
    }

    /** The groups come from tools/rover_model.py: front and rear wheels steer opposite ways, the dish keeps turning. */
    private fun rover(state: VehicleRenderState, pose: PoseStack, collector: SubmitNodeCollector) {
        val light = state.lightCoords
        fun draw(group: String, light: Int, translucent: Boolean = false) =
            VehicleObjModels.draw("mars_rover", group, pose, collector, light, translucent)
        draw("body", light)
        draw("lights", LightCoordsUtil.FULL_BRIGHT)
        val spin = state.wheelRotation
        for ((z, steering) in listOf(-2.4f to state.steering, 0f to 0f, 2.4f to -state.steering)) for (left in listOf(false, true)) {
            pose.pushPose()
            pose.translate(if (left) -2f else 2f, 0.8f, z)
            pose.rotateDegrees(Axis.YP, steering + if (left) 180f else 0f)
            draw("fork", light)
            pose.rotateDegrees(Axis.XP, if (left) -spin else spin)
            draw("wheel", light)
            pose.popPose()
        }
        pose.pushPose()
        pose.translate(-0.95f, 5f, -1f)
        pose.rotateDegrees(Axis.YP, state.ageInTicks * 1.5f)
        pose.rotateDegrees(Axis.XP, -30f)
        draw("dish", light)
        pose.popPose()
        draw("glass", light, translucent = true)
    }
}
