package host.bisquit.foundation.rocket.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.rocket.RocketData
import host.bisquit.foundation.rocket.RocketEntity
import host.bisquit.foundation.rocket.RocketTier
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.Sheets
import net.minecraft.client.renderer.RenderType
import net.minecraft.util.RandomSource
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.client.resources.model.ModelResourceLocation
import net.minecraft.resources.ResourceLocation
import net.minecraft.util.Mth
import net.minecraft.world.inventory.InventoryMenu
import net.neoforged.neoforge.client.model.data.ModelData
import org.joml.Vector3f

/** Draws each tier's OBJ model turned by the rocket's yaw and pitch, shaking while it burns as in 1.12. */
internal class RocketRenderer(context: EntityRendererProvider.Context) : EntityRenderer<RocketEntity>(context) {
    private val tier1 = context.bakeLayer(Tier1RocketModel.LAYER)

    @Suppress("TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS")
    override fun render(rocket: RocketEntity, entityYaw: Float, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int) {
        val tier = rocket.tier
        if (tier == RocketTier.TIER_1) return renderTier1(rocket, entityYaw, partialTick, pose, buffers, light)
        val model = tier.model
        shadowRadius = when (tier) { RocketTier.CARGO -> 0.5f; RocketTier.TIER_1 -> 0.9f; else -> 2f }
        pose.pushPose()
        pose.mulPose(Axis.YP.rotationDegrees(180f - Mth.lerp(partialTick, rocket.yRotO, rocket.yRot)))
        pose.mulPose(Axis.ZP.rotationDegrees(-Mth.lerp(partialTick, rocket.xRotO, rocket.xRot)))
        val roll = (if (tier == RocketTier.TIER_1) rocket.rollAmplitude.toFloat() else rocket.rollAmplitude / 3f) - partialTick
        if (roll > 0 && !tier.unmanned) {
            val strength = if (rocket.launched) (5 - rocket.countdown / 85) / 10f else 0.3f
            val angle = Mth.sin(roll) * roll * strength * partialTick
            pose.mulPose(Axis.XP.rotationDegrees(angle))
            pose.mulPose(Axis.of(DIAGONAL).rotationDegrees(angle))
        }
        pose.translate(0f, model.offsetY, 0f)
        pose.mulPose(Axis.YP.rotationDegrees(model.yaw))
        pose.scale(model.scale, model.scale, model.scale)
        val baked = Minecraft.getInstance().modelManager.getModel(ModelResourceLocation.standalone(RocketData.modelId(model)))
        Minecraft.getInstance().blockRenderer.modelRenderer.renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()), null, baked,
            1f, 1f, 1f, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null)
        if (tier == RocketTier.TIER_3) {
            val lamp = Minecraft.getInstance().modelManager.getModel(ModelResourceLocation.standalone(RocketData.tier3Light))
            val red = (Minecraft.getInstance().player?.tickCount ?: rocket.tickCount) / 10 % 2 == 0
            val consumer = buffers.getBuffer(RenderType.debugQuads())
            lamp.getQuads(null, null, RandomSource.create(42), ModelData.EMPTY, null).forEach { quad ->
                consumer.putBulkData(pose.last(), quad, if (red) 1f else 0f, if (red) 0f else 1f, 0f, 1f, light, OverlayTexture.NO_OVERLAY)
            }
        }
        pose.popPose()
        super.render(rocket, entityYaw, partialTick, pose, buffers, light)
    }

    /** The tier 1 rocket as RenderTier1Rocket drew it: raised 1.34, shaking about the base, the box model flipped into place. */
    private fun renderTier1(rocket: RocketEntity, entityYaw: Float, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int) {
        pose.pushPose()
        pose.mulPose(Axis.YP.rotationDegrees(180f - Mth.lerp(partialTick, rocket.yRotO, rocket.yRot)))
        pose.mulPose(Axis.ZP.rotationDegrees(-Mth.lerp(partialTick, rocket.xRotO, rocket.xRot)))
        pose.translate(0f, 1.34f, 0f)
        val roll = rocket.rollAmplitude.toFloat() - partialTick
        if (roll > 0) {
            val angle = Mth.sin(roll) * roll * (if (rocket.launched) (5 - rocket.countdown / 85) / 10f else 0.3f) * partialTick
            pose.mulPose(Axis.XP.rotationDegrees(angle))
            pose.mulPose(Axis.of(DIAGONAL).rotationDegrees(angle))
        }
        pose.scale(-1f, -1f, 1f)
        tier1.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(Tier1RocketModel.TEXTURE)), light, OverlayTexture.NO_OVERLAY)
        pose.popPose()
        super.render(rocket, entityYaw, partialTick, pose, buffers, light)
    }

    override fun getTextureLocation(rocket: RocketEntity): ResourceLocation = InventoryMenu.BLOCK_ATLAS

    private companion object {
        val DIAGONAL: Vector3f = Vector3f(1f, 0f, 1f).normalize()
    }
}
