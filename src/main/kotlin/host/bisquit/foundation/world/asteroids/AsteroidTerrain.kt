package host.bisquit.foundation.world.asteroids

import net.minecraft.core.BlockPos
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import host.bisquit.foundation.Foundation
import java.util.Random

data class AsteroidCenter(val position: BlockPos, val radius: Int, val core: BlockState, val hollow: Boolean)

/** Returns only centers owned by [chunk], not asteroids whose edges reach it. No chunks are loaded. */
fun asteroidCentersForChunk(seed: Long, field: AsteroidField, chunk: ChunkPos): List<AsteroidCenter> =
    AsteroidTerrain(field, seed).centers(chunk.x, chunk.z)

/** Searches a three-dimensional sphere in blocks, including centers in chunks that have never loaded. */
fun nearestAsteroid(seed: Long, field: AsteroidField, position: BlockPos, radius: Int): AsteroidCenter? {
    require(radius >= 0)
    val terrain = AsteroidTerrain(field, seed)
    var best: AsteroidCenter? = null
    var distance = radius.toDouble() * radius
    for (cx in ((position.x - radius) shr 4)..((position.x + radius) shr 4)) {
        for (cz in ((position.z - radius) shr 4)..((position.z + radius) shr 4)) {
            for (center in terrain.centers(cx, cz)) {
                val dx = center.position.x.toDouble() - position.x
                val dy = center.position.y.toDouble() - position.y
                val dz = center.position.z.toDouble() - position.z
                val squared = dx * dx + dy * dy + dz * dz
                if (squared <= distance && (best == null || squared < distance)) {
                    best = center
                    distance = squared
                }
            }
        }
    }
    return best
}

