package host.bisquit.foundation.mob.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.mob.*
import net.minecraft.client.model.EntityModel
import net.minecraft.client.model.HumanoidModel
import net.minecraft.client.model.geom.ModelLayers
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.entity.*
import net.minecraft.client.renderer.entity.layers.EnergySwirlLayer
import net.minecraft.client.renderer.entity.layers.EyesLayer
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer
import net.minecraft.resources.ResourceLocation
import net.minecraft.util.Mth
import net.minecraft.world.entity.Mob
import net.minecraft.world.phys.Vec3
import net.minecraft.util.RandomSource

internal open class ScaledMobRenderer<T : Mob, M : EntityModel<T>>(
    context: EntityRendererProvider.Context,
    model: M,
    texture: String,
    shadow: Float,
    private val modelScale: Float = 1f,
    private val deathRotation: Float = 90f,
) : MobRenderer<T, M>(context, model, shadow) {
    private val texture = Foundation.id("textures/model/$texture.png")
    override fun getTextureLocation(entity: T) = texture
    override fun scale(entity: T, pose: PoseStack, partialTick: Float) = pose.scale(modelScale, modelScale, modelScale)
    override fun getFlipDegrees(entity: T) = deathRotation
}

internal class EvolvedZombieRenderer(context: EntityRendererProvider.Context) :
    HumanoidMobRenderer<EvolvedZombie, EvolvedZombieModel>(context, EvolvedZombieModel(context.bakeLayer(MobClient.ZOMBIE)), 0.5f) {
    init {
        addLayer(HumanoidArmorLayer(this,
            HumanoidModel<EvolvedZombie>(context.bakeLayer(ModelLayers.ZOMBIE_INNER_ARMOR)),
            HumanoidModel<EvolvedZombie>(context.bakeLayer(ModelLayers.ZOMBIE_OUTER_ARMOR)), context.modelManager))
    }
    override fun getTextureLocation(entity: EvolvedZombie) = Foundation.id("textures/model/zombie.png")
    override fun scale(entity: EvolvedZombie, pose: PoseStack, partialTick: Float) = pose.scale(1.2f, 1.2f, 1.2f)
}

internal class EvolvedSkeletonRenderer(context: EntityRendererProvider.Context) :
    HumanoidMobRenderer<EvolvedSkeleton, EvolvedSkeletonModel>(context, EvolvedSkeletonModel(context.bakeLayer(MobClient.SKELETON)), 0.6f) {
    init {
        addLayer(HumanoidArmorLayer(this,
            HumanoidModel<EvolvedSkeleton>(context.bakeLayer(ModelLayers.SKELETON_INNER_ARMOR)),
            HumanoidModel<EvolvedSkeleton>(context.bakeLayer(ModelLayers.SKELETON_OUTER_ARMOR)), context.modelManager))
    }
    override fun getTextureLocation(entity: EvolvedSkeleton) = Foundation.id("textures/model/skeleton.png")
    override fun scale(entity: EvolvedSkeleton, pose: PoseStack, partialTick: Float) = pose.scale(1.2f, 1.2f, 1.2f)
}

internal class EvolvedSpiderRenderer(context: EntityRendererProvider.Context) :
    ScaledMobRenderer<EvolvedSpider, EvolvedSpiderModel>(context, EvolvedSpiderModel(context.bakeLayer(MobClient.SPIDER)), "spider", 1f, 1.2f, 180f) {
    init {
        addLayer(object : EyesLayer<EvolvedSpider, EvolvedSpiderModel>(this) {
            override fun renderType() = RenderType.eyes(Foundation.id("textures/model/spider_eyes.png"))
        })
    }
}

internal class EvolvedCreeperRenderer(context: EntityRendererProvider.Context) :
    ScaledMobRenderer<EvolvedCreeper, EvolvedCreeperModel>(context, EvolvedCreeperModel(context.bakeLayer(MobClient.CREEPER)), "creeper", 0.5f) {
    init {
        val power = EvolvedCreeperModel(context.bakeLayer(MobClient.CREEPER_POWER))
        addLayer(object : EnergySwirlLayer<EvolvedCreeper, EvolvedCreeperModel>(this) {
            override fun xOffset(age: Float) = age * 0.01f
            override fun getTextureLocation() = ResourceLocation.withDefaultNamespace("textures/entity/creeper/creeper_armor.png")
            override fun model() = power
        })
    }

    override fun scale(entity: EvolvedCreeper, pose: PoseStack, partialTick: Float) {
        var swell = entity.getSwelling(partialTick)
        val pulse = 1f + Mth.sin(swell * 100f) * swell * 0.01f
        swell = swell.coerceIn(0f, 1f).let { it * it * it * it }
        val width = 0.2f + (1f + swell * 0.4f) * pulse
        val height = 0.2f + (1f + swell * 0.1f) / pulse
        pose.scale(width, height, width)
        pose.translate(0f, 0.125f, 0f)
    }

    override fun getWhiteOverlayProgress(entity: EvolvedCreeper, partialTick: Float): Float {
        val swell = entity.getSwelling(partialTick)
        return if ((swell * 10f).toInt() % 2 == 0) 0f else (swell * 0.2f).coerceIn(0f, 1f)
    }
}

internal class EvolvedEndermanRenderer(context: EntityRendererProvider.Context) :
    ScaledMobRenderer<EvolvedEnderman, EvolvedEndermanModel>(context, EvolvedEndermanModel(context.bakeLayer(MobClient.ENDERMAN)), "evolved_enderman", 0.5f) {
    private val random = RandomSource.create()
    init {
        addLayer(object : EyesLayer<EvolvedEnderman, EvolvedEndermanModel>(this) {
            override fun renderType() = RenderType.eyes(Foundation.id("textures/model/evolved_enderman_eyes.png"))
        })
        addLayer(EvolvedCarriedBlockLayer(this, context.blockRenderDispatcher))
    }
    override fun getRenderOffset(entity: EvolvedEnderman, partialTick: Float) =
        if (entity.isCreepy) Vec3(random.nextGaussian() * 0.02, 0.0, random.nextGaussian() * 0.02) else super.getRenderOffset(entity, partialTick)
}

internal class EvolvedWitchRenderer(context: EntityRendererProvider.Context) :
    ScaledMobRenderer<EvolvedWitch, EvolvedWitchModel>(context, EvolvedWitchModel(context.bakeLayer(MobClient.WITCH)), "evolved_witch", 0.5f, 0.9375f) {
    init { addLayer(EvolvedWitchItemLayer(this, context.itemInHandRenderer)) }
}

internal class JuicerRenderer(context: EntityRendererProvider.Context) :
    ScaledMobRenderer<Juicer, JuicerModel>(context, JuicerModel(context.bakeLayer(MobClient.JUICER)), "juicer", 0.5f) {
    override fun scale(entity: Juicer, pose: PoseStack, partialTick: Float) {
        if (entity.hanging) pose.mulPose(Axis.XP.rotationDegrees(180f))
        pose.translate(0f, if (entity.hanging) 1.8f else 1.3f, 0f)
    }
}
