package host.bisquit.foundation.mob.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.mob.*
import net.minecraft.client.model.BlazeModel
import net.minecraft.client.model.geom.ModelLayerLocation
import net.minecraft.util.FastColor
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.EntityRenderersEvent
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent

object MobClient {
    val ZOMBIE = layer("evolved_zombie")
    val SKELETON = layer("evolved_skeleton")
    val SPIDER = layer("evolved_spider")
    val CREEPER = layer("evolved_creeper")
    val CREEPER_POWER = ModelLayerLocation(Foundation.id("evolved_creeper"), "power")
    val ENDERMAN = layer("evolved_enderman")
    val WITCH = layer("evolved_witch")
    val SLUDGELING = layer("sludgeling")
    val JUICER = layer("juicer")
    val COLD_BLAZE = layer("evolved_cold_blaze")
    private fun layer(id: String) = ModelLayerLocation(Foundation.id(id), "main")

    fun register(bus: IEventBus) {
        bus.addListener(::layers)
        bus.addListener(::renderers)
        bus.addListener(::eggColors)
    }

    private fun layers(event: EntityRenderersEvent.RegisterLayerDefinitions) {
        event.registerLayerDefinition(ZOMBIE) { MobGeometry.zombie() }
        event.registerLayerDefinition(SKELETON) { MobGeometry.skeleton() }
        event.registerLayerDefinition(SPIDER) { MobGeometry.spider() }
        event.registerLayerDefinition(CREEPER) { MobGeometry.creeper() }
        event.registerLayerDefinition(CREEPER_POWER) { MobGeometry.creeper(2f) }
        event.registerLayerDefinition(ENDERMAN) { MobGeometry.enderman() }
        event.registerLayerDefinition(WITCH) { MobGeometry.witch() }
        event.registerLayerDefinition(SLUDGELING) { MobGeometry.sludgeling() }
        event.registerLayerDefinition(JUICER) { MobGeometry.juicer() }
        event.registerLayerDefinition(COLD_BLAZE, BlazeModel<*>::createBodyLayer)
    }

    private fun renderers(event: EntityRenderersEvent.RegisterRenderers) {
        event.registerEntityRenderer(MobEntities.EVOLVED_ZOMBIE.get(), ::EvolvedZombieRenderer)
        event.registerEntityRenderer(MobEntities.EVOLVED_SKELETON.get(), ::EvolvedSkeletonRenderer)
        event.registerEntityRenderer(MobEntities.EVOLVED_SPIDER.get(), ::EvolvedSpiderRenderer)
        event.registerEntityRenderer(MobEntities.EVOLVED_CREEPER.get(), ::EvolvedCreeperRenderer)
        event.registerEntityRenderer(MobEntities.EVOLVED_ENDERMAN.get(), ::EvolvedEndermanRenderer)
        event.registerEntityRenderer(MobEntities.EVOLVED_WITCH.get(), ::EvolvedWitchRenderer)
        event.registerEntityRenderer(MobEntities.SLUDGELING.get()) { context ->
            ScaledMobRenderer(context, SludgelingModel(context.bakeLayer(SLUDGELING)), "sludgeling", 0.3f, deathRotation = 180f)
        }
        event.registerEntityRenderer(MobEntities.JUICER.get(), ::JuicerRenderer)
        event.registerEntityRenderer(MobEntities.EVOLVED_COLD_BLAZE.get()) { context ->
            ScaledMobRenderer(context, BlazeModel<EvolvedColdBlaze>(context.bakeLayer(COLD_BLAZE)), "evolved_coldblaze", 1f)
        }
        event.registerEntityRenderer(MobEntities.ICE_SPIKE.get(), ::IceSpikeRenderer)
    }

    private fun eggColors(event: RegisterColorHandlersEvent.Item) {
        MobEggs.all.forEach { entry ->
            val egg = entry.get()
            event.register({ _, tint -> FastColor.ARGB32.opaque(egg.getColor(tint)) }, egg)
        }
    }
}
