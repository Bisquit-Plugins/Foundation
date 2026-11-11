package host.bisquit.space.world.terrain

import host.bisquit.space.world.asteroids.FieldNoise
import java.util.Random

internal fun lakesGradientRandom(seed: Long) = Random(seed).apply {
    LegacyDensityNoise.skip(this, 30)
    nextLong()
    LegacyDensityNoise.skip(this, 52)
}

/** The float Gradient API used by AsmodeusCore's surface providers. */
internal class FloatGradientNoise(seed: Long, private val octaves: Int) {
    private val noise = FieldNoise(seed)

    fun sample(x: Double, z: Double, frequency: Double): Float {
        var nx = x.toFloat() * frequency.toFloat()
        var nz = z.toFloat() * frequency.toFloat()
        var amplitude = 1f
        var sum = 0f
        repeat(octaves) {
            sum += noise.gradient(nx, nz, 1f, 1f, amplitude)
            nx *= 2
            nz *= 2
            amplitude *= .25f
        }
        return sum
    }
}
