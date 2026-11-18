package host.bisquit.foundation.world.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.world.asteroids.AsteroidFields
import host.bisquit.foundation.world.engine.WorldEngine
import host.bisquit.foundation.world.terrain.SurfaceWorlds
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.ResourceLocation
import net.minecraft.util.RandomSource
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object WorldgenParityTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun overworldCopperUsesOnlyVanillaGeneration(helper: GameTestHelper) {
        val access = helper.level.registryAccess()
        val oldId = Foundation.id("overworld_copper")
        helper.assertTrue(!access.registryOrThrow(Registries.CONFIGURED_FEATURE).containsKey(oldId), "Extra copper configuration must be removed")
        helper.assertTrue(!access.registryOrThrow(Registries.PLACED_FEATURE).containsKey(oldId), "Extra copper placement must be removed")
        val plains = access.registryOrThrow(Registries.BIOME).get(ResourceLocation.withDefaultNamespace("plains"))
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

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun everyBiomeRetainsItsProviderOres(helper: GameTestHelper) {
        val access = helper.level.registryAccess()
        val terrain = access.registryOrThrow(SurfaceWorlds.TERRAIN)
        val planets = access.registryOrThrow(WorldEngine.PLANETS)
        val biomes = access.registryOrThrow(Registries.BIOME)
        for ((body, minerals) in ores) {
            val id = Foundation.id(body)
            val holders = terrain.get(id)?.biomes?.map { biomes.getHolderOrThrow(it.biome) }
                ?: planets.getOrThrow(ResourceKey.create(WorldEngine.PLANETS, id)).biomes.map { it.biome }
            val expected = minerals.split(' ').filter(String::isNotEmpty).map { "${body}_${it}_ore" }.toSet()
            holders.forEach { holder ->
                val actual = holder.value().generationSettings.features().flatMap { it.toList() }
                    .map { it.registeredName.substringAfter(':') }.filter { it.endsWith("_ore") }.toSet()
                helper.assertTrue(actual == expected, "${holder.registeredName}: expected $expected, got $actual")
            }
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun clumpsKeepTheirSizeAndReplacementBlock(helper: GameTestHelper) {
        val features = helper.level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE)
        for ((id, size, stone) in listOf(
            Triple("moon_copper_ore", 4, "moon_rock"), Triple("mercury_iron_ore", 5, "mercury_stone"),
            Triple("mars_desh_ore", 6, "mars_stone"), Triple("titan_coal_ore", 16, "titan_stone"),
        )) {
            val feature = features.getOrThrow(ResourceKey.create(Registries.CONFIGURED_FEATURE, Foundation.id(id)))
            val config = feature.config()
            helper.assertTrue(BuiltInRegistries.FEATURE.getKey(feature.feature()) == Foundation.id("clump_ore"), "$id uses the wrong volume")
            helper.assertTrue(config is OreConfiguration && config.size == size, "$id lost vein size $size")
            if (config is OreConfiguration) {
                val target = config.targetStates.single().target
                val random = RandomSource.create(1)
                helper.assertTrue(target.test(BuiltInRegistries.BLOCK.get(Foundation.id(stone)).defaultBlockState(), random), "$id rejects $stone")
                helper.assertTrue(!target.test(Blocks.BEDROCK.defaultBlockState(), random), "$id replaces bedrock")
            }
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun asteroidCoresContainOnlyLegacyMaterials(helper: GameTestHelper) {
        val fields = helper.level.registryAccess().registryOrThrow(AsteroidFields.FIELDS)
        val asteroids = fields.getOrThrow(ResourceKey.create(AsteroidFields.FIELDS, Foundation.id("asteroids")))
        val kuiper = fields.getOrThrow(ResourceKey.create(AsteroidFields.FIELDS, Foundation.id("kuiper_belt")))
        helper.assertTrue(asteroids.cores.size == 9 && asteroids.cores.sumOf { it.weight } == 40, "Asteroid core table changed")
        helper.assertTrue(asteroids.cores.none { it.block.isAir }, "Solid asteroids must not select an air core")
        helper.assertTrue(kuiper.cores.size == 7 && kuiper.cores.sumOf { it.weight } == 31, "Kuiper core table changed")
        helper.succeed()
    }
}
