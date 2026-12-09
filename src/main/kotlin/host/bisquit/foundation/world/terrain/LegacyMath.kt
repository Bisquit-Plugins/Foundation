package host.bisquit.foundation.world.terrain

/**
 * Minecraft's sine table read the way it was before 26.3, with a float index: terrain ported from 1.12 keeps its exact
 * values, which 26.3's double-precision `Mth.sin` would shift by one table step for some angles.
 */
object LegacyMath {
    private val SIN = FloatArray(65536) { kotlin.math.sin(it * Math.PI * 2.0 / 65536.0).toFloat() }

    fun sin(value: Float) = SIN[(value * 10430.378f).toInt() and 65535]

    fun cos(value: Float) = SIN[(value * 10430.378f + 16384f).toInt() and 65535]
}