/** An immutable terrain sampler after construction, with a bounded cache of complete asteroid volumes. */
class AsteroidTerrain(val field: AsteroidField, val seed: Long) {
    private val seeds = Random(seed)
    private val density = FieldNoise(seeds.nextLong())
    private val turbulence = FieldNoise(seeds.nextLong())
    private val skewX = FieldNoise(seeds.nextLong())
    private val skewY = FieldNoise(seeds.nextLong())
    private val skewZ = FieldNoise(seeds.nextLong())
    private val populationX = seeds.run { setSeed(seed); nextLong() / 2 * 2 + 1 }
    private val populationZ = seeds.nextLong() / 2 * 2 + 1
    private val g = field.geometry
    private val shapes = object : LinkedHashMap<BlockPos, FieldVolume>(32, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<BlockPos, FieldVolume>) = size > 32
    }

    fun centers(chunkX: Int, chunkZ: Int): List<AsteroidCenter> = buildList {
        for (x in chunkX * 16 until chunkX * 16 + 16 step 2) for (z in chunkZ * 16 until chunkZ * 16 + 16 step 2) {
            if (pointHash(x, 0, z, true) < (density.density(x, z) + .4) / g.chance) add(describe(x, z).center)
        }
    }

    fun generate(chunkX: Int, chunkZ: Int) = generateRegion(chunkX * 16, chunkZ * 16, 16, 16)

    /** Also accepts overlapping regions, so a caller can sample a border column from either side. */
    fun generateRegion(minX: Int, minZ: Int, width: Int, depth: Int): FieldVolume {
        require(width > 0 && depth > 0)
        val result = FieldVolume(minX, 0, minZ, width, 256, depth)
        val reach = g.maxRadius + g.skew + 2
        for (cx in ((minX - reach) shr 4)..((minX + width - 1 + reach) shr 4)) {
            for (cz in ((minZ - reach) shr 4)..((minZ + depth - 1 + reach) shr 4)) {
                for (center in centers(cx, cz)) {
                    val p = center.position
                    val shapeReach = center.radius + g.skew + 2
                    if (p.x - shapeReach < minX + width && p.x + shapeReach > minX && p.z - shapeReach < minZ + depth && p.z + shapeReach > minZ)
                        result.overlay(shape(center))
                }
            }
        }
        for (cx in ((minX - 19) shr 4)..((minX + width - 5) shr 4)) {
            for (cz in ((minZ - 19) shr 4)..((minZ + depth - 5) shr 4)) debris(cx, cz, result)
        }
        return result
    }

    private fun describe(x: Int, z: Int): Description {
        val random = Random((x + z * 3067).toLong())
        val y = random.nextInt(g.maxY - g.minY) + g.minY
        val radius = random.nextInt(g.maxRadius - g.minRadius) + g.minRadius
        val core = field.cores.choose(random, radius)
        var shell = if (random.nextInt(g.shellChance) == 0) field.shells.choose(random, radius) else null
        val hollowSize = random.nextFloat() * (g.maxHollow - g.minHollow) + g.minHollow
        val hollow = random.nextInt(g.hollowChance) == 0 && radius >= g.minHollowRadius
        if (hollow) shell = field.hollowShell
        return Description(AsteroidCenter(BlockPos(x, y, z), radius, core.block, hollow), core, shell, hollowSize, random)
    }

    /** The whole asteroid, built outside the cache lock so worldgen threads build different asteroids at once. */
    private fun shape(center: AsteroidCenter): FieldVolume =
        synchronized(shapes) { shapes[center.position] }
            ?: build(center).let { built -> synchronized(shapes) { shapes.getOrPut(center.position) { built } } }

    private fun build(center: AsteroidCenter): FieldVolume {
        val description = describe(center.position.x, center.position.z)
        val radius = center.radius
        val reach = radius + g.skew + 2
        val p = center.position
        val volume = FieldVolume(p.x - reach, p.y - reach, p.z - reach, reach * 2, reach * 2, reach * 2)
        val offsets = floatArrayOf(
            pointHash(p.x, p.y, p.z) * 256,
            pointHash(p.x * 7, p.y * 11, p.z * 13) * 256,
            pointHash(p.x * 17, p.y * 23, p.z * 29) * 256,
        )
        val frequency = 1f / radius
        val sizeX = FloatArray(volume.height * volume.depth) { index ->
            radius + skewX.gradient(index.div(volume.depth) + offsets[1], volume.minZ + index.rem(volume.depth) + offsets[2], .005f, frequency,
                g.skew.toFloat())
        }
        val sizeZ = FloatArray(volume.width * volume.height) { index ->
            radius + skewZ.gradient(volume.minX + index.div(volume.height) + offsets[0], index.rem(volume.height) + offsets[1], frequency, frequency,
                g.skew.toFloat())
        }
        val yModifiers = FloatArray(volume.width * volume.depth) { index ->
            skewY.gradient(volume.minX + index.div(volume.depth) + offsets[0], volume.minZ + index.rem(volume.depth) + offsets[2], frequency, .005f,
                g.skew.toFloat())
        }
        fun floor(x: Int, z: Int) = (p.y - radius / 4 + yModifiers[(x - volume.minX) * volume.depth + z - volume.minZ] * 1.5f).toInt()
        for (x in volume.maxX - 1 downTo volume.minX) for (z in volume.minZ until volume.maxZ) {
            val modifier = yModifiers[(x - volume.minX) * volume.depth + z - volume.minZ]
            val sy = radius + modifier
            val terrainY = floor(x, z)
            val terrainYY = (p.y - 1 - radius / 4 + modifier * 1.5f).toInt()
            for (y in volume.minY until volume.maxY) {
                val dx = (p.x - x) / sizeX[(y - volume.minY) * volume.depth + z - volume.minZ]
                val dz = (p.z - z) / sizeZ[(x - volume.minX) * volume.height + y - volume.minY]
                val dy = p.y - y
                val base = dx * dx + dy * dy / (sy * sy) + dz * dz
                val distance = base + turbulence.turbulence(x, y, z)
                if (center.hollow && distance <= description.hollowSize && base + turbulence.turbulence(x, y + 1, z) <= 1 && y - 1 == terrainYY)
                    volume[x, y + 1, z] = field.interior.light
                if (distance <= 1) {
                    volume[x, y, z] = when {
                        center.hollow && distance <= description.hollowSize -> when {
                            y == terrainY -> field.interior.grass
                            y < terrainY -> field.interior.dirt
                            else -> field.interior.air
                        }
                        distance <= description.core.thickness -> if (description.random.nextBoolean()) description.core.block else field.rock
                        description.shell != null && distance >= 1 - description.shell.thickness -> description.shell.block
                        else -> field.fill
                    }
                }
            }
        }
        if (center.hollow) {
            val rockBlocks = field.cores.take(3).map { it.block.block }.toSet()
            for (x in volume.minX until volume.maxX) for (z in volume.minZ until volume.maxZ) for (y in volume.minY until volume.maxY) {
                val state = volume[x, y, z]
                if (volume[x, y + 1, z].isAir && (state.block in rockBlocks || state == field.interior.grass) && description.random.nextInt(20) == 0)
                    volume[x, y, z] = field.interior.light
            }
            val decorations = HollowPopulation(field.interior, volume, challengePopulation = field.biome.`is`(Foundation.id("asteroids")))
            for (cx in (volume.minX shr 4)..((volume.maxX - 1) shr 4)) for (cz in (volume.minZ shr 4)..((volume.maxZ - 1) shr 4)) {
                val offset = if (populationRandom(cx, cz).nextBoolean()) 4 else 0
                decorations.populate(cx * 16 + offset, cz * 16 + offset, populationRandom(cx, cz)) { x, z ->
                    if (x in volume.minX until volume.maxX && z in volume.minZ until volume.maxZ) floor(x, z) else 1
                }
            }
        }
        if (!field.litAir.`is`(Blocks.AIR)) {
            for (x in volume.minX + 1 until volume.maxX) for (z in volume.minZ until volume.maxZ) for (y in volume.minY until volume.maxY) {
                if (!volume[x, y, z].isAir && volume[x - 1, y, z].isAir) volume[x - 1, y, z] = field.litAir
            }
        }
        return volume
    }

    private fun populationRandom(cx: Int, cz: Int) = Random((cx * populationX + cz * populationZ) xor seed)

    private fun debris(cx: Int, cz: Int, result: FieldVolume) {
        val random = populationRandom(cx, cz)
        if (!random.nextBoolean()) return
        val count = pointHash(cx, 0, cz).toDouble().coerceIn(.4, 1.0) * 200 * (density.density(cx * 16, cz * 16) * .54) + 50
        val parity = random.nextInt(2)
        var i = 0
        while (i++ < count) {
            val y = random.nextInt(g.maxY - g.minY) + g.minY
            if (parity != (y / 16) % 2) continue
            val x = cx * 16 + 4 + random.nextInt(16)
            val z = cz * 16 + 4 + random.nextInt(16)
            val state = field.debris.ores.firstOrNull { random.nextInt(it.chance) == 0 }?.block ?: field.debris.block
            result[x, y, z] = state
        }
    }

    private data class Description(
        val center: AsteroidCenter, val core: AsteroidMaterial, val shell: AsteroidMaterial?,
        val hollowSize: Float, val random: Random,
    )
}

