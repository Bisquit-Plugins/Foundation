package host.bisquit.foundation.mob.client

import host.bisquit.foundation.core.client.ClientRegistration
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.mob.*
import net.minecraft.client.model.BabyModelTransform
import net.minecraft.client.model.HumanoidModel
import net.minecraft.client.model.geom.ModelLayerLocation
import net.minecraft.client.model.geom.builders.CubeDeformation
import net.minecraft.client.model.geom.builders.LayerDefinition
import net.minecraft.client.model.monster.blaze.BlazeModel
import net.minecraft.client.renderer.entity.ArmorModelSet
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.EntityRenderersEvent

object MobClient {
    val ZOMBIE = layer("evolved_zombie")
    val ZOMBIE_BABY = ModelLayerLocation(Foundation.id("evolved_zombie"), "baby")
    val ZOMBIE_BABY_ARMOR = ArmorModelSet(armor("helmet"), armor("chestplate"), armor("leggings"), armor("boots"))
    val SKELETON = layer("evolved_skeleton")
    val SPIDER = layer("evolved_spider")
    val CREEPER = layer("evolved_creeper")
    val CREEPER_BABY = ModelLayerLocation(Foundation.id("evolved_creeper"), "baby")
    val CREEPER_POWER = ModelLayerLocation(Foundation.id("evolved_creeper"), "power")
    val CREEPER_POWER_BABY = ModelLayerLocation(Foundation.id("evolved_creeper"), "power_baby")
    val ENDERMAN = layer("evolved_enderman")
    val WITCH = layer("evolved_witch")
    val SLUDGELING = layer("sludgeling")
    val JUICER = layer("juicer")
    val COLD_BLAZE = layer("evolved_cold_blaze")
    private fun layer(id: String) = ModelLayerLocation(Foundation.id(id), "main")
    private fun armor(slot: String) = ModelLayerLocation(Foundation.id("evolved_zombie_baby"), slot)

    /** 1.12 shrank babies the same way for the zombie and the creeper: half size, with a larger head. */
    private val BABY = BabyModelTransform(true, 16f, 0f, setOf("head"))

    fun register(bus: IEventBus) {
        bus.addListener(::layers)
        ClientRegistration.renderers(bus, ::renderers)
    }

    private fun layers(event: EntityRenderersEvent.RegisterLayerDefinitions) {
        event.registerLayerDefinition(ZOMBIE) { MobGeometry.zombie() }
        event.registerLayerDefinition(ZOMBIE_BABY) { MobGeometry.zombie().apply(BABY) }
        val babyArmor = HumanoidModel.createArmorMeshSet(CubeDeformation(0.5f), CubeDeformation(1f))
            .map { LayerDefinition.create(it, 64, 32).apply(BABY) }
        event.registerLayerDefinition(ZOMBIE_BABY_ARMOR.head) { babyArmor.head }
        event.registerLayerDefinition(ZOMBIE_BABY_ARMOR.chest) { babyArmor.chest }
        event.registerLayerDefinition(ZOMBIE_BABY_ARMOR.legs) { babyArmor.legs }
        event.registerLayerDefinition(ZOMBIE_BABY_ARMOR.feet) { babyArmor.feet }
        event.registerLayerDefinition(SKELETON) { MobGeometry.skeleton() }
        event.registerLayerDefinition(SPIDER) { MobGeometry.spider() }
        event.registerLayerDefinition(CREEPER) { MobGeometry.creeper() }
        event.registerLayerDefinition(CREEPER_BABY) { MobGeometry.creeper().apply(BABY) }
        event.registerLayerDefinition(CREEPER_POWER) { MobGeometry.creeper(2f) }
        event.registerLayerDefinition(CREEPER_POWER_BABY) { MobGeometry.creeper(2f).apply(BABY) }
        event.registerLayerDefinition(ENDERMAN) { MobGeometry.enderman() }
        event.registerLayerDefinition(WITCH) { MobGeometry.witch() }
        event.registerLayerDefinition(SLUDGELING) { MobGeometry.sludgeling() }
        event.registerLayerDefinition(JUICER) { MobGeometry.juicer() }
        event.registerLayerDefinition(COLD_BLAZE, BlazeModel::createBodyLayer)
    }

    private fun renderers(event: ClientRegistration.Renderers) {
        event.registerEntityRenderer(MobEntities.EVOLVED_ZOMBIE.get(), ::EvolvedZombieRenderer)
        event.registerEntityRenderer(MobEntities.EVOLVED_SKELETON.get(), ::EvolvedSkeletonRenderer)
        event.registerEntityRenderer(MobEntities.EVOLVED_SPIDER.get(), ::EvolvedSpiderRenderer)
        event.registerEntityRenderer(MobEntities.EVOLVED_CREEPER.get(), ::EvolvedCreeperRenderer)
        event.registerEntityRenderer(MobEntities.EVOLVED_ENDERMAN.get(), ::EvolvedEndermanRenderer)
        event.registerEntityRenderer(MobEntities.EVOLVED_WITCH.get(), ::EvolvedWitchRenderer)
        event.registerEntityRenderer(MobEntities.SLUDGELING.get()) { context ->
            ScaledMobRenderer<Sludgeling, LivingEntityRenderState, SludgelingModel>(context, SludgelingModel(context.bakeLayer(SLUDGELING)),
                "sludgeling", 0.3f, ::LivingEntityRenderState, deathRotation = 180f)
        }
        event.registerEntityRenderer(MobEntities.JUICER.get(), ::JuicerRenderer)
        event.registerEntityRenderer(MobEntities.EVOLVED_COLD_BLAZE.get()) { context ->
            ScaledMobRenderer<EvolvedColdBlaze, LivingEntityRenderState, BlazeModel>(context, BlazeModel(context.bakeLayer(COLD_BLAZE)),
                "evolved_coldblaze", 1f, ::LivingEntityRenderState)
        }
        event.registerEntityRenderer(MobEntities.ICE_SPIKE.get(), ::IceSpikeRenderer)
    }
}
