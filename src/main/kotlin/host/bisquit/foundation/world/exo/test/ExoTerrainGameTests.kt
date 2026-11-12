package host.bisquit.foundation.world.exo.test

import com.google.gson.JsonParser
import com.mojang.serialization.JsonOps
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.world.engine.Planet
import host.bisquit.foundation.world.engine.PlanetTerrain
import host.bisquit.foundation.world.engine.WorldEngine
import host.bisquit.foundation.world.engine.WorldEngineGenerator
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.resources.RegistryOps
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.dimension.LevelStem
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate

/** Terrain is generated from the loaded planet registry, including isolated samples of narrow biome intervals. */
@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object ExoTerrainGameTests {
    private const val SEED = 8_675_309L
    private val surfaces = mapOf(
        "proxima_b" to listOf("proxima_b_rocky_surface", "proxima_b_grass", "proxima_b_surface", "proxima_b_ice_surface", "proxima_b_ash_rock",
            "proxima_b_surface"),
        "barnarda_c" to listOf("minecraft:gravel", "barnarda_c_grass", "barnarda_c_sand", "barnarda_c_grass", "barnarda_c_grass", "barnarda_c_grass",
            "barnarda_c_grass", "barnarda_c_grass", "barnarda_c_grass", "barnarda_c_grass", "minecraft:snow", "barnarda_c_grass", "barnarda_c_sand",
            "barnarda_c_grass"),
        "barnarda_c1" to listOf("barnarda_c1_snowy_surface", "barnarda_c1_snowy_surface", "barnarda_c1_snowy_surface", "minecraft:packed_ice",
            "minecraft:packed_ice"),
        "tauceti_f" to List(4) { "tauceti_f_stone" },
    )

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun exoplanetDimensionsUseTheirData(helper: GameTestHelper) {
        val server = helper.level.server
        val ops = RegistryOps.create(JsonOps.INSTANCE, server.registryAccess())
        for (name in surfaces.keys) {
            val json = server.resourceManager.getResourceOrThrow(Foundation.id("dimension/$name.json")).openAsReader().use(JsonParser::parseReader)
            val stem = LevelStem.CODEC.parse(ops, json).getOrThrow()
            val generator = stem.generator()
            helper.assertTrue(generator is WorldEngineGenerator && generator.planet.`is`(Foundation.id(name)), "$name has the wrong generator or planet")
            helper.assertTrue(stem.type().`is`(Foundation.id(name)), "$name has the wrong dimension type")
            helper.assertTrue(stem.type().value().minY() == 0 && stem.type().value().height() == 256, "$name does not span 0..255")
            generator.validate()
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun proximaTerrain(helper: GameTestHelper) = verify(helper, "proxima_b", 45..120)

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun barnardaTerrain(helper: GameTestHelper) = verify(helper, "barnarda_c", 25..225)

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun barnardaMoonTerrain(helper: GameTestHelper) = verify(helper, "barnarda_c1", 45..255)

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun tauCetiTerrain(helper: GameTestHelper) = verify(helper, "tauceti_f", 20..110)

    private fun verify(helper: GameTestHelper, name: String, heightRange: IntRange) {
        val planet = planet(helper, name)
        val terrain = PlanetTerrain(planet, SEED)
        val first = terrain.generate(5, -3)
        helper.assertTrue(first.sameBlocks(PlanetTerrain(planet, SEED).generate(5, -3)), "$name is not deterministic")
        helper.assertTrue(!first.sameBlocks(PlanetTerrain(planet, SEED + 1).generate(5, -3)), "$name ignores the seed")
        for (cx in listOf(-17, 0, 23)) {
            val chunk = terrain.generate(cx, -cx)
            for (x in 0 until 16) for (z in 0 until 16) {
                helper.assertTrue(chunk[x, 0, z].`is`(Blocks.BEDROCK) && chunk[x, 1, z].`is`(Blocks.BEDROCK), "$name has a hole in its floor")
                helper.assertTrue(chunk.surface(x, z) in heightRange, "$name has surface ${chunk.surface(x, z)} outside $heightRange")
            }
        }
        planet.biomes.forEachIndexed { index, biome ->
            val isolated = PlanetTerrain(planet.copy(biomes = listOf(biome)), SEED)
            val expected = block(surfaces.getValue(name)[index])
            val underwater = when {
                name == "proxima_b" -> block(if (index == 0) "proxima_b_rocky_surface" else if (index == 1) "proxima_b_mud" else "proxima_b_subsurface")
                name == "barnarda_c" -> block(when (index) {
                    0 -> "minecraft:gravel"
                    1, 13 -> "barnarda_c_dirt_1"
                    2 -> "barnarda_c_sand"
                    12 -> "barnarda_c_stone"
                    else -> "barnarda_c_dirt"
                })
                else -> expected
            }
            var matching = 0
            for (cx in listOf(-12, 0, 14)) {
                val chunk = isolated.generate(cx, 0)
                for (x in 0 until 16) for (z in 0 until 16) {
                    val y = chunk.surface(x, z)
                    val surface = chunk[x, y, z]
                    val wanted = when {
                        name == "barnarda_c1" && y == planet.seaLevel && surface == planet.sea -> surface.block
                        y < planet.seaLevel -> underwater
                        else -> expected
                    }
                    if (surface.`is`(wanted)) matching++
                }
            }
            helper.assertTrue(matching >= 730, "$name ${biome.biome.unwrapKey()}: only $matching of 768 columns have the correct dry or submerged surface")
        }
        val sea = requireNotNull(planet.sea)
        val ocean = planet.biomes.minBy { it.terrain.height }
        val isolated = PlanetTerrain(planet.copy(biomes = listOf(ocean)), SEED).generate(20, 20)
        var seaColumns = 0
        for (x in 0 until 16) for (z in 0 until 16) {
            if (isolated[x, planet.seaLevel, z] == sea) {
                seaColumns++
                helper.assertTrue(isolated[x, planet.seaLevel + 1, z].isAir, "$name sea overflows y=${planet.seaLevel}")
            }
        }
        helper.assertTrue(seaColumns > 128, "$name has no sea at y=${planet.seaLevel}")
        helper.succeed()
    }

    private fun planet(helper: GameTestHelper, name: String): Planet =
        helper.level.registryAccess().registryOrThrow(WorldEngine.PLANETS).getOrThrow(ResourceKey.create(WorldEngine.PLANETS, Foundation.id(name)))

    private fun block(name: String) = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(if (':' in name) name else "${Foundation.ID}:$name"))
}
