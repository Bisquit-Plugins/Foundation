package host.bisquit.foundation.world.engine

import host.bisquit.foundation.world.terrain.LegacyMath
import net.minecraft.util.Mth
import net.minecraft.world.level.levelgen.RandomSupport
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

/**
 * World Engine's 2D gradient noise: a hashed lattice of unit vectors, cosine-smoothed between them, with
 * cells laid out symmetrically around the origin. [sample] sums octaves the way [Noise] describes.
 */
class EngineNoise(seed: Long) {
    private val base = RandomSupport.mixStafford13(seed)

    fun sample(noise: Noise, x: Double, z: Double): Double {
        var result = 0.0
        var weight = 1.0
        var nx = x
        var nz = z
        repeat(noise.octaves) {
            result += octave(nx / noise.scale, nz / noise.scale) * weight
            weight *= noise.persistence
            nx *= 2.0
            nz *= 2.0
        }
        return noise.height + result * noise.amplitude
    }

    private fun octave(x: Double, z: Double): Double {
        val cellX = x.toLong()
        val cellZ = z.toLong()
        val sx = if (abs(x) != x) -1L else 1L
        val sz = if (abs(z) != z) -1L else 1L
        val fx = abs(x) - abs(cellX)
        val fz = abs(z) - abs(cellZ)
        val px = sx * fx
        val pz = sz * fz
        val top = Mth.lerp(smooth(fx), dot(cellX, cellZ, px, pz), dot(cellX + sx, cellZ, px - sx, pz))
        val bottom = Mth.lerp(smooth(fx), dot(cellX, cellZ + sz, px, pz - sz), dot(cellX + sx, cellZ + sz, px - sx, pz - sz))
        return Mth.lerp(smooth(fz), top, bottom)
    }

    private fun dot(cellX: Long, cellZ: Long, dx: Double, dz: Double): Double {
        val angle = (hash(cellX, cellZ) * PI).toFloat()
        return LegacyMath.cos(angle) * dx + LegacyMath.sin(angle) * dz
    }

    private fun hash(x: Long, z: Long): Double {
        var n = base + x * 4 + z * 341
        n = (n shl 13) xor n
        return 1.0 - ((n * (n * n * 15731L + 789221L) + 1376312589L) and 0x7fffffffL) / 1.073741824E9
    }

    private fun smooth(t: Double) = (1.0 - cos(t * PI)) / 2.0
}

/**
 * Where craters fall: Galacticraft's low-frequency gradient noise gates a per-column hash, so craters cluster
 * into fields. [hit] is true for a column that is a crater centre.
 */
class CraterNoise(seed: Long) {
    private val perm = IntArray(512)
    private val offsetX: Float
    private val offsetZ: Float

    init {
        val offsets = Random(seed)
        offsetX = offsets.nextFloat() / 2 + 0.01f
        offsetZ = offsets.nextFloat() / 2 + 0.01f
        val shuffle = Random(seed)
        for (i in 0 until 256) perm[i] = i
        for (i in 0 until 256) {
            val j = shuffle.nextInt(256)
            // Deliberately an xor swap: it zeroes the entry when i == j, which shapes the crater fields.
            perm[i] = perm[i] xor perm[j]
            perm[j] = perm[i] xor perm[j]
            perm[i] = perm[i] xor perm[j]
        }
        perm.copyInto(perm, 256, 0, 256)
    }

    fun hit(x: Int, z: Int, rarity: Int): Boolean {
        val roll = abs(pointHash(x, z * 1000))
        return roll * rarity < 1.0 && roll < gradient(x * FREQUENCY + offsetX, z * FREQUENCY + offsetZ) / rarity
    }

    private fun pointHash(x: Int, z: Int): Double {
        var n = x + z * 57
        n = (n shl 13) xor n
        return 1.0 - ((n * (n * n * 15731 + 789221) + 1376312589) and 0x7fffffff) / 1073741824.0
    }

    private fun gradient(xIn: Float, yIn: Float): Float {
        var cellX = if (xIn > 0) xIn.toInt() else xIn.toInt() - 1
        var cellY = if (yIn > 0) yIn.toInt() else yIn.toInt() - 1
        val x = xIn - cellX
        val y = yIn - cellY
        cellX = cellX and 255
        cellY = cellY and 255
        val u = x * x * x * (x * (x * 6 - 15) + 10)
        val v = y * y * y * (y * (y * 6 - 15) + 10)
        val row = perm[cellY] + cellX
        val nextRow = perm[cellY + 1] + cellX
        val g00 = grad(perm[row], x, y)
        val g01 = grad(perm[nextRow], x, y - 1)
        val g11 = grad(perm[nextRow + 1], x - 1, y - 1)
        val g10 = grad(perm[row + 1], x - 1, y)
        val lerpX0 = g00 + u * (g10 - g00)
        return lerpX0 + v * (g01 + u * (g11 - g01) - lerpX0)
    }

    private fun grad(hash: Int, x: Float, y: Float): Float {
        val i = (hash and 15) * 2
        return GRADIENTS[i] * x + GRADIENTS[i + 1] * y
    }

    private companion object {
        const val FREQUENCY = 0.015f
        val GRADIENTS = floatArrayOf(
            1f, 0f, .9239f, .3827f, .707107f, .707107f, .3827f, .9239f,
            0f, 1f, -.3827f, .9239f, -.707107f, .707107f, -.9239f, .3827f,
            -1f, 0f, -.9239f, -.3827f, -.707107f, -.707107f, -.3827f, -.9239f,
            0f, -1f, .3827f, -.9239f, .707107f, -.707107f, .9239f, -.3827f,
        )
    }
}
