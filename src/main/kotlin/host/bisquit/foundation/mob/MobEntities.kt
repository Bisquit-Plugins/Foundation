package host.bisquit.foundation.mob

import host.bisquit.foundation.Foundation
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.MobCategory
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.SpawnPlacementTypes
import net.minecraft.world.entity.monster.Enderman
import net.minecraft.world.entity.monster.Monster
import net.minecraft.world.entity.monster.Witch
import net.minecraft.world.level.LightLayer
import net.minecraft.world.level.levelgen.Heightmap
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent
import net.neoforged.neoforge.registries.DeferredRegister
import java.util.function.Supplier

object MobEntities {
    val register = DeferredRegister.create(Registries.ENTITY_TYPE, Foundation.ID)

    val EVOLVED_ZOMBIE = mob("evolved_zombie", 0.6f, 1.95f, ::EvolvedZombie)
    val EVOLVED_SKELETON = mob("evolved_skeleton", 0.6f, 1.99f, ::EvolvedSkeleton)
    val EVOLVED_SPIDER = mob("evolved_spider", 1.5f, 1f, ::EvolvedSpider)
    val EVOLVED_CREEPER = mob("evolved_creeper", 0.7f, 2.2f, ::EvolvedCreeper)
    val EVOLVED_ENDERMAN = mob("evolved_enderman", 0.6f, 2.9f, ::EvolvedEnderman)
    val EVOLVED_WITCH = mob("evolved_witch", 0.6f, 1.95f, ::EvolvedWitch)
    val SLUDGELING = mob("sludgeling", 0.3f, 0.2f, ::Sludgeling)
    val JUICER = mob("juicer", 0.95f, 0.6f, ::Juicer)
    val EVOLVED_COLD_BLAZE = mob("evolved_cold_blaze", 0.9f, 1.3f, ::EvolvedColdBlaze)
    val ICE_SPIKE = register.register("ice_spike") { id ->
        EntityType.Builder.of(::IceSpike, MobCategory.MISC).sized(0.25f, 0.25f)
            .clientTrackingRange(3).updateInterval(100).build(ResourceKey.create(Registries.ENTITY_TYPE, id))
    }

    val all = listOf<Supplier<out EntityType<out Monster>>>(
        EVOLVED_ZOMBIE, EVOLVED_SKELETON, EVOLVED_SPIDER, EVOLVED_CREEPER, EVOLVED_ENDERMAN,
        EVOLVED_WITCH, SLUDGELING, JUICER, EVOLVED_COLD_BLAZE,
    )

    private fun <T : Monster> mob(id: String, width: Float, height: Float, factory: EntityType.EntityFactory<T>) =
        register.register(id) { key ->
            EntityType.Builder.of(factory, MobCategory.MONSTER).sized(width, height).notInPeaceful()
                .clientTrackingRange(5).updateInterval(3).build(ResourceKey.create(Registries.ENTITY_TYPE, key))
        }

    fun attributes(event: EntityAttributeCreationEvent) {
        event.put(EVOLVED_ZOMBIE.get(), EvolvedZombie.attributes().build())
        event.put(EVOLVED_SKELETON.get(), EvolvedSkeleton.attributes().build())
        event.put(EVOLVED_SPIDER.get(), EvolvedSpider.attributes().build())
        event.put(EVOLVED_CREEPER.get(), EvolvedCreeper.attributes().build())
        event.put(EVOLVED_ENDERMAN.get(), Enderman.createAttributes().build())
        event.put(EVOLVED_WITCH.get(), Witch.createAttributes().build())
        event.put(SLUDGELING.get(), Sludgeling.attributes().build())
        event.put(JUICER.get(), Juicer.attributes().build())
        event.put(EVOLVED_COLD_BLAZE.get(), EvolvedColdBlaze.attributes().build())
    }

    fun spawnPlacements(event: RegisterSpawnPlacementsEvent) {
        all.forEach { holder ->
            event.register(holder.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                { type, level, reason, pos, random ->
                    if (type == SLUDGELING.get() || type == JUICER.get()) {
                        Monster.checkAnyLightMonsterSpawnRules(type, level, reason, pos, random) &&
                            level.getNearestPlayer(pos.x + 0.5, pos.y.toDouble(), pos.z + 0.5, 5.0, false) == null
                    } else {
                        Monster.checkAnyLightMonsterSpawnRules(type, level, reason, pos, random) &&
                            (EntitySpawnReason.ignoresLightRequirements(reason) ||
                                (level.getBrightness(LightLayer.SKY, pos) <= random.nextInt(32) &&
                                    (if (level.level.isThundering) level.getMaxLocalRawBrightness(pos,
                                        10) else level.getMaxLocalRawBrightness(pos)) <= random.nextInt(8)))
                    }
                }, RegisterSpawnPlacementsEvent.Operation.REPLACE)
        }
    }
}
