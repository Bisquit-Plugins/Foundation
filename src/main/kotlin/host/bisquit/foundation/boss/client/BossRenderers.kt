package host.bisquit.foundation.boss.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.QuadInstance
import com.mojang.math.Axis
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.boss.Boss
import host.bisquit.foundation.boss.CreeperBoss
import host.bisquit.foundation.boss.SkeletonBoss
import host.bisquit.foundation.boss.SpiderQueen
import net.minecraft.client.Minecraft
import net.minecraft.client.model.EntityModel
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.entity.MobRenderer
import net.minecraft.client.renderer.entity.layers.RenderLayer
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.client.renderer.texture.TextureAtlas
import net.minecraft.client.resources.model.ModelBaker
import net.minecraft.client.resources.model.ModelDebugName
import net.minecraft.client.resources.model.ResolvableModel
import net.minecraft.client.resources.model.geometry.QuadCollection
import net.minecraft.client.resources.model.sprite.TextureSlots
import net.minecraft.client.renderer.block.dispatch.BlockModelRotation
import net.minecraft.util.context.ContextMap
import net.minecraft.world.item.ItemDisplayContext
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.neoforged.neoforge.client.model.obj.ObjGeometry
import net.neoforged.neoforge.client.model.obj.ObjLoader
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey
import net.neoforged.neoforge.client.model.standalone.UnbakedStandaloneModel

/** A boss drawn [size] times its model, spinning ever faster through its 200-tick death. */
open class BossRenderer<T : Boss, S : LivingEntityRenderState, M : EntityModel<in S>>(
    context: EntityRendererProvider.Context, model: M, texture: String, private val size: Float, shadow: Float,
    private val newState: () -> S,
) : MobRenderer<T, S, M>(context, model, shadow) {
    private val texture = Foundation.id("textures/model/$texture.png")
    override fun getTextureLocation(state: S) = texture
    override fun createRenderState() = newState()

    override fun scale(state: S, pose: PoseStack) {
        pose.scale(size, size, size)
        val ticks = state.deathTime
        if (ticks > 0) pose.rotateDegrees(Axis.YP, ticks * ticks / 5f)
    }
}

class SkeletonBossRenderer(context: EntityRendererProvider.Context) : BossRenderer<SkeletonBoss, SkeletonBossRenderState, SkeletonBossModel>(
    context, SkeletonBossModel(context.bakeLayer(BossClient.SKELETON)), "skeletonboss", 1.2f, 0.9f, ::SkeletonBossRenderState,
) {
    private val bow by lazy { ItemStack(Items.BOW) }

    init { addLayer(Bows()) }

    override fun extractRenderState(entity: SkeletonBoss, state: SkeletonBossRenderState, partialTicks: Float) {
        super.extractRenderState(entity, state, partialTicks)
        state.throwing = entity.throwTimer + entity.postThrowDelay
        state.attackTime = entity.getSwingAnimation(partialTicks)
        state.riding = entity.isPassenger
        itemModelResolver.updateForLiving(state.leftBow, bow, ItemDisplayContext.THIRD_PERSON_LEFT_HAND, entity)
        itemModelResolver.updateForLiving(state.rightBow, bow, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, entity)
    }

    private inner class Bows : RenderLayer<SkeletonBossRenderState, SkeletonBossModel>(this@SkeletonBossRenderer) {
        override fun submit(pose: PoseStack, collector: SubmitNodeCollector, light: Int, state: SkeletonBossRenderState, yRot: Float, xRot: Float) {
            if (state.throwing != 0) return
            for (right in listOf(false, true)) {
                pose.pushPose()
                (if (right) parentModel.rightArm else parentModel.leftArm).translateAndRotate(pose)
                if (right) {
                    pose.rotateDegrees(Axis.XP, -90f)
                    pose.rotateDegrees(Axis.YP, 180f)
                    pose.translate(0.05f, 0.125f, -1.525f)
                } else pose.translate(0.025f, 1.525f, -0.125f)
                (if (right) state.rightBow else state.leftBow).submit(pose, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor)
                pose.popPose()
            }
        }
    }
}

class CreeperBossRenderer(context: EntityRendererProvider.Context) : BossRenderer<CreeperBoss, CreeperBossRenderState, CreeperBossModel>(
    context, CreeperBossModel(context.bakeLayer(BossClient.CREEPER)), "creeper", 4f, 1f, ::CreeperBossRenderState,
) {
    override fun extractRenderState(entity: CreeperBoss, state: CreeperBossRenderState, partialTicks: Float) {
        super.extractRenderState(entity, state, partialTicks)
        state.headsRemaining = entity.headsRemaining
    }
}

class SpiderQueenRenderer(context: EntityRendererProvider.Context) : BossRenderer<SpiderQueen, SpiderQueenRenderState, SpiderQueenModel>(
    context, SpiderQueenModel(context.bakeLayer(BossClient.QUEEN)), "spider_queen", 1.5f, 1f, ::SpiderQueenRenderState,
) {
    override fun affectedByCulling(entity: SpiderQueen) = false

    override fun extractRenderState(entity: SpiderQueen, state: SpiderQueenRenderState, partialTicks: Float) {
        super.extractRenderState(entity, state, partialTicks)
        state.burrowed = entity.burrowedCount >= 0
    }

    override fun scale(state: SpiderQueenRenderState, pose: PoseStack) {
        if (state.burrowed) {
            pose.rotateDegrees(Axis.ZP, 180f)
            pose.translate(0f, state.boundingBoxHeight, 0f)
        }
        super.scale(state, pose)
    }

    override fun submit(state: SpiderQueenRenderState, pose: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        super.submit(state, pose, collector, camera)
        if (!state.burrowed) return
        pose.pushPose()
        pose.translate(0f, 0.8f, 0f)
        pose.scale(1.4f, 1.5f, 1.4f)
        QueenWeb.submit(pose, collector, state.lightCoords)
        pose.scale(1.05f, 1.1f, 1.05f)
        pose.rotateDegrees(Axis.YP, 192.5f)
        QueenWeb.submit(pose, collector, state.lightCoords)
        pose.popPose()
    }
}

/** The OBJ web cocoon around a burrowed queen, baked on each resource reload as a standalone model. */
internal object QueenWeb {
    val KEY = StandaloneModelKey<QuadCollection> { "foundation:spider_queen_web" }
    private val TYPE = RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS)
    private val instance = QuadInstance()

    val unbaked = object : UnbakedStandaloneModel<QuadCollection> {
        override fun resolveDependencies(resolver: ResolvableModel.Resolver) {}
        override fun bake(baker: ModelBaker, name: ModelDebugName): QuadCollection {
            val slots = TextureSlots.Resolver()
                .addLast(TextureSlots.Data.Builder().addTexture("foundation:block/web", net.minecraft.client.resources.model.sprite.Material(Foundation.id("block/web"))).build())
                .resolve(name)
            return ObjLoader.INSTANCE.loadGeometry(ObjGeometry.Settings(Foundation.id("models/obj/web.obj"), false, false, true, false, null))
                .bake(slots, baker, BlockModelRotation.IDENTITY, name, ContextMap.EMPTY)
        }
    }

    fun submit(pose: PoseStack, collector: SubmitNodeCollector, light: Int) {
        val quads = Minecraft.getInstance().modelManager.getStandaloneModel(KEY)?.all ?: return
        collector.submitCustomGeometry(pose, TYPE) { at, buffer ->
            instance.setLightCoords(light)
            quads.forEach { buffer.putBakedQuad(at, it, instance) }
        }
    }
}
