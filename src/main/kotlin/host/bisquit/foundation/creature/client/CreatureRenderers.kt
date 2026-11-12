package host.bisquit.foundation.creature.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.creature.AlienVillager
import host.bisquit.foundation.creature.AstroWolf
import host.bisquit.foundation.creature.Slimeling
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.entity.MobRenderer
import net.minecraft.client.renderer.entity.layers.RenderLayer
import net.minecraft.client.renderer.texture.OverlayTexture

internal class AlienVillagerRenderer(context: EntityRendererProvider.Context) :
    MobRenderer<AlienVillager, AlienVillagerModel>(context, AlienVillagerModel(context.bakeLayer(CreatureClient.ALIEN)), 0.5f) {
    override fun getTextureLocation(entity: AlienVillager) = Foundation.id("textures/model/villager.png")
    override fun scale(entity: AlienVillager, pose: PoseStack, partialTick: Float) {
        val scale = if (entity.isBaby) 0.46875f else 0.9375f
        pose.scale(scale, scale, scale)
    }
}

internal class SlimelingRenderer(context: EntityRendererProvider.Context) :
    MobRenderer<Slimeling, SlimelingModel>(context, SlimelingModel(context.bakeLayer(CreatureClient.SLIMELING)), 0.5f) {
    override fun getTextureLocation(entity: Slimeling) = Foundation.id("textures/model/slimeling/green.png")
    override fun scale(entity: Slimeling, pose: PoseStack, partialTick: Float) {
        pose.mulPose(Axis.YP.rotationDegrees(180f))
        val scale = entity.growthScale
        pose.scale(scale, scale, scale)
        pose.translate(0f, 1.1f, 0f)
    }
}

internal class AstroWolfRenderer(context: EntityRendererProvider.Context) :
    MobRenderer<AstroWolf, AstroWolfModel>(context, AstroWolfModel(context.bakeLayer(CreatureClient.WOLF)), 0.5f) {
    init {
        addLayer(AstroWolfCollarLayer(this))
        addLayer(AstroWolfGearLayer(this, AstroWolfGearModel(context.bakeLayer(CreatureClient.WOLF_GEAR))))
    }

    override fun getTextureLocation(entity: AstroWolf) = Foundation.id("textures/model/" + when {
        entity.isTame && !entity.thermalSuit.isEmpty -> "astro_wolf_thermal.png"
        entity.isTame -> "astro_wolf_tame.png"
        entity.isAngry -> "astro_wolf_angry.png"
        else -> "astro_wolf.png"
    })
    override fun getBob(entity: AstroWolf, partialTick: Float) = entity.tailAngle
}

private class AstroWolfCollarLayer(renderer: AstroWolfRenderer) : RenderLayer<AstroWolf, AstroWolfModel>(renderer) {
    override fun render(pose: PoseStack, buffer: MultiBufferSource, light: Int, entity: AstroWolf,
        swing: Float, amount: Float, partialTick: Float, age: Float, yaw: Float, pitch: Float) {
        if (entity.isTame && !entity.isInvisible) parentModel.renderToBuffer(pose,
            buffer.getBuffer(RenderType.entityCutoutNoCull(Foundation.id("textures/model/astro_wolf_collar.png"))),
            light, OverlayTexture.NO_OVERLAY, -0x1000000 or entity.collarColor.textureDiffuseColor)
    }
}

private class AstroWolfGearLayer(renderer: AstroWolfRenderer, private val gear: AstroWolfGearModel) : RenderLayer<AstroWolf, AstroWolfModel>(renderer) {
    override fun render(pose: PoseStack, buffer: MultiBufferSource, light: Int, entity: AstroWolf,
        swing: Float, amount: Float, partialTick: Float, age: Float, yaw: Float, pitch: Float) {
        if (entity.isInvisible) return
        gear.setupAnim(entity, swing, amount, age, yaw, pitch)
        gear.renderToBuffer(pose, buffer.getBuffer(RenderType.entityTranslucent(Foundation.id("textures/model/astro_wolf.png"))),
            light, OverlayTexture.NO_OVERLAY, -1)
    }
}
