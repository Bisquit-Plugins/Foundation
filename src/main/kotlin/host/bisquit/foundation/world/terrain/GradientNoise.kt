package host.bisquit.foundation.world.terrain

import java.util.Random

/**
 * Galacticraft's 2D gradient noise: [octaves] layers of Perlin-style noise, each at twice the frequency and
 * [persistence] times the amplitude of the last. The frequency is given per sample so one instance is safe to share
 * between threads.
 */
class GradientNoise(seed: Long, private val octaves: Int, private val persistence: Double = 0.25) {
    private val perm = IntArray(512)
    private val offsetX: Double
    private val offsetZ: Double

    init {
        Random(seed).let {
            offsetX = it.nextFloat() / 2.0
            offsetZ = it.nextFloat() / 2.0
        }
        val shuffle = Random(seed)
        for (i in 0 until 256) perm[i] = i
        for (i in 0 until 256) {
            val j = shuffle.nextInt(256)
            perm[i] = perm[i] xor perm[j]
            perm[j] = perm[i] xor perm[j]
            perm[i] = perm[i] xor perm[j]
        }
        perm.copyInto(perm, 256, 0, 256)
    }

    fun sample(x: Double, z: Double, frequency: Double): Double {
        var fx = x * frequency
        var fz = z * frequency
        var amplitude = 1.0
        var sum = 0.0
        repeat(octaves) {
            sum += noise(fx + offsetX, fz + offsetZ) * amplitude
            fx *= 2
            fz *= 2
            amplitude *= persistence
        }
        return sum
    }

    private fun noise(xIn: Double, yIn: Double): Double {
        var cellX = if (xIn > 0) xIn.toInt() else xIn.toInt() - 1
        var cellY = if (yIn > 0) yIn.toInt() else yIn.toInt() - 1
        val x = xIn - cellX
        val y = yIn - cellY
        cellX = cellX and 0xFF
        cellY = cellY and 0xFF
        val u = x * x * x * (x * (x * 6 - 15) + 10)
        val v = y * y * y * (y * (y * 6 - 15) + 10)
        val row = perm[cellY] + cellX
        val nextRow = perm[cellY + 1] + cellX
        val g00 = dot(perm[row], x, y)
        val g01 = dot(perm[nextRow], x, y - 1)
        val g11 = dot(perm[nextRow + 1], x - 1, y - 1)
        val g10 = dot(perm[row + 1], x - 1, y)
        val bottom = g00 + u * (g10 - g00)
        return bottom + v * (g01 + u * (g11 - g01) - bottom)
    }

    private fun dot(hash: Int, x: Double, y: Double): Double {
        val i = (hash and 0xF) * 2
        return GRADIENTS[i].toFloat().toDouble() * x + GRADIENTS[i + 1].toFloat().toDouble() * y
    }

    private companion object {
        val GRADIENTS = doubleArrayOf(
            1.0, 0.0, 0.9239, 0.3827, 0.707107, 0.707107, 0.3827, 0.9239,
            0.0, 1.0, -0.3827, 0.9239, -0.707107, 0.707107, -0.9239, 0.3827,
            -1.0, 0.0, -0.9239, -0.3827, -0.707107, -0.707107, -0.3827, -0.9239,
            0.0, -1.0, 0.3827, -0.9239, 0.707107, -0.707107, 0.9239, -0.3827,
        )
    }
}
