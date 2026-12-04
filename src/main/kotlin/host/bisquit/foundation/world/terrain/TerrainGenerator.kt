package host.bisquit.foundation.world.terrain

import net.minecraft.core.Holder
import net.minecraft.world.level.biome.Biome
import net.minecraft.world.level.block.Blocks
import java.util.Random
import kotlin.math.abs

/**
 * Generates one body's chunks for one world seed, in this order: shape, sea, craters, surface
 * and bedrock, caves, then surface layers. Pure: the same terrain, seed and biomes always give the same blocks.
 * [biomeAt] gives the biome at a quart (4 by 4 column) position.
 */
class TerrainGenerator(private val terrain: Terrain, private val seed: Long, private val blockBiomeAt: ((Int, Int) -> Holder<Biome>)? = null,
    private val biomeAt: (Int, Int) -> Holder<Biome>) {
    private val shape = terrain.shape.filler(seed)
    private val caves = terrain.caves.map { CaveCarver(it, seed) }
    private val depthNoise: GradientNoise
    private val craterNoise: (Int, Int) -> Double

    init {
        val random = Random(seed.inv())
        depthNoise = GradientNoise(random.nextLong(), 2)
        craterNoise = if (terrain.shape is Hills) {
            val draws = Random(seed)
            repeat(3) { draws.nextLong() }
            val noise = GradientNoise(draws.nextLong(), 1)
            val sample: (Int, Int) -> Double = { x, z -> noise.sample(((x and 15) * 17).toDouble(), z.toDouble(), 0.019999999552965164) }
            sample
        } else {
            val draws = lakesGradientRandom(seed)
            repeat(4) { draws.nextLong() }
            val noise = FloatGradientNoise(draws.nextLong(), 1)
            val sample: (Int, Int) -> Double = { x, z -> noise.sample(x.toDouble(), z.toDouble(), 0.015).toDouble() }
            sample
        }
    }

    fun generate(chunkX: Int, chunkZ: Int, withCaves: Boolean = true): Primer {
        val random = Random(seed xor (chunkX * 341873128712L + chunkZ * 132897987541L))
        val chunk = ChunkContext(chunkX, chunkZ, blockBiomeAt?.let { at -> { x, z -> terrain.palette(at(x, z)) } }) { x, z -> terrain.palette(biomeAt(x, z)) }
        val primer = shape(chunkX, chunkZ, chunk, random)
        buildSurface(chunk, primer, random)
        if (withCaves) caves.forEach { it.carve(chunkX, chunkZ, primer) }
        terrain.layers.forEach { it.lay(primer, random) }
        return primer
    }

    /** The solid/fluid terrain before surface painting, caves, layers and decoration. */
    internal fun shape(chunkX: Int, chunkZ: Int): Primer {
        val chunk = ChunkContext(chunkX, chunkZ, blockBiomeAt?.let { at -> { x, z -> terrain.palette(at(x, z)) } }) { x, z -> terrain.palette(biomeAt(x, z)) }
        return shape(chunkX, chunkZ, chunk, Random(chunkX * 341873128712L + chunkZ * 132897987541L))
    }

    private fun shape(chunkX: Int, chunkZ: Int, chunk: ChunkContext, random: Random): Primer {
        val primer = Primer()
        shape.fill(chunk, primer)
        terrain.seaFluid?.let { fluid ->
            for (x in 0..15) for (z in 0..15) for (y in 0 until terrain.seaLevel) if (primer[x, y, z].isAir) primer[x, y, z] = fluid
        }
        terrain.craters?.let { carveCraters(it, chunkX, chunkZ, primer, random) }
        return primer
    }

    private fun buildSurface(chunk: ChunkContext, primer: Primer, random: Random) {
        val surface = terrain.surface
        for (x in 0..15) for (z in 0..15) {
            val biome = chunk.column(x, z)
            val depth = (depthNoise.sample(chunk.blockX(x), chunk.blockZ(z), 0.0625) / 3 + surface.depth + random.nextDouble() * 0.25).toInt()
            var run = -1
            var filler = biome.filler
            for (y in Primer.HEIGHT - 1 downTo 0) {
                terrain.iceLayer?.let { if (y == 5 || y == 6 + random.nextInt(3)) primer[x, y, z] = it }
                if (y <= random.nextInt(5)) {
                    primer[x, y, z] = BEDROCK
                    continue
                }
                val state = primer[x, y, z]
                when {
                    state.isAir -> run = -1
                    state !== biome.stone -> {}
                    run == -1 -> {
                        run = depth
                        primer[x, y, z] = when {
                            y >= surface.topMinY -> biome.top.also { filler = biome.filler }
                            y >= (if (surface.seaRelativeDepth) terrain.seaLevel - 7 - depth else surface.fillerMinY) -> biome.filler.also { filler =
                                biome.filler }
                            else -> (biome.deep ?: biome.stone).also { filler = biome.stone }
                        }
                    }
                    run > 0 -> {
                        run--
                        primer[x, y, z] = filler
                    }
                }
            }
        }
    }

    /** The craters centred in one chunk, as x, z, radius triples in column order. */
    private val craterCenters = GridCache(10) { cx, cz ->
        val craters = terrain.craters ?: return@GridCache IntArray(0)
        val found = mutableListOf<Int>()
        for (x in 0..15) for (z in 0..15) {
            val bx = cx * 16 + x
            val bz = cz * 16 + z
            if (abs(randomAt(bx, bz * 1000)) < craterNoise(bx, bz) / craters.probability) {
                val sizes = Random((bx + bz * 5000).toLong())
                val range = CRATER_SIZES[sizes.nextInt(CRATER_SIZES.size)]
                found += listOf(bx, bz, sizes.nextInt(range.last - range.first) + range.first + craters.sizeBonus)
            }
        }
        found.toIntArray()
    }

    /** How many chunks away the centre of a crater can be and still reach a chunk. */
    private val craterReach = terrain.craters?.let { craters ->
        val radius = CRATER_SIZES.maxOf { it.last } - 1 + craters.sizeBonus
        (radius + 14).coerceAtLeast(0) / 16
    } ?: 0

    private fun carveCraters(craters: Craters, chunkX: Int, chunkZ: Int, primer: Primer, random: Random) {
        for (cx in chunkX - craterReach..chunkX + craterReach) for (cz in chunkZ - craterReach..chunkZ + craterReach) {
            val centers = craterCenters[cx, cz]
            for (i in centers.indices step 3) carveCrater(centers[i], centers[i + 1], chunkX * 16, chunkZ * 16, centers[i + 2], primer, craters.floor, random)
        }
    }

    private fun carveCrater(craterX: Int, craterZ: Int, originX: Int, originZ: Int, radius: Int, primer: Primer, floor: CraterFloor?, random: Random) {
        for (x in 0..15) for (z in 0..15) {
            val dx = (craterX - (originX + x)).toDouble()
            val dz = (craterZ - (originZ + z)).toDouble()
            if (dx * dx + dz * dz >= radius * radius) continue
            val distance = (dx / radius) * (dx / radius) + (dz / radius) * (dz / radius)
            val depth = 5 - distance * distance * 6
            var removed = 0
            for (y in 127 downTo 1) {
                if (removed > depth) break
                if (primer[x, y, z].isAir) continue
                primer[x, y, z] = Primer.AIR
                if (floor != null && random.nextInt(floor.chance) == 0 && !primer[x, y - 1, z].isAir) primer[x, y - 1, z] = floor.state
                removed++
            }
        }
    }

    private fun SurfaceLayer.lay(primer: Primer, random: Random) {
        for (x in 0..15) for (z in 0..15) for (y in Primer.HEIGHT - 1 downTo 1) {
            if (!primer[x, y, z].isAir || primer[x, y - 1, z].block !in on) continue
            val reaches = below?.let { y < it + random.nextInt(jitter) } == true || above?.let { y > it - random.nextInt(jitter) } == true
            if (reaches) primer[x, y, z] = state
        }
    }

    private companion object {
        val BEDROCK = Blocks.BEDROCK.defaultBlockState()

        /** Galacticraft's crater radii, weighted 14, 8, 2 and 1. */
        val CRATER_SIZES = List(14) { 8..12 } + List(8) { 13..17 } + List(2) { 18..25 } + listOf(26..30)

        /** Galacticraft's integer hash of a point, in -1 to 1. */
        fun randomAt(x: Int, z: Int): Double {
            var n = x + z * 57
            n = (n shl 13) xor n
            return 1.0 - ((n * (n * n * 15731 + 789221) + 1376312589) and 0x7fffffff) / 1073741824.0
        }
    }
}
