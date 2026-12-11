package host.bisquit.foundation.sky.client

import host.bisquit.foundation.sky.Angle
import host.bisquit.foundation.sky.ColorCurve
import host.bisquit.foundation.sky.FogDensity
import host.bisquit.foundation.sky.ImageLight
import host.bisquit.foundation.sky.Motion
import host.bisquit.foundation.sky.SkyColor
import host.bisquit.foundation.sky.SkyProfile
import host.bisquit.foundation.space.celestialBody
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.resources.Identifier
import net.minecraft.util.Mth
import net.minecraft.world.attribute.EnvironmentAttributes
import net.minecraft.world.phys.Vec3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Everything a sky draws from at one moment, read from the level once when the frame is extracted so that drawing never
 * touches the level. [dayTime] is the level's own clock unless a caller asks about another moment.
 */
class SkyState(level: ClientLevel, val profile: SkyProfile, val partialTick: Float, val camera: Vec3,
    val dayTime: Long = level.defaultClockTime) {
    private val body = level.celestialBody?.value()
    val dayLength = body?.environment?.dayLength ?: 24000L
    val angle = profile.fixedAngle ?: celestialAngle(dayLength)
    val rain = level.getRainLevel(partialTick)
    val thunder = level.getThunderLevel(partialTick)
    val raining = level.isRaining
    val stormDimming = (1f - rain).coerceAtLeast(.3f)
    val moonPhase = Math.floorMod(dayTime / 24000L, 8L).toInt()
    /** Vanilla's horizon: the bottom of a superflat world, sea level elsewhere; only flat worlds have a short void darkness range. */
    val horizonHeight = if (level.levelData.voidDarknessOnsetRange() == 1f) level.minY.toDouble() else 63.0

    /** The texture of this body seen from above, drawn below the sky. */
    val icon: Identifier? = body?.icon
    private val spawnZ = level.respawnData.pos().z

    /** Vanilla's sky color here, for profiles that keep it. */
    private val vanillaSky = if (profile.vanillaSky) level.environmentAttributes().getValue(EnvironmentAttributes.SKY_COLOR, camera) else null

    val stars: Float = run {
        var darkness = (1f - (Mth.cos(angle * PI * 2) * 2f + .25f)).coerceIn(0f, 1f)
        if (profile.density == FogDensity.BARNARDA_C1) darkness *= 1f - rain * 5f / 6f
        val amplitude = if (profile.worldClass == "WorldProviderBarnarda_C_WE" && raining) .2f else profile.stars.amplitude
        darkness * darkness * amplitude + profile.stars.base
    }
    val renderedStars = (if (raining) stars * stormDimming else stars) - (1f - density()) +
        if (camera.y > 150.0) (camera.y / 1000.0).toFloat() else 0f
    val sun: Float = run {
        val data = profile.sun
        var brightness = data.daylight - (data.darken - (Mth.cos(angle * PI * 2) * 2f + .2f)).coerceIn(0f, 1f)
        if (data.weatherDimming) {
            brightness *= 1f - rain * 5f / 16f
            brightness *= 1f - thunder * 5f / 16f
        }
        if (profile.density == FogDensity.MARS || profile.density == FogDensity.BARNARDA_C1) brightness *= 1f - rain * 5f / 6f
        val degrees = angle * 360f % 360f
        if (profile.worldClass == "WorldProviderPhobos" && degrees >= 45f && degrees < 90f) (.9f - (degrees - 45f) % 100f / 30f).coerceAtLeast(.2f)
        else brightness * data.multiplier + data.minimum
    }

    /** The sky's color: vanilla's for profiles that keep it, otherwise [ColorCurve] through the day. */
    val skyColor: Vec3 get() = vanillaSky?.let { Vec3(it.x().toDouble(), it.y().toDouble(), it.z().toDouble()) } ?: color(profile.sky)

    fun color(curve: ColorCurve): Vec3 {
        val rainy = curve.rainyColor
        if (raining && rainy != null) return Vec3(rainy.red.toDouble(), rainy.green.toDouble(), rainy.blue.toDouble())
        val day = if (curve.constant) 1f else (curve.daylight - stars - rain * curve.rainDarkening).coerceAtLeast(0f)
        val night = if (curve.constant) 0f else stars
        return Vec3(
            (curve.color.red * day + curve.night.red * night).toDouble(),
            (curve.color.green * day + curve.night.green * night).toDouble(),
            (curve.color.blue * day + curve.night.blue * night).toDouble(),
        )
    }

    fun density() = when (profile.density) {
        FogDensity.NONE -> 1f
        FogDensity.MARS -> if (rain > 0f) (1f - rain).coerceAtLeast(.3f) else 1f
        FogDensity.TITAN -> .97f
        FogDensity.PROXIMA -> when (moonPhase) { 0 -> .8f; 1 -> .95f; 3 -> .85f; else -> 1f }
        FogDensity.BARNARDA_C1 -> if (rain > 0f) (1f - rain).coerceAtLeast(.3f) else .93f
        FogDensity.TAUCETI_F -> if (raining) .92f else .95f
    }

    fun light(light: ImageLight) = when (light) {
        ImageLight.CONSTANT -> 1f
        ImageLight.STARS -> stars
        ImageLight.SUN -> if (raining) sun * stormDimming else sun
        ImageLight.STORM -> 1f - rain
        ImageLight.TITAN -> (if (raining) 1f - rain / 4f else 1.1f) - stars
    }

    fun angle(value: Angle): Float = value.offset + when (value.motion) {
        Motion.FIXED -> 0f
        Motion.DAY -> angle * 360f * value.multiplier
        Motion.PERIOD -> celestialAngle((dayLength * value.period).toLong()) * 360f * value.multiplier
        Motion.SINE -> (sin((angle * 360f / value.divisor).toDouble()) * value.multiplier).toFloat()
        Motion.EARTH_POSITION -> (spawnZ - camera.z - 20000).toFloat() * .01f
    }

    fun atmosphereColor(color: SkyColor, light: ImageLight, offset: Float): SkyColor {
        val brightness = when {
            light == ImageLight.STARS && offset != 0f -> offset - stars
            light == ImageLight.SUN -> sun + offset
            else -> light(light) + offset
        }
        return SkyColor(color.red * brightness, color.green * brightness, color.blue * brightness)
    }

    private fun celestialAngle(period: Long): Float {
        val length = if (period == 0L) Long.MAX_VALUE else period
        var value = ((dayTime % length).toFloat() + partialTick) / length - .25f
        if (value < 0f) value++
        if (value > 1f) value--
        val original = value
        value = 1f - ((cos(value * PI) + 1.0) / 2.0).toFloat()
        value = original + (value - original) / 3f
        return value
    }
}
