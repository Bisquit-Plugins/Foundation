package host.bisquit.foundation.world.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.world.asteroids.AsteroidFields
import host.bisquit.foundation.world.engine.WorldEngine
import host.bisquit.foundation.world.terrain.OreVeinFeature
import host.bisquit.foundation.world.terrain.SurfaceWorlds
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import host.bisquit.foundation.core.test.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.Identifier
import net.minecraft.util.RandomSource
import net.minecraft.world.level.block.Blocks

object WorldgenParityTests {
    @GameTest
    @JvmStatic
    fun overworldCopperUsesOnlyVanillaGeneration(helper: GameTestHelper) {
        val access = helper.level.registryAccess()
        val oldId = Foundation.id("overworld_copper")
        helper.assertTrue(!access.lookupOrThrow(Registries.FEATURE).containsKey(oldId), "Extra copper configuration must be removed")
        helper.assertTrue(!access.lookupOrThrow(Registries.PLACED_FEATURE).containsKey(oldId), "Extra copper placement must be removed")
        val plains = access.lookupOrThrow(Registries.BIOME).getValue(Identifier.withDefaultNamespace("plains"))
        val features = plains?.generationSettings?.features()?.flatMap { it.toList() }?.map { it.registeredName }.orEmpty()
        helper.assertTrue("minecraft:ore_copper" in features, "Vanilla copper generation must remain")
        helper.succeed()
    }

    private val ores = mapOf(
        "moon" to "copper tin cheese sapphire",
        "mercury" to "iron nickel magnesium",
        "venus" to "aluminum copper galena quartz silicon tin solar",
        "mars" to "desh copper tin iron diamond gold coal redstone silicon aluminum",
        "ceres" to "dolomite meteoric_iron",
        "phobos" to "iron meteoric_iron nickel desh",
        "io" to "copper sulfur",
        "europa" to "emerald silicon aluminum",
        "ganymede" to "magnesium titanium",
        "callisto" to "cobalt",
        "enceladus" to "coal",
        "titan" to "sapphire emerald diamond coal lapis redstone",
        "miranda" to "iron dolomite diamond quartz cobalt nickel",
        "triton" to "",
        "pluto" to "",
        "haumea" to "aluminum",
        "proxima_b" to "gold tin copper coal silicon diamond",
        "barnarda_c" to "coal iron gold redstone lapis diamond silicon copper tin aluminum quartz cobalt nickel",
        "barnarda_c1" to "onyx iron copper tin",
        "tauceti_f" to "",
    )

    @GameTest
    @JvmStatic
    fun everyBiomeRetainsItsProviderOres(helper: GameTestHelper) {
        val access = helper.level.registryAccess()
        val terrain = access.lookupOrThrow(SurfaceWorlds.TERRAIN)
        val planets = access.lookupOrThrow(WorldEngine.PLANETS)
        val biomes = access.lookupOrThrow(Registries.BIOME)
        for ((body, minerals) in ores) {
            val id = Foundation.id(body)
            val holders = terrain.getValue(id)?.biomes?.map { biomes.getOrThrow(it.biome) }
                ?: planets.getValueOrThrow(ResourceKey.create(WorldEngine.PLANETS, id)).biomes.map { it.biome }
            val expected = minerals.split(' ').filter(String::isNotEmpty).map { "${body}_${it}_ore" }.toSet()
            holders.forEach { holder ->
                val actual = holder.value().generationSettings.features().flatMap { it.toList() }
                    .map { it.registeredName.substringAfter(':') }.filter { it.endsWith("_ore") }.toSet()
                helper.assertTrue(actual == expected, "${holder.registeredName}: expected $expected, got $actual")
            }
        }
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun clumpsKeepTheirSizeAndReplacementBlock(helper: GameTestHelper) {
        val features = helper.level.registryAccess().lookupOrThrow(Registries.FEATURE)
        for ((id, size, stone) in listOf(
            Triple("moon_copper_ore", 4, "moon_rock"), Triple("mercury_iron_ore", 5, "mercury_stone"),
            Triple("mars_desh_ore", 6, "mars_stone"), Triple("titan_coal_ore", 16, "titan_stone"),
        )) {
            val feature = features.getValueOrThrow(ResourceKey.create(Registries.FEATURE, Foundation.id(id)))
            helper.assertTrue(BuiltInRegistries.FEATURE_TYPE.getKey(feature.codec()) == Foundation.id("clump_ore"), "$id uses the wrong volume")
            helper.assertTrue(feature is OreVeinFeature && feature.size == size, "$id lost vein size $size")
            if (feature is OreVeinFeature) {
                val target = feature.targets.single().target()
                val random = RandomSource.create(1)
                val stoneState = BuiltInRegistries.BLOCK.getValue(Foundation.id(stone)).defaultBlockState()
                helper.assertTrue(target.test(stoneState, BlockPos.ZERO, random), "$id rejects $stone")
                helper.assertTrue(!target.test(Blocks.BEDROCK.defaultBlockState(), BlockPos.ZERO, random), "$id replaces bedrock")
            }
        }
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun asteroidCoresContainOnlyLegacyMaterials(helper: GameTestHelper) {
        val fields = helper.level.registryAccess().lookupOrThrow(AsteroidFields.FIELDS)
        val asteroids = fields.getValueOrThrow(ResourceKey.create(AsteroidFields.FIELDS, Foundation.id("asteroids")))
        val kuiper = fields.getValueOrThrow(ResourceKey.create(AsteroidFields.FIELDS, Foundation.id("kuiper_belt")))
        helper.assertTrue(asteroids.cores.size == 9 && asteroids.cores.sumOf { it.weight } == 40, "Asteroid core table changed")
        helper.assertTrue(asteroids.cores.none { it.block.isAir }, "Solid asteroids must not select an air core")
        helper.assertTrue(kuiper.cores.size == 7 && kuiper.cores.sumOf { it.weight } == 31, "Kuiper core table changed")
        helper.succeed()
    }
}
