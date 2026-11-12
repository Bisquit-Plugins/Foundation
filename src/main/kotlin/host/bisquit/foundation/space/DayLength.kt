package host.bisquit.foundation.space

import host.bisquit.foundation.survival.celestialAngle
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.GameRules
import net.minecraft.world.level.Level
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent
import net.neoforged.neoforge.event.tick.LevelTickEvent

object DayLength {
    /** Vanilla's time of day, stretched to the day of the level's celestial body where that differs from 24000 ticks. */
    @JvmStatic
    fun timeOfDay(level: Level, vanilla: Float): Float {
        if (level.dimensionType().hasFixedTime()) return vanilla
        val length = level.celestialBody?.value()?.environment?.dayLength ?: return vanilla
        return if (length <= 0L || length == 24000L) vanilla else celestialAngle(level.dayTime, length)
    }

    /**
     * Every space dimension keeps its own clock, where vanilla has them all read the Overworld's and ignore changes.
     * Sleeping or `/time` in one world therefore leaves the others alone. A dimension starts from the Overworld's time.
     */
    private fun hasOwnClock(level: Level) = level is ServerLevel && level.dimension() != Level.OVERWORLD && level.celestialBody != null

    @JvmStatic
    fun dayTime(level: Level, shared: Long): Long =
        if (hasOwnClock(level)) level.getExistingData(SpaceFeature.dayTime).orElse(shared) else shared

    /** False where the level has no clock of its own and vanilla should handle the change. */
    @JvmStatic
    fun setDayTime(level: ServerLevel, time: Long): Boolean {
        if (!hasOwnClock(level)) return false
        level.setData(SpaceFeature.dayTime, time)
        return true
    }

    fun tick(event: LevelTickEvent.Pre) {
        val level = event.level as? ServerLevel ?: return
        if (hasOwnClock(level) && level.tickRateManager().runsNormally() && level.gameRules.getBoolean(GameRules.RULE_DAYLIGHT)) level.dayTime += 1
    }

    /** A night slept through ends at the body's next sunrise. */
    fun onSleepFinished(event: SleepFinishedTimeEvent) {
        val level = event.level as? ServerLevel ?: return
        val length = level.celestialBody?.value()?.environment?.dayLength ?: return
        if (length > 0) event.setTimeAddition((level.dayTime / length + 1) * length)
    }
}
