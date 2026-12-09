package host.bisquit.foundation.oxygen

import host.bisquit.foundation.space.Environment
import host.bisquit.foundation.space.celestialBody
import net.minecraft.core.BlockPos
import net.minecraft.world.level.Level
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import kotlin.math.floor
import java.util.concurrent.CopyOnWriteArrayList

/** Air that a [BreathableSource] provides, weakest first. */
enum class Air {
    NONE,
    BREATHABLE,

    /** Breathable and held at a comfortable temperature, like air from a distributor with an ambient thermal controller. */
    CONDITIONED,
}

/**
 * Something that makes air breathable where the atmosphere is not: a sealed room, a distributor bubble,
 * the air around a plant. Called on the server for the eyes of players and mobs, so keep it cheap.
 */
fun interface BreathableSource {
    fun airAt(level: Level, pos: Vec3): Air
}

/**
 * The one question the mod asks about air: can you breathe at this position. Systems that make air
 * breathable add a [BreathableSource] once, from their feature's `register`:
 *
 * ```kotlin
 * Breathability.register { level, pos -> if (SealedRooms.contains(level, pos)) Air.BREATHABLE else Air.NONE }
 * ```
 */
object Breathability {
    /** Above this height the Overworld's air runs out. */
    const val OVERWORLD_AIR_LIMIT = 450.0

    private val sources = CopyOnWriteArrayList<BreathableSource>()

    fun register(source: BreathableSource) {
        sources += source
    }

    fun unregister(source: BreathableSource) {
        sources -= source
    }

    /** The best air any source provides at [pos], ignoring the atmosphere. */
    fun sourcedAir(level: Level, pos: Vec3): Air = sources.maxOfOrNull { it.airAt(level, pos) } ?: Air.NONE

    fun sourcedAir(level: Level, bounds: AABB): Air {
        val center = bounds.center
        var air = sourcedAir(level, center)
        if (air == Air.CONDITIONED) return air
        val centerBlock = BlockPos.containing(center)
        for (pos in BlockPos.betweenClosed(
            BlockPos(floor(bounds.minX + .001).toInt(), floor(bounds.minY + .001).toInt(), floor(bounds.minZ + .001).toInt()),
            BlockPos(floor(bounds.maxX - .001).toInt(), floor(bounds.maxY - .001).toInt(), floor(bounds.maxZ - .001).toInt()),
        )) {
            if (pos == centerBlock) continue
            air = maxOf(air, RoomSealing.airAt(level, Vec3.atCenterOf(pos)))
            if (air == Air.CONDITIONED) return air
        }
        return air
    }

    /** Dimensions outside space always have air. */
    fun atmosphereBreathable(level: Level, pos: Vec3, environment: Environment? = level.environment) =
        environment == null || environment.atmosphere.breathable && !(level.dimension() == Level.OVERWORLD && pos.y > OVERWORLD_AIR_LIMIT)

    fun isBreathable(level: Level, pos: Vec3, environment: Environment? = level.environment) =
        atmosphereBreathable(level, pos, environment) || sourcedAir(level, pos) != Air.NONE
}

/** Conditions of the celestial body this level belongs to, or null outside space. */
val Level.environment: Environment? get() = celestialBody?.value()?.environment
