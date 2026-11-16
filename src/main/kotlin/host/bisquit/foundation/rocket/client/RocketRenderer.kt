package host.bisquit.foundation.rocket.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.rocket.RocketEntity
import host.bisquit.foundation.rocket.RocketTier
import host.bisquit.foundation.vehicle.client.VehicleObjModels
import net.minecraft.client.renderer.LightTexture
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.culling.Frustum
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.resources.ResourceLocation
import net.minecraft.util.Mth
import org.joml.Vector3f

/**
 * Draws each tier's model turned by the rocket's yaw and pitch, shaking while it burns as in 1.12. The groups come
 * from tools/rockets/rocketkit.py: the beacon blinks, and the engines' glow shows while they run.
 */
internal class RocketRenderer(context: EntityRendererProvider.Context) : EntityRenderer<RocketEntity>(context) {
    override fun getTextureLocation(rocket: RocketEntity): ResourceLocation = Foundation.id("textures/model/${rocket.model}.png")

    /** Boosters, fins and legs reach past the hitbox. */
    override fun shouldRender(rocket: RocketEntity, camera: Frustum, x: Double, y: Double, z: Double) =
        rocket.shouldRender(x, y, z) && camera.isVisible(rocket.boundingBox.inflate(2.0, 1.5, 2.0))

    override fun render(rocket: RocketEntity, entityYaw: Float, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int) {
        val tier = rocket.tier
        shadowRadius = tier.width * 0.75f
        pose.pushPose()
        pose.mulPose(Axis.YP.rotationDegrees(180f - Mth.lerp(partialTick, rocket.yRotO, rocket.yRot)))
        pose.mulPose(Axis.ZP.rotationDegrees(-Mth.lerp(partialTick, rocket.xRotO, rocket.xRot)))
        val roll = (if (tier == RocketTier.TIER_1) rocket.rollAmplitude.toFloat() else rocket.rollAmplitude / 3f) - partialTick
        if (roll > 0 && !rocket.unmanned) {
            val strength = if (rocket.launched) (5 - rocket.countdown / 85) / 10f else 0.3f
            val angle = Mth.sin(roll) * roll * strength * partialTick
            pose.mulPose(Axis.XP.rotationDegrees(angle))
            pose.mulPose(Axis.of(DIAGONAL).rotationDegrees(angle))
        }
        val model = rocket.model
        val groups = VehicleObjModels.groups(model)
        fun draw(group: String, light: Int, translucent: Boolean = false) {
            if (group in groups) VehicleObjModels.draw(model, group, pose, buffers, light, translucent)
        }
        draw("body", light)
        draw("lights", LightTexture.FULL_BRIGHT)
        draw("beacon", if (rocket.tickCount / 10 % 2 == 0) LightTexture.FULL_BRIGHT else light)
        if (rocket.burning) draw("burn", LightTexture.FULL_BRIGHT)
        draw("glass", light, translucent = true)
        pose.popPose()
        super.render(rocket, entityYaw, partialTick, pose, buffers, light)
    }

    private companion object {
        val DIAGONAL: Vector3f = Vector3f(1f, 0f, 1f).normalize()
    }
}
