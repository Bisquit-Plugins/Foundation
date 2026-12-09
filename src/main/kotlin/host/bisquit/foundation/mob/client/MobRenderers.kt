package host.bisquit.foundation.mob.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.mob.*
import net.minecraft.client.model.EntityModel
import net.minecraft.client.model.HumanoidModel
import net.minecraft.client.model.geom.ModelLayerLocation
import net.minecraft.client.model.geom.ModelLayers
import net.minecraft.client.model.monster.enderman.EndermanModel
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.entity.ArmorModelSet
import net.minecraft.client.renderer.entity.EndermanRenderer
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.entity.HumanoidMobRenderer
import net.minecraft.client.renderer.entity.MobRenderer
import net.minecraft.client.renderer.entity.layers.CarriedBlockLayer
import net.minecraft.client.renderer.entity.layers.EnergySwirlLayer
import net.minecraft.client.renderer.entity.layers.EyesLayer
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer
import net.minecraft.client.renderer.entity.state.CreeperRenderState
import net.minecraft.client.renderer.entity.state.EndermanRenderState
import net.minecraft.client.renderer.entity.state.HoldingEntityRenderState
import net.minecraft.client.renderer.entity.state.HumanoidRenderState
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.core.component.DataComponents
import net.minecraft.resources.Identifier
import net.minecraft.util.RandomSource
import net.minecraft.world.entity.HumanoidArm
import net.minecraft.world.entity.Mob
import net.minecraft.world.item.ItemDisplayContext
import net.minecraft.world.item.Items
import net.minecraft.world.phys.Vec3
import kotlin.math.sin

/** A mob drawn with one texture of ours, scaled by [modelScale] and falling [deathRotation] degrees when it dies. */
internal open class ScaledMobRenderer<T : Mob, S : LivingEntityRenderState, M : EntityModel<in S>>(
    context: EntityRendererProvider.Context,
    model: M,
    texture: String,
    shadow: Float,
    private val newState: () -> S,
    private val modelScale: Float = 1f,
    private val deathRotation: Float = 90f,
) : MobRenderer<T, S, M>(context, model, shadow) {
    private val texture = Foundation.id("textures/model/$texture.png")
    override fun getTextureLocation(state: S) = texture
    override fun createRenderState() = newState()
    override fun scale(state: S, pose: PoseStack) = pose.scale(modelScale, modelScale, modelScale)
    override fun getFlipDegrees() = deathRotation
}

private fun humanoidArmor(context: EntityRendererProvider.Context, layers: ArmorModelSet<ModelLayerLocation>) =
    ArmorModelSet.bake(layers, context.modelSet) { HumanoidModel<HumanoidRenderState>(it) }

internal class EvolvedZombieRenderer(context: EntityRendererProvider.Context) :
    HumanoidMobRenderer<EvolvedZombie, HumanoidRenderState, HumanoidModel<HumanoidRenderState>>(context,
        EvolvedZombieModel(context.bakeLayer(MobClient.ZOMBIE)), EvolvedZombieModel(context.bakeLayer(MobClient.ZOMBIE_BABY)), 0.5f) {
    init {
        addLayer(HumanoidArmorLayer(this, humanoidArmor(context, ModelLayers.ZOMBIE_ARMOR), humanoidArmor(context, MobClient.ZOMBIE_BABY_ARMOR),
            context.equipmentRenderer))
    }
    override fun getTextureLocation(state: HumanoidRenderState) = Foundation.id("textures/model/zombie.png")
    override fun createRenderState() = HumanoidRenderState()
    override fun scale(state: HumanoidRenderState, pose: PoseStack) = pose.scale(1.2f, 1.2f, 1.2f)
}

