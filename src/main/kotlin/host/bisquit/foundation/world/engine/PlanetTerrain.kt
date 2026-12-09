package host.bisquit.foundation.world.engine

import host.bisquit.foundation.world.terrain.GridCache
import host.bisquit.foundation.world.terrain.LegacyMath
import net.minecraft.util.Mth
import net.minecraft.world.level.ChunkPos
import java.util.Random

/**
 * Builds a [planet]'s terrain for one world [seed]. Pure and thread-safe: the same seed and chunk always
 * give the same blocks.
 */
class PlanetTerrain(val planet: Planet, private val seed: Long) {
    private val noise = EngineNoise(seed)
    private val craterNoise = CraterNoise(Random(seed).nextLong())
    private val kernels = planet.biomes.map { it.blendRadius }.distinct().associateWith(::Kernel)

    /** Biome indices by 16 by 16 column tile, x major. */
    private val tiles = GridCache(11) { tx, tz -> IntArray(256) { biomeIndexUncached(tx * 16 + it / 16, tz * 16 + it % 16) } }

    fun biomeAt(x: Int, z: Int): PlanetBiome = planet.biomes[biomeIndex(x, z)]

    /** Height of the bare terrain at a column, before carving: stone fills up to and including it. */
    fun heightAt(x: Int, z: Int): Int =
        Mth.floor(blendedHeight(x, z, biomeIndex(x, z), IntArray(planet.biomes.size)) { dx, dz -> biomeIndex(x + dx, z + dz) })

    /** Samples bare heights while sharing the biome grid between nearby columns. */
    internal fun heightsInRegion(minX: Int, minZ: Int, width: Int, depth: Int, step: Int): IntArray {
        val margin = planet.biomes.maxOf { it.blendRadius }
        val gridDepth = depth + 2 * margin
        val grid = biomeGrid(minX - margin, minZ - margin, width + 2 * margin, gridDepth)
        val weights = IntArray(planet.biomes.size)
        val zs = (depth + step - 1) / step
        return IntArray((width + step - 1) / step * zs) {
            val x = it / zs * step
            val z = it % zs * step
            val gx = x + margin
            val gz = z + margin
            Mth.floor(blendedHeight(minX + x, minZ + z, grid[gx * gridDepth + gz], weights) { dx, dz -> grid[(gx + dx) * gridDepth + gz + dz] })
        }
    }

    fun generate(chunkX: Int, chunkZ: Int): Primer {
        val minX = chunkX * 16
        val minZ = chunkZ * 16
        val centers = biomeGrid(minX, minZ, 16, 16)
        val margin = centers.maxOf { planet.biomes[it].blendRadius }
        val size = 16 + 2 * margin
        val grid = biomeGrid(minX - margin, minZ - margin, size, size)
        val uniform = grid.all { it == grid[0] }
        val weights = IntArray(planet.biomes.size)
        val primer = Primer()
        val random = Random(seed xor ChunkPos.pack(chunkX, chunkZ) * 341873128712L)

        for (x in 0 until 16) for (z in 0 until 16) {
            val gx = x + margin
            val gz = z + margin
            val center = grid[gx * size + gz]
            val height = Mth.floor(
                if (uniform) noise.sample(planet.biomes[center].terrain, (minX + x).toDouble(), (minZ + z).toDouble())
                else blendedHeight(minX + x, minZ + z, center, weights) { dx, dz -> grid[(gx + dx) * size + gz + dz] },
            )
            for (y in 0 until Primer.HEIGHT) {
                primer[x, y, z] = when {
                    y == 0 || y <= 5 && random.nextInt(y) == 0 -> planet.bedrock
                    y <= height -> planet.stone
                    planet.sea != null && y <= planet.seaLevel -> planet.sea
                    else -> continue
                }
            }
        }

        val carver = Carver(primer, chunkX, chunkZ, seed)
        planet.caves?.let(carver::caves)
        planet.ravines?.let(carver::ravines)
        planet.craters?.let { carver.craters(it, craterNoise) }
        for (x in 0 until 16) for (z in 0 until 16) {
            layer(primer, x, z, planet.biomes[centers[x * 16 + z]].layers, random)
        }
        planet.caverns?.let(carver::caverns)
        return primer
    }

