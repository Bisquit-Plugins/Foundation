package host.bisquit.foundation.weather

import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.RandomSource
import net.minecraft.world.level.saveddata.SavedData

data class StormState(
    val active: Boolean = false,
    val remaining: Int = 0,
    val untilNext: Int = 0,
    val intensity: Float = 0f,
    val targetIntensity: Float = 0f,
    val targetRemaining: Int = 100,
) {
    fun save() = CompoundTag().also {
        it.putBoolean("active", active)
        it.putInt("remaining", remaining)
        it.putInt("until_next", untilNext)
        it.putFloat("intensity", intensity)
        it.putFloat("target_intensity", targetIntensity)
        it.putInt("target_remaining", targetRemaining)
    }

    companion object {
        fun load(tag: CompoundTag) = StormState(
            tag.getBoolean("active"), tag.getInt("remaining"), tag.getInt("until_next"),
            tag.getFloat("intensity"), tag.getFloat("target_intensity"), tag.getInt("target_remaining"),
        )
    }
}

/** Advances occupied dimensions. Ordinary rain still fades with its cycle disabled; Venus has its own cycle. */
fun tickStorm(description: WeatherDescription, state: StormState, random: RandomSource, occupied: Boolean = true, cycle: Boolean = true): StormState {
    if (!occupied) return state
    if (!cycle && description.kind in listOf(WeatherKind.DUST_STORM, WeatherKind.FROZEN_STORM, WeatherKind.METEORIC_RAIN)) return state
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
    val rising = if (description.variableIntensity) next.active && state.intensity < next.targetIntensity else active
    val falling = if (description.variableIntensity) !next.active || state.intensity > next.targetIntensity else !active
    val strength = state.intensity + when {
        rising -> description.intensityStep
        falling -> -description.intensityStep
        else -> 0f
    }
    return next.copy(intensity = strength.coerceIn(0f, description.maximumIntensity))
}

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

    override fun save(tag: CompoundTag, registries: HolderLookup.Provider): CompoundTag {
        storms.forEach { (kind, state) -> tag.put(kind.name, state.save()) }
        return tag
    }

    companion object {
        val FACTORY = Factory(::WeatherState, { tag, _ -> load(tag) })

        fun load(tag: CompoundTag) = WeatherState().apply {
            WeatherKind.entries.filter { tag.contains(it.name) }.forEach { storms[it] = StormState.load(tag.getCompound(it.name)) }
        }

        fun of(level: ServerLevel): WeatherState = level.dataStorage.computeIfAbsent(FACTORY, "foundation_weather")
    }
}