internal class EvolvedSkeletonRenderer(context: EntityRendererProvider.Context) :
    HumanoidMobRenderer<EvolvedSkeleton, HumanoidRenderState, HumanoidModel<HumanoidRenderState>>(context,
        HumanoidModel(context.bakeLayer(MobClient.SKELETON)), 0.6f) {
    init { addLayer(HumanoidArmorLayer(this, humanoidArmor(context, ModelLayers.SKELETON_ARMOR), context.equipmentRenderer)) }
    override fun getArmPose(mob: EvolvedSkeleton, arm: HumanoidArm) = HumanoidModel.ArmPose.BOW_AND_ARROW
    override fun getTextureLocation(state: HumanoidRenderState) = Foundation.id("textures/model/skeleton.png")
    override fun createRenderState() = HumanoidRenderState()
    override fun scale(state: HumanoidRenderState, pose: PoseStack) = pose.scale(1.2f, 1.2f, 1.2f)
}

internal class EvolvedSpiderRenderer(context: EntityRendererProvider.Context) :
    ScaledMobRenderer<EvolvedSpider, LivingEntityRenderState, EvolvedSpiderModel>(context,
        EvolvedSpiderModel(context.bakeLayer(MobClient.SPIDER)), "spider", 1f, ::LivingEntityRenderState, 1.2f, 180f) {
    init {
        addLayer(object : EyesLayer<LivingEntityRenderState, EvolvedSpiderModel>(this) {
            override fun renderType() = SPIDER_EYES
        })
    }

    private companion object {
        val SPIDER_EYES = RenderTypes.eyes(Foundation.id("textures/model/spider_eyes.png"))
    }
}

internal class EvolvedCreeperRenderer(context: EntityRendererProvider.Context) :
    MobRenderer<EvolvedCreeper, CreeperRenderState, EvolvedCreeperModel>(context, EvolvedCreeperModel(context.bakeLayer(MobClient.CREEPER)), 0.5f) {
    private val adult = model
    private val baby = EvolvedCreeperModel(context.bakeLayer(MobClient.CREEPER_BABY))

    init {
        val power = EvolvedCreeperModel(context.bakeLayer(MobClient.CREEPER_POWER))
        val babyPower = EvolvedCreeperModel(context.bakeLayer(MobClient.CREEPER_POWER_BABY))
        addLayer(object : EnergySwirlLayer<CreeperRenderState, EvolvedCreeperModel>(this) {
            private var current = power
            override fun submit(pose: PoseStack, collector: SubmitNodeCollector, light: Int, state: CreeperRenderState, yRot: Float, xRot: Float) {
                current = if (state.isBaby) babyPower else power
                super.submit(pose, collector, light, state, yRot, xRot)
            }
            override fun isPowered(state: CreeperRenderState) = state.isPowered
            override fun xOffset(t: Float) = t * 0.01f
            override fun getTextureLocation(): Identifier = Identifier.withDefaultNamespace("textures/entity/creeper/creeper_armor.png")
            override fun model() = current
        })
    }

    override fun submit(state: CreeperRenderState, pose: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        model = if (state.isBaby) baby else adult
        super.submit(state, pose, collector, camera)
    }

    override fun getTextureLocation(state: CreeperRenderState) = TEXTURE
    override fun createRenderState() = CreeperRenderState()

    override fun extractRenderState(entity: EvolvedCreeper, state: CreeperRenderState, partialTicks: Float) {
        super.extractRenderState(entity, state, partialTicks)
        state.swelling = entity.getSwelling(partialTicks)
        state.isPowered = entity.isPowered
    }

    override fun scale(state: CreeperRenderState, pose: PoseStack) {
        var swell = state.swelling
        val pulse = 1f + sin(swell * 100f) * swell * 0.01f
        swell = swell.coerceIn(0f, 1f).let { it * it * it * it }
        val width = 0.2f + (1f + swell * 0.4f) * pulse
        val height = 0.2f + (1f + swell * 0.1f) / pulse
        pose.scale(width, height, width)
        pose.translate(0f, 0.125f, 0f)
    }

    override fun getWhiteOverlayProgress(state: CreeperRenderState): Float {
        val swell = state.swelling
        return if ((swell * 10f).toInt() % 2 == 0) 0f else (swell * 0.2f).coerceIn(0f, 1f)
    }

    private companion object {
        val TEXTURE = Foundation.id("textures/model/creeper.png")
    }
}

