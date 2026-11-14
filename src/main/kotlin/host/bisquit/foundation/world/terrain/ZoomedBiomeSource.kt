package host.bisquit.foundation.world.terrain

import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.Holder
import net.minecraft.world.level.biome.Biome
import net.minecraft.world.level.biome.BiomeSource
import net.minecraft.world.level.biome.Climate
import net.neoforged.neoforge.server.ServerLifecycleHooks

/**
 * The multi-biome bodies' layout: a random biome per cell, then [zooms] fuzzy zooms that each halve the
 * cell size, at quart (4 block) resolution. Four zooms make patches about 64 blocks across, five about 128.
 *
 * Biome sources get no seed in 1.21, so this one reads the running server's world seed, the seed every dimension uses.
 */
class ZoomedBiomeSource(val biomes: List<Holder<Biome>>, val zooms: Int) : BiomeSource() {
    @Volatile
    private var layout: BiomeLayers? = null

    override fun codec() = CODEC

    override fun collectPossibleBiomes() = biomes.stream()

    override fun getNoiseBiome(x: Int, y: Int, z: Int, sampler: Climate.Sampler): Holder<Biome> {
        val seed = ServerLifecycleHooks.getCurrentServer()?.worldData?.worldGenOptions()?.seed() ?: 0L
        val layers = layers(seed)
        return biomes[layers.at(x, z)]
    }

    /** The biome at a quart position for an explicit world seed. */
    fun biomeAt(seed: Long, x: Int, z: Int) = biomes[layers(seed).at(x, z)]

    fun biomeAtBlock(seed: Long, x: Int, z: Int) = biomes[layers(seed).blockAt(x, z)]

    private fun layers(seed: Long) = layout?.takeIf { it.seed == seed }
        ?: BiomeLayers(seed, biomes.size, zooms).also { layout = it }

    companion object {
        val CODEC: MapCodec<ZoomedBiomeSource> = RecordCodecBuilder.mapCodec { i ->
            i.group(
                Biome.CODEC.listOf().fieldOf("biomes").forGetter(ZoomedBiomeSource::biomes),
                Codec.intRange(0, 8).fieldOf("zooms").forGetter(ZoomedBiomeSource::zooms),
            ).apply(i, ::ZoomedBiomeSource)
        }
    }
}

/**
 * GenLayer arithmetic: a random index per cell (seeded as GenLayerVenusBiomes was), then GenLayerZoom [zooms] times.
 * Quart cells are generated a [TILE] by [TILE] tile at a time and kept in a bounded cache, since every chunk asks
 * for the same few cells many times.
 */
class BiomeLayers(val seed: Long, private val count: Int, private val zooms: Int) {
    private val baseSeed = worldGenSeed(seed, seed)
    private val zoomSeeds = LongArray(zooms) { worldGenSeed(1000L + it, seed) }
    private val voronoiSeed = worldGenSeed(10L, seed)
    private val tiles = GridCache(10) { tx, tz -> region(zooms, tx * TILE, tz * TILE, TILE, TILE) }

    fun at(x: Int, z: Int) = tiles[x shr TILE_BITS, z shr TILE_BITS][(z and TILE - 1) * TILE + (x and TILE - 1)]

    /** The final Voronoi zoom chooses the nearest jittered quart-cell corner. */
    fun blockAt(x: Int, z: Int): Int {
        val px = x - 2
        val pz = z - 2
        val qx = px shr 2
        val qz = pz shr 2
        val d0 = distance(qx, qz, px, pz, 0, 0)
        val d1 = distance(qx, qz, px, pz, 1, 0)
        val d2 = distance(qx, qz, px, pz, 0, 1)
        val d3 = distance(qx, qz, px, pz, 1, 1)
        return when {
            d0 < d1 && d0 < d2 && d0 < d3 -> at(qx, qz)
            d1 < d0 && d1 < d2 && d1 < d3 -> at(qx + 1, qz)
            d2 < d0 && d2 < d1 && d2 < d3 -> at(qx, qz + 1)
            else -> at(qx + 1, qz + 1)
        }
    }

