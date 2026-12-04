package host.bisquit.foundation.world.engine

import com.google.gson.JsonParser
import com.mojang.serialization.JsonOps
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.test.CoreGameTests
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestAssertException
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.resources.RegistryOps
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.dimension.LevelStem
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate

/**
 * The game test server loads no datapack dimensions, so these generate terrain straight from each planet's
 * data and check what would otherwise only show up in a running world.
 */
@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object WorldEngineGameTests {
    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 20000)
    @JvmStatic
    fun exportTerrainParity(helper: GameTestHelper) {
        TerrainParity.write(helper)
        helper.succeed()
    }

    private const val SEED = 8_675_309L

    /** The block every column of each biome should end up with on top, per planet. */
    private val surfaces = mapOf(
        "mars" to mapOf(
            "mars_plains" to "mars_fine_regolith", "mars_high_plains" to "mars_fine_regolith",
            "mars_mountains" to "mars_fine_regolith", "mars_highlands" to "mars_fine_regolith",
        ),
        "haumea" to mapOf("haumea_plains" to "haumea_ground", "haumea_ice_hills" to "dry_ice"),
        "europa" to mapOf(
            "europa_ravine" to "minecraft:packed_ice", "europa_plains" to "dry_ice",
            "europa_hill_plains" to "europa_surface_ice_2", "europa_spikes" to "europa_grunt",
        ),
        "enceladus" to mapOf("enceladus_plains" to "enceladus_snow", "enceladus_mountains" to "enceladus_snow", "enceladus_ravine" to "enceladus_snow"),
        "triton" to mapOf("triton_plains" to "triton_grunt", "triton_mountains" to "triton_grunt"),
    )

    /** Surface heights the terrain parameters allow, craters included; cave mouths may dip below. */
    private val heights = mapOf("mars" to 60..210, "haumea" to 40..130, "europa" to 60..160, "enceladus" to 50..140, "triton" to 55..160)

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun dimensionsUseTheirPlanets(helper: GameTestHelper) {
        val server = helper.level.server
        val ops = RegistryOps.create(JsonOps.INSTANCE, server.registryAccess())
        surfaces.keys.forEach { name ->
            val json = server.resourceManager.getResourceOrThrow(Foundation.id("dimension/$name.json")).openAsReader().use(JsonParser::parseReader)
            val stem = LevelStem.CODEC.parse(ops, json).getOrThrow()
            val generator = stem.generator()
            helper.assertTrue(generator is WorldEngineGenerator && generator.planet.`is`(Foundation.id(name)), "$name does not generate from planet $name")
            helper.assertTrue(stem.type().`is`(Foundation.id(name)), "$name does not use dimension type $name")
            generator.validate()
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun everyBiomeGetsItsSurfaceBlock(helper: GameTestHelper) {
        surfaces.forEach { (name, expected) ->
            val terrain = terrain(helper, name)
            expected.forEach { (biome, block) ->
                val (x, z) = findBiome(terrain, biome) ?: throw GameTestAssertException("$name: biome $biome never appears")
                val primer = terrain.generate(x shr 4, z shr 4)
                val columns = (0 until 16).flatMap { cx -> (0 until 16).map { cz -> cx to cz } }
                    .filter { (cx, cz) -> isBiome(terrain, (x and 15.inv()) + cx, (z and 15.inv()) + cz, biome) }
                val wrong = columns.count { (cx, cz) -> primer.surface(cx, cz).let { it < 0 || primer[cx, it, cz].block != block(block) } }
                helper.assertTrue(wrong * 20 <= columns.size, "$name: $wrong of ${columns.size} columns in $biome near $x $z are not topped with $block")
            }
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun terrainHasBedrockAndStaysInRange(helper: GameTestHelper) {
        heights.forEach { (name, range) ->
            val terrain = terrain(helper, name)
            val tops = mutableListOf<Int>()
            for (chunkX in -2..1) for (chunkZ in listOf(-40, 0, 37)) {
                val primer = terrain.generate(chunkX * 9, chunkZ)
                for (x in 0 until 16) for (z in 0 until 16) {
                    helper.assertTrue(primer[x, 0, z].`is`(Blocks.BEDROCK) && primer[x, 1, z].`is`(Blocks.BEDROCK), "$name: no bedrock floor")
                    tops += primer.surface(x, z)
                }
            }
            tops.sort()
            val low = tops[tops.size / 100]
            val high = tops[tops.size * 99 / 100]
            helper.assertTrue(low in range && high in range, "$name: surface $low..$high leaves $range")
            helper.assertTrue(high - low >= 8, "$name: surface is flat at $low..$high")
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun sameSeedSameChunk(helper: GameTestHelper) {
        surfaces.keys.forEach { name ->
            val planet = planet(helper, name)
            val chunk = PlanetTerrain(planet, SEED).generate(5, -3)
            helper.assertTrue(chunk.sameBlocks(PlanetTerrain(planet, SEED).generate(5, -3)), "$name: one seed gave two different chunks")
            helper.assertTrue(!PlanetTerrain(planet, SEED).heightsInRegion(0, 0, 256, 256, 16)
                .contentEquals(PlanetTerrain(planet, SEED + 1).heightsInRegion(0, 0, 256, 256, 16)), "$name: the seed does not change the terrain shape")
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun cavesCutThroughStone(helper: GameTestHelper) {
        surfaces.keys.forEach { name ->
            val terrain = terrain(helper, name)
            val caves = terrain.planet.caves ?: return@forEach
            var hollow = 0
            for (chunkX in -2..2) for (chunkZ in -2..2) {
                val primer = terrain.generate(chunkX, chunkZ)
                for (x in 0 until 16) for (z in 0 until 16) for (y in 40 until primer.surface(x, z) - 10) {
                    if (primer[x, y, z].isAir) hollow++
                }
            }
            helper.assertTrue(hollow > 200, "$name: caves through ${caves.replace} carved only $hollow blocks")
        }
        helper.succeed()
    }

    private fun planet(helper: GameTestHelper, name: String) =
        helper.level.registryAccess().registryOrThrow(WorldEngine.PLANETS).getOrThrow(ResourceKey.create(WorldEngine.PLANETS, Foundation.id(name)))

    private fun terrain(helper: GameTestHelper, name: String) = PlanetTerrain(planet(helper, name), SEED)

    private fun block(id: String) = BuiltInRegistries.BLOCK.get(if (':' in id) ResourceLocation.parse(id) else Foundation.id(id))

    private fun isBiome(terrain: PlanetTerrain, x: Int, z: Int, biome: String) = terrain.biomeAt(x, z).biome.`is`(Foundation.id(biome))

    private fun findBiome(terrain: PlanetTerrain, biome: String): Pair<Int, Int>? =
        (-8192..8192 step 64).asSequence().flatMap { x -> (-8192..8192 step 64).asSequence().map { z -> x to z } }
            .firstOrNull { (x, z) -> isBiome(terrain, x, z, biome) }
}
