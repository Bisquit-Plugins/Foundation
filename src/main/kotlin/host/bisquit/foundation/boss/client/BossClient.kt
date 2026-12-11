package host.bisquit.foundation.boss.client

import host.bisquit.foundation.core.client.ClientRegistration
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.boss.BlazeBoss
import host.bisquit.foundation.boss.BossFeature
import host.bisquit.foundation.boss.GhastBoss
import host.bisquit.foundation.boss.TntProjectile
import host.bisquit.foundation.boss.WebShot
import net.minecraft.client.model.geom.ModelLayerLocation
import net.minecraft.client.model.geom.builders.MeshTransformer
import net.minecraft.client.model.monster.blaze.BlazeModel
import net.minecraft.client.model.monster.ghast.GhastModel
import net.minecraft.client.renderer.entity.state.GhastRenderState
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.EntityRenderersEvent
import net.neoforged.neoforge.client.event.ModelEvent

object BossClient {
    val SKELETON = ModelLayerLocation(Foundation.id("evolved_skeleton_boss"), "main")
    val CREEPER = ModelLayerLocation(Foundation.id("evolved_creeper_boss"), "main")
    val QUEEN = ModelLayerLocation(Foundation.id("spider_queen"), "main")
    val BLAZE = ModelLayerLocation(Foundation.id("blaze_boss"), "main")
    val GHAST = ModelLayerLocation(Foundation.id("ghast_boss"), "main")

    fun register(bus: IEventBus) {
        bus.addListener { event: EntityRenderersEvent.RegisterLayerDefinitions ->
            event.registerLayerDefinition(SKELETON, BossGeometry::skeleton)
            event.registerLayerDefinition(CREEPER, BossGeometry::creeper)
            event.registerLayerDefinition(QUEEN, BossGeometry::queen)
            event.registerLayerDefinition(BLAZE, BlazeModel::createBodyLayer)
            // Vanilla bakes the ghast's 4.5x scale into its layer; the boss renderer applies its own size.
            event.registerLayerDefinition(GHAST) { GhastModel.createBodyLayer().apply(MeshTransformer.scaling(1 / 4.5f)) }
        }
        ClientRegistration.renderers(bus) { event ->
            event.registerEntityRenderer(BossFeature.SKELETON.get(), ::SkeletonBossRenderer)
            event.registerEntityRenderer(BossFeature.CREEPER.get(), ::CreeperBossRenderer)
            event.registerEntityRenderer(BossFeature.QUEEN.get(), ::SpiderQueenRenderer)
            event.registerEntityRenderer(BossFeature.BLAZE.get()) { context ->
                BossRenderer<BlazeBoss, LivingEntityRenderState, BlazeModel>(context, BlazeModel(context.bakeLayer(BLAZE)), "boss_blaze", 4f, 4f,
                    ::LivingEntityRenderState)
            }
            event.registerEntityRenderer(BossFeature.GHAST.get()) { context ->
                BossRenderer<GhastBoss, GhastRenderState, GhastModel>(context, GhastModel(context.bakeLayer(GHAST)), "boss_ghast", 4f, 3f,
                    ::GhastRenderState)
            }
            event.registerEntityRenderer(BossFeature.TNT.get()) { BlockProjectileRenderer<TntProjectile>(it, false) }
            event.registerEntityRenderer(BossFeature.WEB.get()) { BlockProjectileRenderer<WebShot>(it, true) }
        }
        bus.addListener { event: ModelEvent.RegisterStandalone -> event.register(QueenWeb.KEY, QueenWeb.unbaked) }
    }
}
