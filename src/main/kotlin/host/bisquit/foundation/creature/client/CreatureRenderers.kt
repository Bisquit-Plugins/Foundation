package host.bisquit.foundation.creature.client

import com.mojang.blaze3d.vertex.PoseStack
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.creature.AlienVillager
import host.bisquit.foundation.creature.AstroWolf
import net.minecraft.client.model.animal.wolf.AdultWolfModel
import net.minecraft.client.model.animal.wolf.WolfModel
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.entity.MobRenderer
import net.minecraft.client.renderer.entity.layers.RenderLayer
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.util.CommonColors

internal class AlienVillagerRenderer(context: EntityRendererProvider.Context) :
    MobRenderer<AlienVillager, LivingEntityRenderState, AlienVillagerModel>(context, AlienVillagerModel(context.bakeLayer(CreatureClient.ALIEN)), 0.5f) {
    override fun getTextureLocation(state: LivingEntityRenderState) = TEXTURE
    override fun createRenderState() = LivingEntityRenderState()
    override fun scale(state: LivingEntityRenderState, pose: PoseStack) {
        val scale = if (state.isBaby) 0.46875f else 0.9375f
        pose.scale(scale, scale, scale)
    }

    private companion object {
        val TEXTURE = Foundation.id("textures/model/villager.png")
    }
}

internal class AstroWolfRenderer(context: EntityRendererProvider.Context) :
    MobRenderer<AstroWolf, AstroWolfRenderState, WolfModel>(context, AdultWolfModel(context.bakeLayer(CreatureClient.WOLF)), 0.5f) {
    private val adult = model
    private val baby = AdultWolfModel(context.bakeLayer(CreatureClient.WOLF_BABY))

    init {
        addLayer(AstroWolfCollarLayer(this))
        addLayer(AstroWolfGearLayer(this, AstroWolfGearModel(context.bakeLayer(CreatureClient.WOLF_GEAR))))
    }

    override fun createRenderState() = AstroWolfRenderState()

    override fun extractRenderState(entity: AstroWolf, state: AstroWolfRenderState, partialTicks: Float) {
        super.extractRenderState(entity, state, partialTicks)
        state.isAngry = entity.isAngry
        state.isSitting = entity.isInSittingPose
        state.tailAngle = entity.tailAngle
        state.headRollAngle = entity.getHeadRollAngle(partialTicks)
        state.shakeAnim = entity.getShakeAnim(partialTicks)
        state.collarColor = if (entity.isTame) entity.collarColor else null
        state.tame = entity.isTame
        state.hasMask = !entity.mask.isEmpty
        state.hasThermalSuit = !entity.thermalSuit.isEmpty
        state.hasTank = !entity.tank.isEmpty
    }

    override fun submit(state: AstroWolfRenderState, pose: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        model = if (state.isBaby) baby else adult
        super.submit(state, pose, collector, camera)
    }

    override fun getTextureLocation(state: AstroWolfRenderState) = Foundation.id("textures/model/" + when {
        state.tame && state.hasThermalSuit -> "astro_wolf_thermal.png"
        state.tame -> "astro_wolf_tame.png"
        state.isAngry -> "astro_wolf_angry.png"
        else -> "astro_wolf.png"
    })
}

private class AstroWolfCollarLayer(renderer: AstroWolfRenderer) : RenderLayer<AstroWolfRenderState, WolfModel>(renderer) {
    override fun submit(pose: PoseStack, collector: SubmitNodeCollector, light: Int, state: AstroWolfRenderState, yRot: Float, xRot: Float) {
        val collar = state.collarColor ?: return
        if (state.isInvisible) return
        collector.order(1).submitModel(parentModel, state, pose, TYPE, light, OverlayTexture.NO_OVERLAY,
            CommonColors.TEXTURE_TINT_COLORS.pick(collar), null, state.outlineColor)
    }

    private companion object {
        val TYPE = RenderTypes.entityCutout(Foundation.id("textures/model/astro_wolf_collar.png"))
    }
}

private class AstroWolfGearLayer(renderer: AstroWolfRenderer, private val gear: AstroWolfGearModel) :
    RenderLayer<AstroWolfRenderState, WolfModel>(renderer) {
    override fun submit(pose: PoseStack, collector: SubmitNodeCollector, light: Int, state: AstroWolfRenderState, yRot: Float, xRot: Float) {
        if (state.isInvisible) return
        collector.order(2).submitModel(gear, state, pose, TYPE, light, OverlayTexture.NO_OVERLAY, state.outlineColor)
    }

    private companion object {
        val TYPE = RenderTypes.entityTranslucent(Foundation.id("textures/model/astro_wolf.png"))
    }
}