    private fun distance(qx: Int, qz: Int, px: Int, pz: Int, dx: Int, dz: Int): Double {
        val random = LayerRandom(voronoiSeed, ((qx + dx) shl 2).toLong(), ((qz + dz) shl 2).toLong())
        val jx = (random.nextInt(1024) / 1024.0 - 0.5) * 3.6 + dx * 4.0
        val jz = (random.nextInt(1024) / 1024.0 - 0.5) * 3.6 + dz * 4.0
        val ax = (px and 3) - jx
        val az = (pz and 3) - jz
        return az * az + ax * ax
    }

    private fun region(level: Int, x: Int, z: Int, width: Int, height: Int): IntArray =
        if (level == 0) base(x, z, width, height) else zoom(level, x, z, width, height)

    private fun base(x: Int, z: Int, width: Int, height: Int) = IntArray(width * height) {
        LayerRandom(baseSeed, (x + it % width).toLong(), (z + it / width).toLong()).nextInt(count)
    }

    private fun zoom(level: Int, x: Int, z: Int, width: Int, height: Int): IntArray {
        val parentX = x shr 1
        val parentZ = z shr 1
        val parentWidth = (width shr 1) + 2
        val parentHeight = (height shr 1) + 2
        val parent = region(level - 1, parentX, parentZ, parentWidth, parentHeight)
        val zoomedWidth = parentWidth - 1 shl 1
        val zoomed = IntArray(zoomedWidth * (parentHeight - 1 shl 1))
        for (row in 0 until parentHeight - 1) {
            var index = (row shl 1) * zoomedWidth
            var topLeft = parent[row * parentWidth]
            var bottomLeft = parent[(row + 1) * parentWidth]
            for (column in 0 until parentWidth - 1) {
                val random = LayerRandom(zoomSeeds[level - 1], (column + parentX shl 1).toLong(), (row + parentZ shl 1).toLong())
                val topRight = parent[column + 1 + row * parentWidth]
                val bottomRight = parent[column + 1 + (row + 1) * parentWidth]
                zoomed[index] = topLeft
                zoomed[index++ + zoomedWidth] = random.pick(topLeft, bottomLeft)
                zoomed[index] = random.pick(topLeft, topRight)
                zoomed[index++ + zoomedWidth] = random.modeOrPick(topLeft, topRight, bottomLeft, bottomRight)
                topLeft = topRight
                bottomLeft = bottomRight
            }
        }
        return IntArray(width * height) { zoomed[(it / width + (z and 1)) * zoomedWidth + (x and 1) + it % width] }
    }

    private class LayerRandom(private val worldGenSeed: Long, x: Long, z: Long) {
        private var state = worldGenSeed

        init {
            state = mix(state) + x
            state = mix(state) + z
            state = mix(state) + x
            state = mix(state) + z
        }

        fun nextInt(bound: Int): Int {
            val value = Math.floorMod(state shr 24, bound.toLong()).toInt()
            state = mix(state) + worldGenSeed
            return value
        }

        fun pick(a: Int, b: Int) = if (nextInt(2) == 0) a else b

        fun pick(a: Int, b: Int, c: Int, d: Int) = when (nextInt(4)) {
            0 -> a
            1 -> b
            2 -> c
            else -> d
        }

        fun modeOrPick(a: Int, b: Int, c: Int, d: Int) = when {
            b == c && c == d -> b
            a == b && a == c -> a
            a == b && a == d -> a
            a == c && a == d -> a
            a == b && c != d -> a
            a == c && b != d -> a
            a == d && b != c -> a
            b == c && a != d -> b
            b == d && a != c -> b
            c == d && a != b -> c
            else -> pick(a, b, c, d)
        }
    }

    private companion object {
        const val TILE_BITS = 4
        const val TILE = 1 shl TILE_BITS

        fun mix(value: Long) = value * (value * 6364136223846793005L + 1442695040888963407L)

        fun worldGenSeed(layerSeed: Long, worldSeed: Long): Long {
            var base = layerSeed
            repeat(3) { base = mix(base) + layerSeed }
            var seed = worldSeed
            repeat(3) { seed = mix(seed) + base }
            return seed
        }
    }
}
