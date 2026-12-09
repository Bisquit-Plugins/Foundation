package host.bisquit.foundation.devtour.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.sky.SkyData
import host.bisquit.foundation.sky.SkyProfile
import host.bisquit.foundation.sky.SpecialDrawing
import host.bisquit.foundation.sky.client.SkyState
import host.bisquit.foundation.sky.client.SpaceSkyRenderer
import host.bisquit.foundation.space.CelestialBodies
import host.bisquit.foundation.space.celestialBody
import host.bisquit.foundation.world.station.StationOrbit
import host.bisquit.foundation.world.station.client.PlanetStationSky
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.world.attribute.EnvironmentAttributes
import net.minecraft.world.phys.Vec3
import org.joml.Vector3f
import kotlin.math.atan2
import kotlin.math.hypot

/** Where the sky draws its sun and images, so tours can look straight at them. */
internal object SkyAim {
    private fun profile(level: ClientLevel): SkyProfile? = when (val body = level.celestialBody?.key()) {
        null -> null
        CelestialBodies.OVERWORLD -> SkyData.overworld
        StationOrbit.MARS.body -> PlanetStationSky.MARS.profile
        StationOrbit.VENUS.body -> PlanetStationSky.VENUS.profile
        else -> SkyData.profiles[body.identifier().path]
    }

    /** The sky direction of `sun`, `moon` (opposite it) or of the profile image with index [target] at [dayTime]. */
    private fun direction(level: ClientLevel, camera: Vec3, target: String, dayTime: Long = level.defaultClockTime): Vector3f {
        val profile = profile(level)
        val pose = PoseStack()
        val point = if (target == "sun" || target == "moon") {
            val angle = profile?.let { SkyState(level, it, 0f, camera, dayTime).angle } ?: level.environmentAttributes().getDimensionValue(EnvironmentAttributes.SUN_ANGLE) / 360f
            pose.rotateDegrees(Axis.YP, -90f)
            pose.rotateDegrees(Axis.XP, angle * 360f * if (profile?.special == SpecialDrawing.VENUS) -1f else 1f)
            Vector3f(0f, if (target == "sun") 100f else -100f, 0f)
        } else {
            val sky = checkNotNull(profile) { "no sky profile here" }
            SpaceSkyRenderer(sky).transform(pose, SkyState(level, sky, 0f, camera, dayTime), sky.images[target.toInt()])
            Vector3f(0f, -100f, 0f)
        }
        return pose.last().pose().transformPosition(point)
    }

    private fun pitch(point: Vector3f) = -Math.toDegrees(atan2(point.y, hypot(point.x, point.z)).toDouble()).toFloat()

    /** Yaw and pitch toward `sun` or the profile image with index [target]. */
    fun look(level: ClientLevel, camera: Vec3, target: String): Pair<Float, Float> {
        val point = direction(level, camera, target)
        return Math.toDegrees(atan2(-point.x, point.z).toDouble()).toFloat() to pitch(point)
    }

    /** The day time within [from] to [to] (fractions as for [time]) at which [target] stands highest in the sky. */
    fun seek(level: ClientLevel, camera: Vec3, target: String, from: Double, to: Double): Long =
        (0..95).map { time(level, from + (to - from) * it / 95) }.minBy { pitch(direction(level, camera, target, it)) }

    /** The day time at [fraction] of this body's day past noon: 0 noon, .25 sunset, .5 midnight, .75 sunrise. */
    fun time(level: ClientLevel, fraction: Double): Long {
        val length = level.celestialBody?.value()?.environment?.dayLength?.takeIf { it > 0 } ?: 24000L
        return ((fraction + 1.25) % 1.0 * length).toLong()
    }
}
