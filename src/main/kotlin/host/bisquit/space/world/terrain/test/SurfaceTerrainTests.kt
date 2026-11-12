package host.bisquit.space.world.terrain.test

import com.google.gson.JsonParser
import com.mojang.serialization.JsonOps
import host.bisquit.space.BisquitSpace
import host.bisquit.space.core.test.CoreGameTests
import host.bisquit.space.world.terrain.CaveCarver
import host.bisquit.space.world.terrain.Caves
import host.bisquit.space.world.terrain.Primer
import host.bisquit.space.world.terrain.SurfaceChunkGenerator
import host.bisquit.space.world.terrain.TerrainGenerator
import host.bisquit.space.world.terrain.ZoomedBiomeSource
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.resources.RegistryOps
import net.minecraft.world.level.biome.Climate
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.dimension.LevelStem
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate

/**
 * The game test server loads no datapack dimensions, so these decode each body's dimension file and run its
 * generator directly on sample chunks.
 */
@GameTestHolder(BisquitSpace.ID)
@PrefixGameTestTemplate(false)
object SurfaceTerrainTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun baseColumnsRefreshWhenWorldSeedChanges(helper: GameTestHelper) {
        val generator = helper.generator("venus")
        val randomState = helper.level.chunkSource.randomState()
        for (seed in listOf(SEED, SEED + 1, SEED)) {
            generator.createState(helper.level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE_SET), randomState, seed)
            val expected = generator.terrain(seed).generate(0, 0, withCaves = false)
            for (x in 0..1) {
                val column = generator.getBaseColumn(x, 0, helper.level, randomState)
                helper.assertTrue((0 until Primer.HEIGHT).all { column.getBlock(it) == expected[x, it, 0] },
                    "A cached neighboring column must use the current world seed")
            }
        }
        helper.succeed()
    }

    private const val SEED = 1234567L

    /** Each body's surface height range over the sample chunks, from the old generators' parameters. */
    private val heights = mapOf(
        "moon" to 30..100,
        "venus" to 40..200,
        "mercury" to 50..110,
        "ceres" to 50..110,
        "pluto" to 50..110,
        "phobos" to 40..100,
        "io" to 20..170,
        "ganymede" to 20..140,
        "callisto" to 40..110,
        "titan" to 60..180,
        "miranda" to 10..150,
    )

    /** Sample chunks near spawn and far out. */
    private val sample = (-2..1).flatMap { x -> (-2..1).map { z -> x to z } } + listOf(400 to -300, 401 to -300, -1250 to 870)

    private fun GameTestHelper.generator(body: String): SurfaceChunkGenerator {
        val resource = level.server.resourceManager.getResourceOrThrow(BisquitSpace.id("dimension/$body.json"))
        val json = resource.openAsReader().use(JsonParser::parseReader)
        val stem = LevelStem.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE, level.registryAccess()), json).getOrThrow()
        assertTrue(stem.type().`is`(BisquitSpace.id(body)), "$body: dimension type is ${stem.type()}")
        val generator = stem.generator()
        require(generator is SurfaceChunkGenerator) { "$body: generator is ${generator.javaClass}" }
        return generator
    }

    private fun SurfaceChunkGenerator.terrain(seed: Long = SEED) = terrainGenerator(seed, Climate.empty())

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun everyBodyDimensionDecodesWithAPaletteForEachBiome(helper: GameTestHelper) {
        heights.keys.forEach { body ->
            val generator = helper.generator(body)
            val terrain = generator.terrain.value()
            val possible = generator.biomeSource.possibleBiomes()
            val unpainted = possible.filter { biome -> terrain.biomes.none { biome.`is`(it.biome) } }
            val unused = terrain.biomes.filter { palette -> possible.none { it.`is`(palette.biome) } }
            helper.assertTrue(unpainted.isEmpty() && unused.isEmpty(), "$body: biomes without palette $unpainted, palettes without biome $unused")
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun columnsHaveBedrockTheirSurfaceAndHeight(helper: GameTestHelper) {
        heights.forEach { (body, range) ->
            val generator = helper.generator(body)
            val terrain = generator.terrain.value()
            val terrainGenerator = generator.terrain()
            val extras = terrain.layers.map { it.state } + listOfNotNull(terrain.seaFluid, terrain.craters?.floor?.state)
            var columns = 0
            var surfaced = 0
            var lowest = Int.MAX_VALUE
            var highest = Int.MIN_VALUE
            sample.forEach { (chunkX, chunkZ) ->
                val primer = terrainGenerator.generate(chunkX, chunkZ, withCaves = false)
                for (x in 0..15) for (z in 0..15) {
                    helper.assertTrue(primer[x, 0, z].`is`(Blocks.BEDROCK), "$body: no bedrock at the bottom of chunk $chunkX $chunkZ")
                    val height = primer.height(x, z)
                    lowest = minOf(lowest, height)
                    highest = maxOf(highest, height)
                    val y = height - 1
                    val bx = chunkX * 16 + x
                    val bz = chunkZ * 16 + z
                    val source = generator.biomeSource
                    val biome = if (source is ZoomedBiomeSource) source.biomeAtBlock(SEED, bx, bz)
                        else source.getNoiseBiome(bx shr 2, 0, bz shr 2, Climate.empty())
                    val palette = terrain.palette(biome)
                    val expected = when {
                        y >= terrain.surface.topMinY -> palette.top
                        y >= terrain.surface.fillerMinY -> palette.filler
                        else -> palette.deep ?: palette.stone
                    }
                    columns++
                    if (primer[x, y, z] === expected || primer[x, y, z] in extras) surfaced++
                }
            }
            helper.assertTrue(lowest >= range.first && highest <= range.last, "$body: surface heights $lowest..$highest outside $range")
            helper.assertTrue(highest - lowest >= 4, "$body: surface is flat at $lowest")
            helper.assertTrue(surfaced >= columns * 9 / 10, "$body: only $surfaced of $columns columns end in their surface block")
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun generationDependsOnlyOnTheSeed(helper: GameTestHelper) {
        heights.keys.forEach { body ->
            val generator = helper.generator(body)
            fun blocks(seed: Long) = generator.terrain(seed).generate(3, -2).let { primer ->
                List(16 * 16 * Primer.HEIGHT) { primer[it / (16 * Primer.HEIGHT), it % Primer.HEIGHT, it / Primer.HEIGHT % 16] }
            }
            helper.assertTrue(blocks(SEED) == blocks(SEED), "$body: the same seed generated different blocks")
            helper.assertTrue(blocks(SEED) != blocks(SEED + 1), "$body: another seed generated the same blocks")
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun cratersPockTheSurface(helper: GameTestHelper) {
        heights.keys.forEach { body ->
            val generator = helper.generator(body)
            val terrain = generator.terrain.value()
            if (terrain.craters == null) return@forEach
            val withCraters = generator.terrain()
            val without = TerrainGenerator(terrain.copy(craters = null), SEED) { x, z -> generator.biomeSource.getNoiseBiome(x, 0, z, Climate.empty()) }
            var lowered = 0
            var deepest = 0
            for (chunkX in 0..7) for (chunkZ in 0..7) {
                val pocked = withCraters.generate(chunkX, chunkZ, withCaves = false)
                val smooth = without.generate(chunkX, chunkZ, withCaves = false)
                for (x in 0..15) for (z in 0..15) {
                    val drop = smooth.height(x, z) - pocked.height(x, z)
                    if (drop > 0) lowered++
                    deepest = maxOf(deepest, drop)
                }
            }
            helper.assertTrue(deepest <= 24, "$body: a crater cut $deepest blocks deep")
            if (body == "moon" || body == "mercury") helper.assertTrue(lowered > 64 * 256 / 100, "$body: only $lowered columns cratered")
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun cavesCarveAndMercuryCavesFloodWithLava(helper: GameTestHelper) {
        heights.keys.forEach { body ->
            val generator = helper.generator(body)
            if (generator.terrain.value().caves.isEmpty()) return@forEach
            val terrainGenerator = generator.terrain()
            var carved = 0
            var lava = 0
            for (chunkX in 0..5) for (chunkZ in 0..5) {
                val caves = terrainGenerator.generate(chunkX, chunkZ)
                val solid = terrainGenerator.generate(chunkX, chunkZ, withCaves = false)
                for (x in 0..15) for (z in 0..15) for (y in 1 until Primer.HEIGHT) {
                    if (caves[x, y, z] !== solid[x, y, z]) carved++
                    if (caves[x, y, z].`is`(Blocks.LAVA)) lava++
                }
            }
            helper.assertTrue(carved > 0, "$body: caves carved nothing in 36 chunks")
            if (body == "mercury") helper.assertTrue(lava > 0, "$body: no lava in its deep caves")
        }
        helper.succeed()
    }

    /** Venus's lava tubes are rare, so they are tested on solid stone where every tube system is kept. */
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun lavaTubesFillWithLavaInsideTheirShell(helper: GameTestHelper) {
        val stone = Blocks.STONE.defaultBlockState()
        val tubes = CaveCarver(Caves(1, setOf(Blocks.STONE), setOf(), null, Caves.Tube(Blocks.LAVA.defaultBlockState(), Blocks.MAGMA_BLOCK.defaultBlockState())), SEED)
        var lava = 0
        var shell = 0
        for (chunkX in 0..3) for (chunkZ in 0..3) {
            val primer = Primer()
            for (x in 0..15) for (z in 0..15) primer.fill(x, z, 128.0, stone)
            tubes.carve(chunkX, chunkZ, primer)
            for (x in 0..15) for (z in 0..15) for (y in 0 until Primer.HEIGHT) {
                val state = primer[x, y, z]
                helper.assertTrue(y >= 128 || !state.isAir, "Lava tubes left air at $x $y $z")
                if (state.`is`(Blocks.LAVA)) lava++
                if (state.`is`(Blocks.MAGMA_BLOCK)) shell++
            }
        }
        helper.assertTrue(lava > 0 && shell > 0, "Lava tubes made $lava lava and $shell shell blocks")
        helper.succeed()
    }

    /** Fraction of side-by-side quarts with different biomes: about one over the patch width in quarts. */
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun biomePatchesKeepTheOldSizes(helper: GameTestHelper) {
        val edges = heights.keys.mapNotNull { body ->
            val source = helper.generator(body).biomeSource as? ZoomedBiomeSource ?: return@mapNotNull null
            val grid = List(160) { z -> List(160) { x -> source.biomeAt(SEED, x - 80, z - 80) } }
            val missing = source.biomes.filter { biome -> grid.none { biome in it } }
            helper.assertTrue(missing.isEmpty(), "$body: biomes never placed: $missing")
            val edge = grid.sumOf { row -> row.zipWithNext().count { (a, b) -> a != b } } / (160.0 * 159)
            source.zooms to edge
        }
        helper.assertTrue(edges.size == 4, "Expected four multi-biome bodies, found ${edges.size}")
        edges.forEach { (zooms, edge) -> helper.assertTrue(edge in 0.4 / (1 shl zooms)..3.0 / (1 shl zooms), "Biome edges $edge for $zooms zooms") }
        helper.succeed()
    }
}
