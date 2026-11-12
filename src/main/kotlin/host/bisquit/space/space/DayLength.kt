package host.bisquit.space.space

import host.bisquit.space.survival.celestialAngle
import net.minecraft.world.level.Level

object DayLength {
    /** Vanilla's time of day, stretched to the day of the level's celestial body where that differs from 24000 ticks. */
    @JvmStatic
    fun timeOfDay(level: Level, vanilla: Float): Float {
        if (level.dimensionType().hasFixedTime()) return vanilla
        val length = level.celestialBody?.value()?.environment?.dayLength ?: return vanilla
        return if (length <= 0L || length == 24000L) vanilla else celestialAngle(level.dayTime, length)
    }
}
