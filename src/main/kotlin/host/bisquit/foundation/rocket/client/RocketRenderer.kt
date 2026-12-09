package host.bisquit.foundation.rocket.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.rocket.RocketEntity
import host.bisquit.foundation.rocket.RocketTier
import host.bisquit.foundation.vehicle.client.VehicleObjModels
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.entity.state.EntityRenderState
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.util.LightCoordsUtil
import net.minecraft.util.Mth
import net.minecraft.world.phys.AABB
import org.joml.Vector3f

internal class RocketRenderState : EntityRenderState() {
    var model = RocketTier.TIER_1.model
    var tier = RocketTier.TIER_1
    var yRot = 0f
    var xRot = 0f
    /** The sway angle of a hit or burning rocket, 0 when still. */
    var sway = 0f
    var burning = false
    var beaconLit = false
}

/**
 * Draws each tier's model turned by the rocket's yaw and pitch, shaking while it burns as in 1.12. The groups come
 * from tools/rockets/rocketkit.py: the beacon blinks, and the engines' glow shows while they run.
 */
internal class RocketRenderer(context: EntityRendererProvider.Context) : EntityRenderer<RocketEntity, RocketRenderState>(context) {
    override fun createRenderState() = RocketRenderState()

    override fun extractRenderState(rocket: RocketEntity, state: RocketRenderState, partialTicks: Float) {
        super.extractRenderState(rocket, state, partialTicks)
        val tier = rocket.tier
        state.model = rocket.model
        state.tier = tier
        state.yRot = rocket.getYRot(partialTicks)
        state.xRot = rocket.getXRot(partialTicks)
        val roll = (if (tier == RocketTier.TIER_1) rocket.rollAmplitude.toFloat() else rocket.rollAmplitude / 3f) - partialTicks
        state.sway = if (roll > 0 && !rocket.unmanned) {
            val strength = if (rocket.launched) (5 - rocket.countdown / 85) / 10f else 0.3f
            Mth.sin(roll.toDouble()) * roll * strength * partialTicks
        } else 0f
        state.burning = rocket.burning
        state.beaconLit = rocket.tickCount / 10 % 2 == 0
    }

    override fun getShadowRadius(state: RocketRenderState) = state.tier.width * 0.75f

    /** Boosters, fins and legs reach past the hitbox. */
    override fun getBoundingBoxForCulling(rocket: RocketEntity, partialTicks: Float): AABB =
        super.getBoundingBoxForCulling(rocket, partialTicks).inflate(2.0, 1.5, 2.0)

    override fun submit(state: RocketRenderState, pose: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        pose.pushPose()
        pose.rotateDegrees(Axis.YP, 180f - state.yRot)
        pose.rotateDegrees(Axis.ZP, -state.xRot)
        if (state.sway != 0f) {
            pose.rotateDegrees(Axis.XP, state.sway)
            pose.rotateDegrees(Axis.of(DIAGONAL), state.sway)
        }
        val model = state.model
        val groups = VehicleObjModels.groups(model)
        val light = state.lightCoords
        fun draw(group: String, light: Int, translucent: Boolean = false) {
            if (group in groups) VehicleObjModels.draw(model, group, pose, collector, light, translucent)
        }
        draw("body", light)
        draw("lights", LightCoordsUtil.FULL_BRIGHT)
        draw("beacon", if (state.beaconLit) LightCoordsUtil.FULL_BRIGHT else light)
        if (state.burning) draw("burn", LightCoordsUtil.FULL_BRIGHT)
        draw("glass", light, translucent = true)
        pose.popPose()
        super.submit(state, pose, collector, camera)
    }

    private companion object {
        val DIAGONAL: Vector3f = Vector3f(1f, 0f, 1f).normalize()
    }
}
