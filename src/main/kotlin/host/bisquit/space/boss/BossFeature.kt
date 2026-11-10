package host.bisquit.space.boss

import host.bisquit.space.core.Feature
import host.bisquit.space.BisquitSpace
import host.bisquit.space.boss.client.BossClient
import host.bisquit.space.boss.test.BossGameTests
import host.bisquit.space.content.Modules
import net.minecraft.core.registries.Registries
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.MobCategory
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.data.tags.EntityTypeTagsProvider
import net.minecraft.core.HolderLookup
import net.minecraft.tags.EntityTypeTags
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent
import net.neoforged.neoforge.registries.DeferredRegister
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.data.event.GatherDataEvent
import net.neoforged.neoforge.event.entity.EntityMountEvent

/** Dungeon bosses and their projectiles. */
object BossFeature : Feature {
    private val entities = DeferredRegister.create(Registries.ENTITY_TYPE, BisquitSpace.ID)

    val SKELETON = entities.register("evolved_skeleton_boss") { ->
        EntityType.Builder.of(::SkeletonBoss, MobCategory.MONSTER).sized(1.5f, 4f).fireImmune()
            .clientTrackingRange(5).updateInterval(3).build("bisquitspace:evolved_skeleton_boss")
    }
    val CREEPER = entities.register("evolved_creeper_boss") { ->
        EntityType.Builder.of(::CreeperBoss, MobCategory.MONSTER).sized(2f, 7f).fireImmune()
            .clientTrackingRange(5).updateInterval(3).build("bisquitspace:evolved_creeper_boss")
    }
    val QUEEN = entities.register("spider_queen") { ->
        EntityType.Builder.of(::SpiderQueen, MobCategory.MONSTER).sized(1.4f, 0.9f).eyeHeight(0.65f)
            .clientTrackingRange(5).updateInterval(3).build("bisquitspace:spider_queen")
    }
    val BLAZE = entities.register("blaze_boss") { ->
        EntityType.Builder.of(::BlazeBoss, MobCategory.MONSTER).sized(2f, 5f).fireImmune()
            .clientTrackingRange(5).updateInterval(3).build("bisquitspace:blaze_boss")
    }
    val GHAST = entities.register("ghast_boss") { ->
        EntityType.Builder.of(::GhastBoss, MobCategory.MONSTER).sized(4f, 3f).fireImmune()
            .clientTrackingRange(5).updateInterval(3).build("bisquitspace:ghast_boss")
    }
    val TNT = entities.register("tnt_projectile") { ->
        EntityType.Builder.of(::TntProjectile, MobCategory.MISC).sized(1f, 1f)
            .clientTrackingRange(10).updateInterval(1).build("bisquitspace:tnt_projectile")
    }
    val WEB = entities.register("web_shot") { ->
        EntityType.Builder.of(::WebShot, MobCategory.MISC).sized(0.5f, 0.5f)
            .clientTrackingRange(10).updateInterval(1).build("bisquitspace:web_shot")
    }
    val ICE = entities.register("ice_spike") { ->
        EntityType.Builder.of(::IceSpike, MobCategory.MISC).sized(0.25f, 0.25f)
            .clientTrackingRange(3).updateInterval(100).build("bisquitspace:ice_spike")
    }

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
        modBus.addListener { event: GatherDataEvent ->
            event.generator.addProvider(event.includeServer(), object : EntityTypeTagsProvider(
                event.generator.packOutput, event.lookupProvider, BisquitSpace.ID, event.existingFileHelper,
            ) {
                override fun addTags(provider: HolderLookup.Provider) {
                    tag(EntityTypeTags.SKELETONS).add(SKELETON.get())
                    tag(EntityTypeTags.SENSITIVE_TO_BANE_OF_ARTHROPODS).add(QUEEN.get())
                    tag(EntityTypeTags.REDIRECTABLE_PROJECTILE).add(TNT.get())
                }
            })
        }
        NeoForge.EVENT_BUS.addListener { event: EntityMountEvent ->
            val skeleton = event.entityBeingMounted as? SkeletonBoss
            if (event.isDismounting && skeleton != null && skeleton.throwTimer > 0 && skeleton.isAlive) event.isCanceled = true
        }
        if (FMLEnvironment.dist.isClient) BossClient.register(modBus)
    }
}
