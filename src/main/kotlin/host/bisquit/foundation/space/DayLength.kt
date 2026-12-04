package host.bisquit.foundation.space

import host.bisquit.foundation.survival.celestialAngle
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.GameRules
import net.minecraft.world.level.Level
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent
import net.neoforged.neoforge.event.tick.LevelTickEvent

object DayLength {
    /** The time of day stretched to the day of the level's celestial body, or NaN where vanilla's 24000-tick day applies. */
    @JvmStatic
    fun timeOfDay(level: Level): Float {
        if (level.dimensionType().hasFixedTime()) return Float.NaN
        val length = level.celestialBody?.value()?.environment?.dayLength ?: return Float.NaN
        return if (length <= 0L || length == 24000L) Float.NaN else celestialAngle(level.dayTime, length)
    }

    /**
     * Every space dimension keeps its own clock, where vanilla has them all read the Overworld's and ignore changes.
     * Sleeping in one world therefore leaves the others alone, and so does `/time` ([timeCommandReaches]). A dimension
     * starts from the Overworld's time.
     */
    private fun hasOwnClock(level: Level) = level is ServerLevel && level.dimension() != Level.OVERWORLD && level.celestialBody != null

    /**
     * Whether `/time`, which vanilla applies to every level, changes [level] when run from [source]: a dimension with its
     * own clock changes only from inside it, and from inside it nothing else does.
     */
    @JvmStatic
    fun timeCommandReaches(level: ServerLevel, source: ServerLevel) = level === source || !hasOwnClock(level) && !hasOwnClock(source)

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