internal class EvolvedEndermanRenderer(context: EntityRendererProvider.Context) :
    MobRenderer<EvolvedEnderman, EndermanRenderState, EndermanModel<EndermanRenderState>>(context,
        EvolvedEndermanModel(context.bakeLayer(MobClient.ENDERMAN)), 0.5f) {
    private val random = RandomSource.create()
    private val blocks = context.blockModelResolver

    init {
        addLayer(object : EyesLayer<EndermanRenderState, EndermanModel<EndermanRenderState>>(this) {
            override fun renderType() = EYES
        })
        addLayer(CarriedBlockLayer(this))
    }

    override fun getTextureLocation(state: EndermanRenderState) = TEXTURE
    override fun createRenderState() = EndermanRenderState()

    override fun extractRenderState(entity: EvolvedEnderman, state: EndermanRenderState, partialTicks: Float) {
        super.extractRenderState(entity, state, partialTicks)
        HumanoidMobRenderer.extractHumanoidRenderState(entity, state, partialTicks, itemModelResolver)
        state.isCreepy = entity.isCreepy
        entity.carriedBlock?.let { blocks.update(state.carriedBlock, it, EndermanRenderer.BLOCK_DISPLAY_CONTEXT) } ?: state.carriedBlock.clear()
    }

    override fun getRenderOffset(state: EndermanRenderState): Vec3 =
        if (state.isCreepy) Vec3(random.nextGaussian() * 0.02, 0.0, random.nextGaussian() * 0.02) else super.getRenderOffset(state)

    private companion object {
        val TEXTURE = Foundation.id("textures/model/evolved_enderman.png")
        val EYES = RenderTypes.eyes(Foundation.id("textures/model/evolved_enderman_eyes.png"))
    }
}

internal class EvolvedWitchRenderer(context: EntityRendererProvider.Context) :
    ScaledMobRenderer<EvolvedWitch, EvolvedWitchRenderState, EvolvedWitchModel>(context,
        EvolvedWitchModel(context.bakeLayer(MobClient.WITCH)), "evolved_witch", 0.5f, ::EvolvedWitchRenderState, 0.9375f) {
    init { addLayer(EvolvedWitchItemLayer(this)) }

    override fun extractRenderState(entity: EvolvedWitch, state: EvolvedWitchRenderState, partialTicks: Float) {
        super.extractRenderState(entity, state, partialTicks)
        HoldingEntityRenderState.extractHoldingEntityRenderState(entity, state, itemModelResolver)
        val stack = entity.mainHandItem
        state.entityId = entity.id
        state.isHoldingItem = !stack.isEmpty
        state.isHoldingPotion = stack.`is`(Items.POTION)
        state.holdingBow = stack.`is`(Items.BOW)
        state.holdingTool = stack.has(DataComponents.TOOL)
        itemModelResolver.updateForLiving(state.handItem, stack, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, entity)
    }
}

internal class JuicerRenderer(context: EntityRendererProvider.Context) :
    ScaledMobRenderer<Juicer, JuicerRenderState, JuicerModel>(context, JuicerModel(context.bakeLayer(MobClient.JUICER)), "juicer", 0.5f,
        ::JuicerRenderState) {
    override fun extractRenderState(entity: Juicer, state: JuicerRenderState, partialTicks: Float) {
        super.extractRenderState(entity, state, partialTicks)
        state.hanging = entity.hanging
        state.aggressive = entity.isAggressive
    }

    override fun scale(state: JuicerRenderState, pose: PoseStack) {
        if (state.hanging) pose.rotateDegrees(Axis.XP, 180f)
        pose.translate(0f, if (state.hanging) 1.8f else 1.3f, 0f)
    }
}
