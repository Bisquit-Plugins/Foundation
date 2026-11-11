package host.bisquit.space.world.terrain

import net.minecraft.util.Mth
import java.util.Random

/** Bulk octave noise, including the Y-cell gradient reuse that shapes the original density fields. */
internal class LegacyDensityNoise(random: Random, octaves: Int) {
    private val noises = List(octaves) { Lattice(random) }

    fun grid(x: Int, z: Int, width: Int, height: Int, depth: Int, sx: Double, sy: Double, sz: Double): DoubleArray {
        val result = DoubleArray(width * height * depth)
        var scale = 1.0
        for (noise in noises) {
            fun offset(value: Int, frequency: Double): Double {
                val coordinate = value.toDouble() * scale * frequency
                val whole = Mth.lfloor(coordinate)
                return coordinate - whole + whole % 16777216L
            }
            noise.add(result, offset(x, sx), offset(z, sz), width, height, depth, sx * scale, sy * scale, sz * scale, scale)
            scale /= 2.0
        }
        return result
    }

    private class Lattice(random: Random) {
        val x = random.nextDouble() * 256.0
        val y = random.nextDouble() * 256.0
        val z = random.nextDouble() * 256.0
        val permutation = IntArray(512) { it and 255 }

        init {
            for (i in 0..255) {
                val j = random.nextInt(256 - i) + i
                permutation[i] = permutation[j].also { permutation[j] = permutation[i] }
                permutation[i + 256] = permutation[i]
            }
        }

        fun add(result: DoubleArray, ox: Double, oz: Double, width: Int, height: Int, depth: Int, sx: Double, sy: Double, sz: Double, scale: Double) {
            var index = 0
            var lastY = -1
            var g00 = 0.0
            var g10 = 0.0
            var g01 = 0.0
            var g11 = 0.0
            val amplitude = 1.0 / scale
            for (ix in 0 until width) {
                val px = ox + ix.toDouble() * sx + x
                val cellX = Mth.floor(px)
                val fx = px - cellX
                val cx = cellX and 255
                val u = fade(fx)
                for (iz in 0 until depth) {
                    val pz = oz + iz.toDouble() * sz + z
                    val cellZ = Mth.floor(pz)
                    val fz = pz - cellZ
                    val cz = cellZ and 255
                    val w = fade(fz)
                    for (iy in 0 until height) {
                        val py = iy.toDouble() * sy + y
                        val cellY = if (height == 1) 0 else Mth.floor(py)
                        val fy = if (height == 1) 0.0 else py - cellY
                        val cy = cellY and 255
                        if (iy == 0 || cy != lastY) {
                            lastY = cy
                            val a = permutation[cx] + cy
                            val aa = permutation[a] + cz
                            val ab = permutation[a + 1] + cz
                            val b = permutation[cx + 1] + cy
                            val ba = permutation[b] + cz
                            val bb = permutation[b + 1] + cz
                            g00 = Mth.lerp(u, grad(permutation[aa], fx, fy, fz), grad(permutation[ba], fx - 1, fy, fz))
                            g01 = Mth.lerp(u, grad(permutation[aa + 1], fx, fy, fz - 1), grad(permutation[ba + 1], fx - 1, fy, fz - 1))
                            if (height != 1) {
                                g10 = Mth.lerp(u, grad(permutation[ab], fx, fy - 1, fz), grad(permutation[bb], fx - 1, fy - 1, fz))
                                g11 = Mth.lerp(u, grad(permutation[ab + 1], fx, fy - 1, fz - 1), grad(permutation[bb + 1], fx - 1, fy - 1, fz - 1))
                            }
                        }
                        val value = if (height == 1) Mth.lerp(w, g00, g01) else Mth.lerp(w, Mth.lerp(fade(fy), g00, g10), Mth.lerp(fade(fy), g01, g11))
                        result[index++] += value * amplitude
                    }
                }
            }
        }
    }

    companion object {
        /** Consumes the constructor draws of unused improved or simplex noise instances. */
        fun skip(random: Random, count: Int) {
            repeat(count) {
                repeat(3) { random.nextDouble() }
                for (i in 0..255) random.nextInt(256 - i)
            }
        }

        private fun fade(t: Double) = t * t * t * (t * (t * 6.0 - 15.0) + 10.0)

        private val gx = intArrayOf(1, -1, 1, -1, 1, -1, 1, -1, 0, 0, 0, 0, 1, 0, -1, 0)
        private val gy = intArrayOf(1, 1, -1, -1, 0, 0, 0, 0, 1, -1, 1, -1, 1, -1, 1, -1)
        private val gz = intArrayOf(0, 0, 0, 0, 1, 1, -1, -1, 1, 1, -1, -1, 0, 1, 0, -1)
        private fun grad(hash: Int, x: Double, y: Double, z: Double): Double {
            val i = hash and 15
            return gx[i] * x + gy[i] * y + gz[i] * z
        }
    }
}
