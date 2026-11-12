package host.bisquit.foundation.world.asteroids

import java.util.Random
import kotlin.math.abs

/** Galacticraft's float Gradient/Billowed noise, including FishyNoise's xor permutation shuffle. */
internal class FieldNoise(seed: Long) {
    private val perm = IntArray(512) { it and 255 }
    private val offsetX: Float
    private val offsetY: Float
    private val offsetZ: Float

    init {
        val offsets = Random(seed)
        offsetX = offsets.nextFloat() / 2 + .01f
        offsetY = offsets.nextFloat() / 2 + .01f
        offsetZ = offsets.nextFloat() / 2 + .01f
        val shuffle = Random(seed)
        for (i in 0 until 256) {
            val j = shuffle.nextInt(256)
            perm[i] = perm[i] xor perm[j]
            perm[j] = perm[i] xor perm[j]
            perm[i] = perm[i] xor perm[j]
        }
        perm.copyInto(perm, 256, 0, 256)
    }

    fun gradient(x: Float, y: Float, fx: Float, fy: Float, amplitude: Float) =
        noise2(x * fx + offsetX, y * fy + offsetY) * amplitude

    fun turbulence(x: Int, y: Int, z: Int) =
        noise3(x * .08f + offsetX, y * .08f + offsetY, z * .08f + offsetZ) * .5f

    fun density(x: Int, z: Int): Float {
        val nx = x * .009f
        val nz = z * .009f
        return abs(noise2(nx + offsetX, nz + offsetY) * .6f) +
            abs(noise2(nx + nx + offsetX, nz + nz + offsetY) * .6f * .25f)
    }

    private fun noise2(px: Float, py: Float): Float {
        val ix = if (px > 0) px.toInt() else px.toInt() - 1
        val iy = if (py > 0) py.toInt() else py.toInt() - 1
        val x = px - ix
        val y = py - iy
        val cx = ix and 255
        val cy = iy and 255
        val u = fade(x)
        val v = fade(y)
        val row = perm[cy] + cx
        val next = perm[cy + 1] + cx
        val g00 = dot2(perm[row], x, y)
        val g01 = dot2(perm[next], x, y - 1)
        val g11 = dot2(perm[next + 1], x - 1, y - 1)
        val g10 = dot2(perm[row + 1], x - 1, y)
        val first = g00 + u * (g10 - g00)
        return first + v * (g01 + u * (g11 - g01) - first)
    }

    private fun noise3(px: Float, py: Float, pz: Float): Float {
        val ix = if (px > 0) px.toInt() else px.toInt() - 1
        val iy = if (py > 0) py.toInt() else py.toInt() - 1
        val iz = if (pz > 0) pz.toInt() else pz.toInt() - 1
        val x = px - ix
        val y = py - iy
        val z = pz - iz
        val cx = ix and 255
        val cy = iy and 255
        val cz = iz and 255
        val u = fade(x)
        val v = fade(y)
        val w = fade(z)
        val row = perm[cz] + cy
        val next = perm[cz + 1] + cy
        val yz = perm[row] + cx
        val y1z = perm[row + 1] + cx
        val yz1 = perm[next] + cx
        val y1z1 = perm[next + 1] + cx
        val g000 = dot3(perm[yz], x, y, z)
        val g100 = dot3(perm[yz + 1], x - 1, y, z)
        val g010 = dot3(perm[y1z], x, y - 1, z)
        val g110 = dot3(perm[y1z + 1], x - 1, y - 1, z)
        val g001 = dot3(perm[yz1], x, y, z - 1)
        val g101 = dot3(perm[yz1 + 1], x - 1, y, z - 1)
        val g011 = dot3(perm[y1z1], x, y - 1, z - 1)
        val g111 = dot3(perm[y1z1 + 1], x - 1, y - 1, z - 1)
        val f1 = g000 + u * (g100 - g000)
        val f2 = g010 + u * (g110 - g010)
        val f3 = g001 + u * (g101 - g001)
        val f4 = g011 + u * (g111 - g011)
        val first = f1 + v * (f2 - f1)
        return first + w * (f3 + v * (f4 - f3) - first)
    }

    private fun fade(t: Float) = t * t * t * (t * (t * 6 - 15) + 10)

    private fun dot2(hash: Int, x: Float, y: Float): Float {
        val i = (hash and 15) * 2
        return GRAD2[i] * x + GRAD2[i + 1] * y
    }

    private fun dot3(hash: Int, x: Float, y: Float, z: Float): Float {
        val i = (hash and 15) * 3
        return GRAD3[i] * x + GRAD3[i + 1] * y + GRAD3[i + 2] * z
    }

    private companion object {
        val GRAD2 = floatArrayOf(
            1f, 0f, .9239f, .3827f, .707107f, .707107f, .3827f, .9239f,
            0f, 1f, -.3827f, .9239f, -.707107f, .707107f, -.9239f, .3827f,
            -1f, 0f, -.9239f, -.3827f, -.707107f, -.707107f, -.3827f, -.9239f,
            0f, -1f, .3827f, -.9239f, .707107f, -.707107f, .9239f, -.3827f,
        )
        val GRAD3 = intArrayOf(
            1, 1, 0, -1, 1, 0, 1, -1, 0, -1, -1, 0,
            1, 0, 1, -1, 0, 1, 1, 0, -1, -1, 0, -1,
            0, 1, 1, 0, -1, 1, 0, 1, -1, 0, -1, -1,
            1, 1, 0, -1, 1, 0, 0, -1, 1, 0, -1, -1,
        )
    }
}

internal fun pointHash(x: Int, y: Int, z: Int, positive: Boolean = false): Float {
    var n = x + z * 57 + y * 571
    n = n xor (n shl 13)
    val mask = if (positive) 0x3fffffff else 0x7fffffff
    n = (n * (n * n * 15731 + 789221) + 1376312589) and mask
    return 1f - n / 1073741824f
}
