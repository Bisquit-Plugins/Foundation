package host.bisquit.foundation.weather

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import host.bisquit.foundation.Foundation
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.RandomSource
import net.minecraft.world.level.saveddata.SavedData
import net.minecraft.world.level.saveddata.SavedDataType

data class StormState(
    val active: Boolean = false,
    val remaining: Int = 0,
    val untilNext: Int = 0,
    val intensity: Float = 0f,
    val targetIntensity: Float = 0f,
    val targetRemaining: Int = 100,
) {
    companion object {
        val CODEC: Codec<StormState> = RecordCodecBuilder.create { i ->
            i.group(
                Codec.BOOL.optionalFieldOf("active", false).forGetter(StormState::active),
                Codec.INT.optionalFieldOf("remaining", 0).forGetter(StormState::remaining),
                Codec.INT.optionalFieldOf("until_next", 0).forGetter(StormState::untilNext),
                Codec.FLOAT.optionalFieldOf("intensity", 0f).forGetter(StormState::intensity),
                Codec.FLOAT.optionalFieldOf("target_intensity", 0f).forGetter(StormState::targetIntensity),
                Codec.INT.optionalFieldOf("target_remaining", 100).forGetter(StormState::targetRemaining),
            ).apply(i, ::StormState)
        }
    }
}

/** Advances occupied dimensions. Ordinary rain still fades with its cycle disabled; Venus has its own cycle. */
fun tickStorm(description: WeatherDescription, state: StormState, random: RandomSource, occupied: Boolean = true, cycle: Boolean = true): StormState {
    if (!occupied) return state
    if (pausedBy(description, cycle)) return state
    var next = when {
        !cycle && !description.variableIntensity -> state
        !state.active && state.untilNext <= description.startBoundary -> state.copy(active = true, remaining = description.duration.sample(random),
            untilNext = 0)
        !state.active -> state.copy(untilNext = state.untilNext - 1)
        state.remaining <= description.stopBoundary -> state.copy(active = false, remaining = 0, untilNext = description.clearDuration.sample(random))
        else -> state.copy(remaining = state.remaining - 1)
    }
    if (description.variableIntensity) {
        next = if (state.targetRemaining <= 1) next.copy(targetIntensity = .15f + random.nextFloat() * .45f, targetRemaining = 100 + random.nextInt(200))
        else next.copy(targetRemaining = state.targetRemaining - 1)
    }
    val active = when (description.kind) {
        WeatherKind.DUST_STORM, WeatherKind.FROZEN_STORM -> state.active
        else -> next.active
    }
    return next.approachGoal(description, active)
}

/** Timed storms stop entirely, intensity included, while doWeatherCycle is off. */
private fun pausedBy(description: WeatherDescription, cycle: Boolean) =
    !cycle && description.kind in listOf(WeatherKind.DUST_STORM, WeatherKind.FROZEN_STORM, WeatherKind.METEORIC_RAIN)

/** Where a storm's intensity is heading: its random target while variable, otherwise full strength while active. */
fun StormState.intensityGoal(description: WeatherDescription, active: Boolean = this.active) = when {
    !active -> 0f
    description.variableIntensity -> targetIntensity
    else -> description.maximumIntensity
}.coerceIn(0f, description.maximumIntensity)

/** Moves intensity one step toward its goal, stopping on it. */
fun StormState.approachGoal(description: WeatherDescription, active: Boolean = this.active): StormState {
    val goal = intensityGoal(description, active)
    val step = description.intensityStep
    return copy(intensity = if (intensity < goal) (intensity + step).coerceAtMost(goal) else (intensity - step).coerceAtLeast(goal))
}

/** One tick of intensity alone: clients follow the server with this between syncs, which only carry new goals. */
fun StormState.followIntensity(description: WeatherDescription, cycle: Boolean) = if (pausedBy(description, cycle)) this else approachGoal(description)

/** Schedules the next transition within two weather ticks. */
fun toggleStorm(state: StormState) = if (state.active) state.copy(remaining = 1) else state.copy(untilNext = 1)

class WeatherState : SavedData() {
    private val storms = mutableMapOf<WeatherKind, StormState>()
    private var cachedSnapshot: Map<WeatherKind, StormState>? = null
    val snapshot: Map<WeatherKind, StormState> get() = cachedSnapshot ?: storms.toMap().also { cachedSnapshot = it }

    operator fun get(kind: WeatherKind) = storms[kind]

    operator fun set(kind: WeatherKind, state: StormState) {
        if (storms.put(kind, state) != state) {
            cachedSnapshot = null
            setDirty()
        }
    }

    fun initialise(description: WeatherDescription, random: RandomSource): StormState = storms[description.kind]
        ?: description.initialState(random).also { this[description.kind] = it }

    companion object {
        internal val CODEC: Codec<WeatherState> = Codec.unboundedMap(Codec.STRING.xmap(WeatherKind::valueOf, WeatherKind::name), StormState.CODEC)
            .xmap({ saved -> WeatherState().apply { storms.putAll(saved) } }, { it.storms })
        private val TYPE = SavedDataType(Foundation.id("weather"), ::WeatherState, CODEC)

        fun of(level: ServerLevel): WeatherState = level.dataStorage.computeIfAbsent(TYPE)
    }
}
