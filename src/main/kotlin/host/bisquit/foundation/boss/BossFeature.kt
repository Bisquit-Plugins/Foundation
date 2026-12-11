package host.bisquit.foundation.boss

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.boss.client.BossClient
import host.bisquit.foundation.boss.test.BossGameTests
import host.bisquit.foundation.content.Modules
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.core.datagen.ExtraTags
import net.minecraft.core.registries.Registries
import net.minecraft.tags.EntityTypeTags
import net.minecraft.resources.ResourceKey
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.MobCategory
import net.minecraft.world.entity.ai.attributes.Attributes
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent
import net.neoforged.neoforge.event.entity.EntityMountEvent
import net.neoforged.neoforge.registries.DeferredRegister

object BossFeature : Feature {
    private val entities = DeferredRegister.create(Registries.ENTITY_TYPE, Foundation.ID)

    val SKELETON = entity("evolved_skeleton_boss") {
        EntityType.Builder.of(::SkeletonBoss, MobCategory.MONSTER).sized(1.5f, 4f).fireImmune().notInPeaceful()
            .clientTrackingRange(5).updateInterval(3)
    }
    val CREEPER = entity("evolved_creeper_boss") {
        EntityType.Builder.of(::CreeperBoss, MobCategory.MONSTER).sized(2f, 7f).fireImmune().notInPeaceful()
            .clientTrackingRange(5).updateInterval(3)
    }
    val QUEEN = entity("spider_queen") {
        EntityType.Builder.of(::SpiderQueen, MobCategory.MONSTER).sized(1.4f, 0.9f).eyeHeight(0.65f).notInPeaceful()
            .clientTrackingRange(5).updateInterval(3)
    }
    val BLAZE = entity("blaze_boss") {
        EntityType.Builder.of(::BlazeBoss, MobCategory.MONSTER).sized(2f, 5f).fireImmune().notInPeaceful()
            .clientTrackingRange(5).updateInterval(3)
    }
    val GHAST = entity("ghast_boss") {
        EntityType.Builder.of(::GhastBoss, MobCategory.MONSTER).sized(4f, 3f).fireImmune()
            .clientTrackingRange(5).updateInterval(3)
    }
    val TNT = entity("tnt_projectile") {
        EntityType.Builder.of(::TntProjectile, MobCategory.MISC).sized(1f, 1f)
            .clientTrackingRange(10).updateInterval(1)
    }
    val WEB = entity("web_shot") {
        EntityType.Builder.of(::WebShot, MobCategory.MISC).sized(0.5f, 0.5f)
            .clientTrackingRange(10).updateInterval(1)
    }

    private fun <T : Entity> entity(id: String, builder: () -> EntityType.Builder<T>) =
        entities.register(id) { key -> builder().build(ResourceKey.create(Registries.ENTITY_TYPE, key)) }

    override val gameTests = listOf(BossGameTests::class.java)

    override fun register(modBus: IEventBus) {
        entities.register(modBus)
        if (BossEggs !in Modules.all) BossEggs.register(modBus)
        modBus.addListener { event: EntityAttributeCreationEvent ->
            event.put(SKELETON.get(), Boss.attributes(150.0, 0.25).build())
            event.put(CREEPER.get(), Boss.attributes(200.0, 0.05).build())
            event.put(QUEEN.get(), Boss.attributes(150.0, 0.25).build())
            event.put(BLAZE.get(), Boss.attributes(200.0, 0.05).add(Attributes.ATTACK_DAMAGE, 4.0).build())
            event.put(GHAST.get(), Boss.attributes(300.0, 0.05).add(Attributes.FOLLOW_RANGE, 100.0).build())
        }
        ExtraTags.entity(EntityTypeTags.SKELETONS, SKELETON.id.path)
        ExtraTags.entity(EntityTypeTags.ARTHROPOD, QUEEN.id.path)
        ExtraTags.entity(EntityTypeTags.IMMUNE_TO_POISON, QUEEN.id.path)
        ExtraTags.entity(EntityTypeTags.REDIRECTABLE_PROJECTILE, TNT.id.path)
        NeoForge.EVENT_BUS.addListener(::finishBossFireballLaunch)
        NeoForge.EVENT_BUS.addListener { event: EntityMountEvent ->
            val skeleton = event.entityBeingMounted as? SkeletonBoss
            if (event.isDismounting && skeleton != null && skeleton.throwTimer > 0 && skeleton.isAlive) event.isCanceled = true
        }
        if (FMLEnvironment.getDist().isClient) BossClient.register(modBus)
    }
}