    /** Biome indices of a [width] by [depth] block area, x major, copied out of the cached tiles. */
    private fun biomeGrid(minX: Int, minZ: Int, width: Int, depth: Int): IntArray {
        val grid = IntArray(width * depth)
        for (tx in (minX shr 4)..((minX + width - 1) shr 4)) for (tz in (minZ shr 4)..((minZ + depth - 1) shr 4)) {
            val tile = tiles[tx, tz]
            val fromZ = maxOf(minZ, tz * 16)
            val toZ = minOf(minZ + depth, tz * 16 + 16)
            for (x in maxOf(minX, tx * 16) until minOf(minX + width, tx * 16 + 16)) {
                tile.copyInto(grid, (x - minX) * depth + fromZ - minZ, (x and 15) * 16 + (fromZ and 15), (x and 15) * 16 + (fromZ and 15) + toZ - fromZ)
            }
        }
        return grid
    }

    private fun biomeIndex(x: Int, z: Int) = tiles[x shr 4, z shr 4][(x and 15) * 16 + (z and 15)]

    private fun biomeIndexUncached(x: Int, z: Int): Int {
        val value = noise.sample(planet.biomeMap, x.toDouble(), z.toDouble())
        var best = -1
        planet.biomes.forEachIndexed { i, biome ->
            if (value >= biome.min && value <= biome.max && (best < 0 || biome.width < planet.biomes[best].width)) best = i
        }
        return best.coerceAtLeast(0)
    }

    /**
     * Samples the terrain noise once with every parameter averaged over a disc around the column, its
     * radius set by the [center] biome. Inside a single biome this is just that biome's own noise.
     * [weights] is scratch space with one entry per biome.
     */
    private inline fun blendedHeight(x: Int, z: Int, center: Int, weights: IntArray, biomeAt: (dx: Int, dz: Int) -> Int): Double {
        val kernel = kernels.getValue(planet.biomes[center].blendRadius)
        weights.fill(0)
        for (i in kernel.dx.indices) weights[biomeAt(kernel.dx[i], kernel.dz[i])] += kernel.weight[i]
        val only = weights.indexOfFirst { it == kernel.total }
        val terrain = if (only >= 0) planet.biomes[only].terrain else blend(weights, kernel.total)
        return noise.sample(terrain, x.toDouble(), z.toDouble())
    }

    private fun blend(weights: IntArray, total: Int): Noise {
        fun average(value: (Noise) -> Double) = planet.biomes.indices.sumOf { weights[it] * value(planet.biomes[it].terrain) } / total
        fun averageInt(value: (Noise) -> Int) = planet.biomes.indices.sumOf { weights[it] * value(planet.biomes[it].terrain) } / total
        return Noise(averageInt(Noise::height), average(Noise::persistence), averageInt(Noise::octaves), average(Noise::scale), average(Noise::amplitude))
    }

    private fun layer(primer: Primer, x: Int, z: Int, layers: List<Layer>, random: Random) {
        for (layer in layers) {
            var top = layer.top.offset
            var bottom = layer.bottom.offset
            if (layer.top.fromSurface || layer.bottom.fromSurface) {
                val surface = primer.surface(x, z).takeIf { it >= 0 } ?: continue
                if (layer.top.fromSurface) top += surface
                if (layer.bottom.fromSurface) bottom += surface
            }
            top += jitter(layer.top.jitter, random)
            bottom += jitter(layer.bottom.jitter, random)
            if (!layer.underLiquid && top + 1 in 0 until Primer.HEIGHT && !primer[x, top + 1, z].fluidState.isEmpty) return
            for (y in minOf(top, Primer.HEIGHT - 1) downTo maxOf(bottom, 0)) {
                if (layer.replace == null || primer[x, y, z].block == layer.replace) primer[x, y, z] = layer.block
            }
        }
    }

    private fun jitter(range: Int, random: Random) = when {
        range > 0 -> random.nextInt(range + 1)
        range < 0 -> -random.nextInt(-range + 1)
        else -> 0
    }

    /** The disc of sample offsets for one blend radius: every degree, every block outward. */
    private class Kernel(radius: Int) {
        val total = 361 * (radius + 1)
        val dx: IntArray
        val dz: IntArray
        val weight: IntArray

        init {
            val counts = LinkedHashMap<Long, Int>()
            for (degree in 0..360) for (r in 0..radius) {
                val angle = degree.toFloat() * Math.PI.toFloat() / 180f
                val ox = Mth.floor(ORIGIN + LegacyMath.cos(angle) * r) - ORIGIN.toInt()
                val oz = Mth.floor(ORIGIN + LegacyMath.sin(angle) * r) - ORIGIN.toInt()
                counts.merge(ChunkPos.pack(ox, oz), 1, Int::plus)
            }
            dx = counts.keys.map(ChunkPos::getX).toIntArray()
            dz = counts.keys.map(ChunkPos::getZ).toIntArray()
            weight = counts.values.toIntArray()
        }

        private companion object {
            /** Offsets are taken from a point well inside the sampled area, where float rounding behaves as it did there. */
            const val ORIGIN = 64f
        }
    }
}
