package host.bisquit.foundation.mob.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.mob.EvolvedEnderman
import host.bisquit.foundation.mob.EvolvedWitch
import net.minecraft.client.renderer.ItemInHandRenderer
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.block.BlockRenderDispatcher
import net.minecraft.client.renderer.entity.RenderLayerParent
import net.minecraft.client.renderer.entity.layers.RenderLayer
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.world.item.ItemDisplayContext
import net.minecraft.world.item.Items
import net.minecraft.world.item.TieredItem
import net.neoforged.neoforge.client.model.data.ModelData

internal class EvolvedCarriedBlockLayer(
    parent: RenderLayerParent<EvolvedEnderman, EvolvedEndermanModel>,
    private val blocks: BlockRenderDispatcher,
) : RenderLayer<EvolvedEnderman, EvolvedEndermanModel>(parent) {
    @Suppress("TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS")
    override fun render(pose: PoseStack, buffers: MultiBufferSource, light: Int, entity: EvolvedEnderman, swing: Float, amount: Float,
        partialTick: Float, age: Float, yaw: Float, pitch: Float) {
        val state = entity.carriedBlock ?: return
        pose.pushPose()
        pose.translate(0f, 0.6875f, -0.75f)
        pose.mulPose(Axis.XP.rotationDegrees(20f))
        pose.mulPose(Axis.YP.rotationDegrees(45f))
        pose.translate(0.25f, 0.1875f, 0.25f)
        pose.scale(-0.5f, -0.5f, 0.5f)
        blocks.renderSingleBlock(state, pose, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null)
        pose.popPose()
    }
}

internal class EvolvedWitchItemLayer(
    parent: RenderLayerParent<EvolvedWitch, EvolvedWitchModel>,
    private val items: ItemInHandRenderer,
) : RenderLayer<EvolvedWitch, EvolvedWitchModel>(parent) {
    override fun render(pose: PoseStack, buffers: MultiBufferSource, light: Int, entity: EvolvedWitch, swing: Float, amount: Float,
        partialTick: Float, age: Float, yaw: Float, pitch: Float) {
        val stack = entity.mainHandItem
        if (stack.isEmpty) return
        pose.pushPose()
        parentModel.nose.translateAndRotate(pose)
        pose.translate(-0.0625f, 0.53125f, 0.21875f)
        when {
            stack.`is`(Items.BOW) -> {
                pose.translate(0f, 0.125f, -0.125f)
                pose.mulPose(Axis.YP.rotationDegrees(-45f))
                pose.scale(0.625f, -0.625f, 0.625f)
                pose.mulPose(Axis.XP.rotationDegrees(-100f))
                pose.mulPose(Axis.YP.rotationDegrees(-20f))
            }
            stack.item is TieredItem -> {
                pose.translate(0.0625f, 0.0625f, 0f)
                pose.scale(0.625f, -0.625f, 0.625f)
            }
            else -> {
                pose.translate(0.1875f, 0.1875f, 0f)
                pose.scale(0.875f, 0.875f, 0.875f)
                pose.mulPose(Axis.ZP.rotationDegrees(-20f))
                pose.mulPose(Axis.XP.rotationDegrees(-60f))
                pose.mulPose(Axis.ZP.rotationDegrees(-30f))
            }
        }
        pose.mulPose(Axis.XP.rotationDegrees(-15f))
        pose.mulPose(Axis.ZP.rotationDegrees(40f))
        items.renderItem(entity, stack, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, false, pose, buffers, light)
        pose.popPose()
    }
}
