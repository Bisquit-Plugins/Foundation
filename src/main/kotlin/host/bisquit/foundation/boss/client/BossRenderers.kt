package host.bisquit.foundation.boss.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.boss.Boss
import host.bisquit.foundation.boss.SkeletonBoss
import host.bisquit.foundation.boss.SpiderQueen
import net.minecraft.client.Minecraft
import net.minecraft.client.model.EntityModel
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.entity.MobRenderer
import net.minecraft.client.renderer.entity.layers.RenderLayer
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.world.item.ItemDisplayContext
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.neoforged.neoforge.client.model.geometry.StandaloneGeometryBakingContext
import net.neoforged.neoforge.client.model.obj.ObjLoader
import net.neoforged.neoforge.client.model.obj.ObjModel
import net.neoforged.neoforge.client.model.renderable.CompositeRenderable

open class BossRenderer<T : Boss, M : EntityModel<T>>(
    context: EntityRendererProvider.Context, model: M, texture: String, private val size: Float, shadow: Float,
) : MobRenderer<T, M>(context, model, shadow) {
    private val texture = Foundation.id("textures/model/$texture.png")
    override fun getTextureLocation(entity: T) = texture
    override fun scale(entity: T, pose: PoseStack, partial: Float) {
        pose.scale(size, size, size)
        val ticks = entity.deathTime.toFloat()
        if (ticks > 0) pose.mulPose(Axis.YP.rotationDegrees((ticks * ticks + (2 * ticks - 1) * partial) / 5f))
    }
}

class SkeletonBossRenderer(context: EntityRendererProvider.Context) : BossRenderer<SkeletonBoss, SkeletonBossModel>(
    context, SkeletonBossModel(context.bakeLayer(BossClient.SKELETON)), "skeletonboss", 1.2f, 0.9f,
) {
    init { addLayer(Bows()) }

    private inner class Bows : RenderLayer<SkeletonBoss, SkeletonBossModel>(this@SkeletonBossRenderer) {
        override fun render(pose: PoseStack, buffers: MultiBufferSource, light: Int, entity: SkeletonBoss,
            swing: Float, amount: Float, partial: Float, age: Float, yaw: Float, pitch: Float) {
            if (entity.throwTimer + entity.postThrowDelay != 0) return
            for (right in listOf(false, true)) {
                pose.pushPose()
                (if (right) parentModel.rightArm else parentModel.leftArm).translateAndRotate(pose)
                if (right) {
                    pose.mulPose(Axis.XP.rotationDegrees(-90f))
                    pose.mulPose(Axis.YP.rotationDegrees(180f))
                    pose.translate(0.05f, 0.125f, -1.525f)
                } else pose.translate(0.025f, 1.525f, -0.125f)
                Minecraft.getInstance().entityRenderDispatcher.itemInHandRenderer.renderItem(entity, ItemStack(Items.BOW),
                    if (right) ItemDisplayContext.THIRD_PERSON_RIGHT_HAND else ItemDisplayContext.THIRD_PERSON_LEFT_HAND,
                    false, pose, buffers, light)
                pose.popPose()
            }
        }
    }
}

class SpiderQueenRenderer(context: EntityRendererProvider.Context) : BossRenderer<SpiderQueen, SpiderQueenModel>(
    context, SpiderQueenModel(context.bakeLayer(BossClient.QUEEN)), "spider_queen", 1.5f, 1f,
) {
    override fun scale(entity: SpiderQueen, pose: PoseStack, partial: Float) {
        if (entity.burrowedCount >= 0) {
            pose.mulPose(Axis.ZP.rotationDegrees(180f))
            pose.translate(0f, entity.bbHeight, 0f)
        }
        super.scale(entity, pose, partial)
    }

    override fun render(entity: SpiderQueen, yaw: Float, partial: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int) {
        super.render(entity, yaw, partial, pose, buffers, light)
        if (entity.burrowedCount < 0) return
        pose.pushPose()
        pose.translate(0f, 0.8f, 0f)
        pose.scale(1.4f, 1.5f, 1.4f)
        QueenWeb.render(pose, buffers, light, partial)
        pose.scale(1.05f, 1.1f, 1.05f)
        pose.mulPose(Axis.YP.rotationDegrees(192.5f))
        QueenWeb.render(pose, buffers, light, partial)
        pose.popPose()
    }
}

internal object QueenWeb {
    private var model: CompositeRenderable? = null
    fun reload() {
        model = ObjLoader.INSTANCE.loadModel(ObjModel.ModelSettings(Foundation.id("models/obj/web.obj"),
            false, false, true, false, null)).bakeRenderable(StandaloneGeometryBakingContext.INSTANCE)
    }
    fun render(pose: PoseStack, buffers: MultiBufferSource, light: Int, partial: Float) {
        model?.render(pose, buffers, RenderType::entityTranslucent, light, OverlayTexture.NO_OVERLAY,
            partial, CompositeRenderable.Transforms.EMPTY)
    }
}