/** A world-coordinate buffer. Null cells do not overwrite earlier asteroids; explicit air hollows them. */
class FieldVolume(val minX: Int, val minY: Int, val minZ: Int, val width: Int, val height: Int, val depth: Int) {
    val maxX get() = minX + width
    val maxY get() = minY + height
    val maxZ get() = minZ + depth
    private val states = arrayOfNulls<BlockState>(width * height * depth)

    private fun contains(x: Int, y: Int, z: Int) = x in minX until maxX && y in minY until maxY && z in minZ until maxZ
    private fun index(x: Int, y: Int, z: Int) = ((x - minX) * depth + z - minZ) * height + y - minY

    operator fun get(x: Int, y: Int, z: Int): BlockState =
        if (contains(x, y, z)) states[index(x, y, z)] ?: AIR else AIR

    operator fun set(x: Int, y: Int, z: Int, state: BlockState) {
        if (contains(x, y, z)) states[index(x, y, z)] = state
    }

    internal fun overlay(other: FieldVolume) {
        for (x in maxOf(minX, other.minX) until minOf(maxX, other.maxX)) {
            for (z in maxOf(minZ, other.minZ) until minOf(maxZ, other.maxZ)) {
                for (y in maxOf(minY, other.minY) until minOf(maxY, other.maxY)) {
                    other.states[other.index(x, y, z)]?.let { set(x, y, z, it) }
                }
            }
        }
    }

    fun sameBlocks(other: FieldVolume) = minX == other.minX && minY == other.minY && minZ == other.minZ &&
        width == other.width && height == other.height && depth == other.depth && states.contentEquals(other.states)

    private companion object {
        val AIR = Blocks.AIR.defaultBlockState()
    }
}
