package host.bisquit.foundation.world.spawning.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.space.CelestialBodies
import host.bisquit.foundation.world.spawning.Meteor
import host.bisquit.foundation.world.spawning.Spawning
import host.bisquit.foundation.world.spawning.meteorInterval
import host.bisquit.foundation.world.spawning.meteorPath
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import host.bisquit.foundation.core.test.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.util.random.Weighted
import net.minecraft.util.random.WeightedList
import net.minecraft.util.valueproviders.ConstantInt
import net.minecraft.world.attribute.EnvironmentAttributes
import net.minecraft.world.entity.EntityTypes
import net.minecraft.world.entity.MobCategory
import net.minecraft.world.level.biome.MobSpawnSettings
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.common.world.BiomeModifiers
import net.neoforged.neoforge.event.level.LevelEvent
import net.neoforged.neoforge.registries.NeoForgeRegistries
import kotlin.math.abs

object SpawningGameTests {
    @GameTest
    @JvmStatic
    fun jungleOcelotsCompeteWithHostileSpawns(helper: GameTestHelper) {
        val entry = Weighted(MobSpawnSettings.SpawnerData(EntityTypes.OCELOT, ConstantInt.of(1)), 2)
        val creatures = LevelEvent.PotentialSpawns(helper.level,
            MobCategory.CREATURE, helper.absolutePos(BlockPos(4, 2, 4)), WeightedList.of(entry))
        Spawning.jungleSpawns(creatures)
        helper.assertTrue(creatures.spawnerDataList.isEmpty(), "Jungle ocelots must not participate in passive spawn selection")
        val monsters = LevelEvent.PotentialSpawns(helper.level,
            MobCategory.MONSTER, helper.absolutePos(BlockPos(4, 2, 4)), WeightedList.of())
        Spawning.jungleSpawns(monsters)
        helper.assertTrue(monsters.spawnerDataList.single().value().type == EntityTypes.OCELOT, "Jungle ocelots must participate in hostile spawn selection")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun modifiersReferenceRegisteredBiomesAndEntities(helper: GameTestHelper) {
        val registries = helper.level.registryAccess()
        val biomes = registries.lookupOrThrow(Registries.BIOME)
        val entities = registries.lookupOrThrow(Registries.ENTITY_TYPE)
        val modifiers = registries.lookupOrThrow(NeoForgeRegistries.Keys.BIOME_MODIFIERS)
        val found = mutableSetOf<String>()
        for ((key, modifier) in modifiers.entrySet()) {
            if (key.identifier().namespace != Foundation.ID || modifier !is BiomeModifiers.AddSpawnsBiomeModifier) continue
            helper.assertTrue(modifier.biomes().size() > 0, "Modifier $key must name biomes")
            helper.assertTrue(!modifier.spawners().isEmpty, "Modifier $key must name entities")
            for (biome in modifier.biomes()) {
                val biomeKey = biomes.getResourceKey(biome.value()).orElseThrow()
                helper.assertTrue(biomes.containsKey(biomeKey), "Missing biome $biomeKey")
                found.add(biomeKey.identifier().path)
                for (spawn in modifier.spawners().unwrap()) {
                    val type = spawn.value().type
                    helper.assertTrue(entities.getResourceKey(type).isPresent, "Missing entity in $key")
                    val applied = biome.value().modifiedEnvironmentAttributes
                        .applyModifier(EnvironmentAttributes.NATURAL_MOB_SPAWNS, MobSpawnSettings.EMPTY).getMobsToSpawn(type.category).unwrap()
                    helper.assertTrue(applied.any { it == spawn }, "Modifier $key must apply its spawn list to $biomeKey")
                }
            }
        }
        for (biome in expectedSpawnBiomes) {
            helper.assertTrue(modifiers.containsKey(Foundation.id("${biome}_spawns")), "Missing modifier for $biome")
            helper.assertTrue(biome in found, "No spawn modifier targets $biome")
        }
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun meteorRatesFollowBodyFrequency(helper: GameTestHelper) {
        helper.assertTrue(meteorInterval(0f) == 0, "Frequency zero disables meteors")
        val moon = helper.level.registryAccess().lookupOrThrow(CelestialBodies.REGISTRY).getValue(Foundation.id("moon"))
        val frequency = requireNotNull(moon?.environment).meteorFrequency
        helper.assertTrue(frequency == 5f, "Moon frequency must retain its old value")
        helper.assertTrue(meteorInterval(frequency) == 3750, "Small Moon meteors roll once in 3750 ticks")
        helper.assertTrue(meteorInterval(frequency) * 3 == 11250, "Large Moon meteors roll once in 11250 ticks")
        helper.succeed()
    }

    @GameTest(timeoutTicks = 80)
    @JvmStatic
    fun meteorLeavesFallenMeteor(helper: GameTestHelper) {
        for (x in 4..11) for (z in 4..11) helper.setBlock(x, 2, z, Blocks.BEDROCK)
        val meteor = Meteor(Spawning.METEOR.get(), helper.level)
        val start = helper.absolutePos(BlockPos(8, 9, 8))
        meteor.setPos(start.x + 0.5, start.y.toDouble(), start.z + 0.5)
        helper.level.addFreshEntity(meteor)
        helper.succeedWhen {
            helper.assertTrue(meteor.isRemoved, "Meteor must collide with the floor")
            helper.assertTrue(helper.getBlockState(BlockPos(8, 3, 8)).block ==
                BuiltInRegistries.BLOCK.getValue(Foundation.id("fallen_meteor")),
                "Meteor must leave a fallen meteor above the impact")
        }
    }

    @GameTest(timeoutTicks = 40)
    @JvmStatic
    fun fastMeteorStopsAtTheFirstBlockInItsPath(helper: GameTestHelper) {
        for (x in 6..10) for (z in 6..10) helper.setBlock(x, 2, z, Blocks.BEDROCK)
        val meteor = Meteor(Spawning.METEOR.get(), helper.level)
        val start = helper.absolutePos(BlockPos(8, 6, 8))
        meteor.setPos(start.x + 0.5, start.y + 0.5, start.z + 0.5)
        meteor.deltaMovement = Vec3(0.0, -6.0, 0.0)
        helper.level.addFreshEntity(meteor)
        helper.succeedWhen {
            helper.assertTrue(meteor.isRemoved, "Meteor must collide with the floor")
            helper.assertTrue(helper.getBlockState(BlockPos(8, 3, 8)).block ==
                BuiltInRegistries.BLOCK.getValue(Foundation.id("fallen_meteor")),
                "A meteor crossing a floor in one tick must land on it")
        }
    }

    @GameTest
    @JvmStatic
    fun meteorPathStaysWithinSimulationDistance(helper: GameTestHelper) {
        val offset = Vec3(179.0, 0.0, 9.0)
        val motion = Vec3(-0.5, 0.0, 2.5)
        val (start, end, _) = meteorPath(offset, motion, 290.0, 5)
        helper.assertTrue(listOf(start.x, start.z, end.x, end.z).all { abs(it) <= 64.001 }, "A meteor must start and land within 4 chunks")
        val near = Vec3(170.0, 0.0, 0.0)
        helper.assertTrue(meteorPath(near, Vec3(-1.5, 0.0, 0.0), 290.0, 12).first == near, "A wide simulation distance keeps the path")
        helper.succeed()
    }
}
