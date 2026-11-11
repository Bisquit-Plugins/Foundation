package host.bisquit.space.power

import host.bisquit.space.admin.AdminConfig
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/** Legacy generator outputs in gJ, before the single conversion to FE at the energy buffer. */
object PowerFormula {
    fun sunFraction(time: Long, dayLength: Long = 24000): Float {
        val phase = Math.floorMod(time, dayLength.coerceAtLeast(1)).toDouble() / dayLength.coerceAtLeast(1) - 0.25
        val wrapped = phase - floor(phase)
        return (wrapped * 2 / 3 + (1 - cos(wrapped * Math.PI)) / 6).toFloat()
    }

    fun sunAngle(fraction: Float, offset: Float = 12.5f, retrograde: Boolean = false, tracking: Boolean = false): Float {
        val shift = if (tracking) 0.7845194f else 0.784690560f
        val angle = (fraction + if (fraction < shift) 1 - shift else -shift) * 360 + offset
        return (if (retrograde) 180 - angle else angle) % 360
    }

    fun solarWindBoost(distance: Float): Float = if (distance > 0) (1f / distance).let { it * it } else 0f

    fun solar(samples: Int, sun: Float, panel: Float, multiplier: Float, daytime: Boolean, rain: Boolean, modern: Boolean = false, solarWind: Boolean = false): Int {
        if (!daytime || rain || samples == 0 || multiplier <= 0) return 0
        val difference = (180 - abs((panel + if (modern || solarWind) 0f else 12.5f) % 180 - sun)) / 180
        val coefficient = (if (modern) 4 else if (solarWind) 2 else 1) *
            if (modern || solarWind) AdminConfig.coefficientSolarPanel.get() else 1.0
        val limit = if (modern) 900 else if (solarWind) 450 else 200
        return floor((0.01f * difference * difference * (samples * (abs(difference) * 500f)) * multiplier) * coefficient).toInt().coerceIn(0, limit)
    }

    fun array(litModules: Int, multiplier: Float, daytime: Boolean, rain: Boolean): Int =
        if (!daytime || rain || multiplier <= 0) 0 else floor(litModules * 6.3f * multiplier).toInt().coerceIn(0, 1000)

    fun controller(panels: Int, modernPanels: Int, multiplier: Float, daytime: Boolean, rain: Boolean): Int {
        if (!daytime || rain || multiplier <= 0) return 0
        val heat = floor(0.03f * (9 * 500f + modernPanels * 300) * multiplier * 0.25 * panels * AdminConfig.coefficientSolarPanel.get() / 5).toInt()
        return (heat - 1).coerceAtLeast(0)
    }

    fun windBoost(wind: Float, height: Int, surface: Boolean, thunder: Boolean): Float =
        if (surface) (if (thunder) 3f else 1f) * height / 60f else wind * (height / 60f).roundToInt()

    fun wind(wind: Float, height: Int, clear: Boolean, fan: Int, advanced: Boolean, surface: Boolean = false, thunder: Boolean = false): Int {
        if (!clear || fan !in 0..3) return 0
        val boost = windBoost(wind, height, surface, thunder)
        return (floor((10 + 5f * (fan + 1)) * boost).toInt() * AdminConfig.coefficientWindTurbine.get() * if (advanced) 2 else 1).toInt().coerceIn(0, 450)
    }

    fun geothermal(ticks: Long, validSpout: Boolean, disabled: Boolean = false): Int =
        if (!validSpout || disabled) 0 else floor((sin(ticks / 50.0f) * 0.5f + 0.5f) * (200 - 30) + 30).toInt().coerceIn(0, 200)
}
