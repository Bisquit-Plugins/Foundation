package host.bisquit.foundation.map

import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.rocket.RocketEngine
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/** Distance, tier, fuel return and transit speed used by the celestial map. */
data class MapRoute(val tier: Int, val fuel: Int, val duration: Double, val speed: Long, val allowed: Boolean) {
    companion object {
        fun between(bodies: MapBodies, source: MapBody, target: MapBody, rocketTier: Int, engine: RocketEngine, fuel: Int, creative: Boolean): MapRoute {
            fun planet(body: MapBody) = if (body.role == MapRole.SATELLITE) bodies.parentOf(body) ?: body else body
            val from = planet(source)
            val to = planet(target)
            val originSystem = bodies.systemOf(from)
            val targetSystem = bodies.systemOf(to)
            val sameSystem = originSystem == targetSystem
            val start = from.body.orbit?.distance ?: 0f
            val end = to.body.orbit?.distance ?: 0f
            val child = target.role == MapRole.SATELLITE
            val distance = if (source.key == target.key) 0.0 else abs(floor(((start - end) * 100f).toDouble())) / 100.0 +
                when {
                    child -> (target.body.orbit?.distance ?: 0f) / 100.0
                    source.role == MapRole.SATELLITE -> (source.body.orbit?.distance ?: 0f) / 100.0
                    else -> 0.0
                }
            val separation = originSystem?.body?.galaxyPosition?.let { a -> targetSystem?.body?.galaxyPosition?.let(a::distanceTo) } ?: 0.0
            val time = when {
                sameSystem -> (distance * 70).roundToInt().toDouble()
                child -> floor(separation / 200) * floor(((start + end) * 100f).toDouble()) * 10
                else -> (floor(separation / 100) * 100 - abs(floor(((start + end) * 100f).toDouble()))) * 10
            }
            val maximum = bodies.all.maxOfOrNull { it.body.tier ?: 0 } ?: 6
            val needed = if (!sameSystem) maximum else (0..maximum).lastOrNull { distance >= (if (child) 0.25 else 0.2) * it }
                ?.let { minOf(it + 1, maximum) } ?: 1
            val remaining = (fuel - fuel * (distance / rocketTier.coerceAtLeast(1))).roundToInt()
            val engineSpeed = when (engine) {
                RocketEngine.FUEL_ENGINE -> 0
                RocketEngine.ION_ENGINE -> 4
                RocketEngine.PLASMA_ENGINE -> 8
                RocketEngine.SUBLIGHT_ENGINE -> 100
                RocketEngine.BLACKHOLE_ENGINE -> 1000
            }
            val speed = (AdminConfig.speedTimeTravel.get().toLong() - 1 + rocketTier + engineSpeed).coerceAtLeast(1)
            val allowed = creative || remaining >= 0 && (sameSystem || !AdminConfig.enableSublightEngine.get() || engine >= RocketEngine.SUBLIGHT_ENGINE)
            return MapRoute(needed, remaining.coerceAtLeast(0), (if (time <= 0) 10.0 else time) * 200, speed, allowed)
        }
    }
}
