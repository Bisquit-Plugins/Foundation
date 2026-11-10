package host.bisquit.space.boss.client

import host.bisquit.space.BisquitSpace
import host.bisquit.space.boss.BossEggs
import host.bisquit.space.boss.BossFeature
import net.minecraft.client.model.BlazeModel
import net.minecraft.client.model.GhastModel
import net.minecraft.client.model.geom.ModelLayerLocation
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.EntityRenderersEvent
import net.neoforged.neoforge.client.event.ModelEvent
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent

object BossClient {
    val SKELETON = ModelLayerLocation(BisquitSpace.id("evolved_skeleton_boss"), "main")
    val CREEPER = ModelLayerLocation(BisquitSpace.id("evolved_creeper_boss"), "main")
    val QUEEN = ModelLayerLocation(BisquitSpace.id("spider_queen"), "main")
    val BLAZE = ModelLayerLocation(BisquitSpace.id("blaze_boss"), "main")
    val GHAST = ModelLayerLocation(BisquitSpace.id("ghast_boss"), "main")

    fun register(bus: IEventBus) {
        bus.addListener { event: EntityRenderersEvent.RegisterLayerDefinitions ->
            event.registerLayerDefinition(SKELETON, BossGeometry::skeleton)
            event.registerLayerDefinition(CREEPER, BossGeometry::creeper)
            event.registerLayerDefinition(QUEEN, BossGeometry::queen)
            event.registerLayerDefinition(BLAZE, BlazeModel<net.minecraft.world.entity.Entity>::createBodyLayer)
            event.registerLayerDefinition(GHAST, GhastModel<net.minecraft.world.entity.Entity>::createBodyLayer)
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
            event.registerEntityRenderer(BossFeature.ICE.get(), ::IceSpikeRenderer)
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
