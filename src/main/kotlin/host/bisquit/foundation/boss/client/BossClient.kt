package host.bisquit.foundation.boss.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.boss.BossEggs
import host.bisquit.foundation.boss.BossFeature
import net.minecraft.client.model.BlazeModel
import net.minecraft.client.model.GhastModel
import net.minecraft.client.model.geom.ModelLayerLocation
import net.minecraft.world.entity.Entity
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.EntityRenderersEvent
import net.neoforged.neoforge.client.event.ModelEvent
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent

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
            event.registerLayerDefinition(BLAZE, BlazeModel<Entity>::createBodyLayer)
            event.registerLayerDefinition(GHAST, GhastModel<Entity>::createBodyLayer)
        }
        bus.addListener { event: EntityRenderersEvent.RegisterRenderers ->
            event.registerEntityRenderer(BossFeature.SKELETON.get(), ::SkeletonBossRenderer)
            event.registerEntityRenderer(BossFeature.CREEPER.get()) { context ->
                BossRenderer(context, CreeperBossModel(context.bakeLayer(CREEPER)), "creeper", 4f, 1f)
            }
            event.registerEntityRenderer(BossFeature.QUEEN.get(), ::SpiderQueenRenderer)
            event.registerEntityRenderer(BossFeature.BLAZE.get()) { context ->
                BossRenderer(context, BlazeModel(context.bakeLayer(BLAZE)), "boss_blaze", 4f, 4f)
            }
            event.registerEntityRenderer(BossFeature.GHAST.get()) { context ->
                BossRenderer(context, GhastModel(context.bakeLayer(GHAST)), "boss_ghast", 4f, 3f)
            }
            event.registerEntityRenderer(BossFeature.TNT.get()) { BlockProjectileRenderer(it, false) }
            event.registerEntityRenderer(BossFeature.WEB.get()) { BlockProjectileRenderer(it, true) }
        }
        bus.addListener { event: RegisterColorHandlersEvent.Item ->
            for (entry in listOf(BossEggs.SKELETON, BossEggs.CREEPER, BossEggs.QUEEN, BossEggs.BLAZE, BossEggs.GHAST)) {
                val egg = entry.get()
                event.register({ _, tint -> egg.getColor(tint) or (0xff shl 24) }, egg)
            }
        }
        bus.addListener { _: ModelEvent.BakingCompleted -> QueenWeb.reload() }
    }
}
