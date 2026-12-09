package host.bisquit.foundation.mob.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.entity.RenderLayerParent
import net.minecraft.client.renderer.entity.layers.RenderLayer
import net.minecraft.client.renderer.texture.OverlayTexture

/** The held item at the witch's nose, posed as 1.12 did for bows, tools and everything else. */
internal class EvolvedWitchItemLayer(parent: RenderLayerParent<EvolvedWitchRenderState, EvolvedWitchModel>) :
    RenderLayer<EvolvedWitchRenderState, EvolvedWitchModel>(parent) {
    override fun submit(pose: PoseStack, collector: SubmitNodeCollector, light: Int, state: EvolvedWitchRenderState, yRot: Float, xRot: Float) {
        if (state.handItem.isEmpty) return
        pose.pushPose()
        parentModel.nose.translateAndRotate(pose)
        pose.translate(-0.0625f, 0.53125f, 0.21875f)
        when {
            state.holdingBow -> {
                pose.translate(0f, 0.125f, -0.125f)
                pose.rotateDegrees(Axis.YP, -45f)
                pose.scale(0.625f, -0.625f, 0.625f)
                pose.rotateDegrees(Axis.XP, -100f)
                pose.rotateDegrees(Axis.YP, -20f)
            }
            state.holdingTool -> {
                pose.translate(0.0625f, 0.0625f, 0f)
                pose.scale(0.625f, -0.625f, 0.625f)
            }
            else -> {
                pose.translate(0.1875f, 0.1875f, 0f)
                pose.scale(0.875f, 0.875f, 0.875f)
                pose.rotateDegrees(Axis.ZP, -20f)
                pose.rotateDegrees(Axis.XP, -60f)
                pose.rotateDegrees(Axis.ZP, -30f)
            }
        }
        pose.rotateDegrees(Axis.XP, -15f)
        pose.rotateDegrees(Axis.ZP, 40f)
        state.handItem.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor)
        pose.popPose()
    }
}
