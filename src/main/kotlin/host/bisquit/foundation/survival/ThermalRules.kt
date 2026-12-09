package host.bisquit.foundation.survival

import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.oxygen.Air
import host.bisquit.foundation.player.GearSlot
import host.bisquit.foundation.space.Environment
import net.minecraft.core.Holder
import net.minecraft.util.Mth
import net.minecraft.world.effect.MobEffect
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import kotlin.math.abs
import kotlin.math.max

/**
 * The environment's thermal level at this level's time of day: 0 is the Overworld, below is colder,
 * above is hotter. See [Environment] for the formula.
 */
fun Environment.thermalModifier(level: Level): Float {
    if (!AdminConfig.thermalEnabled.get() || thermalSwing == 0f || dayLength <= 0) return temperature
    val swing = Mth.cos((celestialAngle(level.defaultClockTime, dayLength) * Mth.TWO_PI).toDouble()) * thermalSwing
    return if (temperature == 0f) swing else max(temperature + abs(temperature) * swing, -9.102f)
}

/** Sun angle as a fraction of a day, 0 at noon, for a day of [dayLength] ticks. */
fun celestialAngle(time: Long, dayLength: Long): Float {
    var angle = (time % dayLength).toFloat() / dayLength - 0.25f
    if (angle < 0) angle++
    val eased = 0.5f - Mth.cos((angle * Mth.PI).toDouble()) / 2f
    return angle + (eased - angle) / 3f
}

/** Celsius shown on the HUD temperature panel for a thermal modifier. */
fun displayedTemperature(modifier: Float) = (if (modifier > 0) modifier + 1 else modifier) * 30f

internal object ThermalRules {
    const val LIMIT = 22

    /** Under 60 ticks so nausea never reaches its full-strength wobble, as with the original 5-tick effect. */
    private const val EFFECT_TICKS = 40
    private const val REFRESH_TICKS = 10
    private val PADDING = listOf(GearSlot.THERMAL_HELMET, GearSlot.THERMAL_CHESTPLATE, GearSlot.THERMAL_LEGGINGS, GearSlot.THERMAL_BOOTS)

    /**
     * Moves the thermal level one step toward the environment's temperature every few ticks. Each worn
     * padding piece slows that down; a full set also pulls the level back toward 0 at a rate set by its
     * average tier, and a high enough tier outpaces the environment. Conditioned air restores comfort. Past 15
     * either way the player is slowed or nauseous until the level recovers or the rules stop applying.
     */
    fun tick(player: Player, environment: Environment?, air: Air, state: SurvivalState): SurvivalState {
        val next = step(player, environment, air, state)
        val suffering = environment != null && !player.isCreative && !player.isSpectator && air != Air.CONDITIONED && !next.thermalNormalising
        sustain(player, MobEffects.SLOWNESS, suffering && next.thermalLevel < -15)
        sustain(player, MobEffects.NAUSEA, suffering && next.thermalLevel > 15)
        return next
    }

    /**
     * Keeps a thermal effect up while [active] by refreshing it shortly before it runs out, rather than every tick,
     * and removes it as soon as the condition ends. Effects from other sources are left alone.
     */
    private fun sustain(player: Player, effect: Holder<MobEffect>, active: Boolean) {
        val current = player.getEffect(effect)
        val ours = current != null && current.amplifier == 2 && current.isAmbient && !current.isInfiniteDuration && current.duration <= EFFECT_TICKS
        if (!active) {
            if (ours) player.removeEffect(effect)
        } else if (current == null || current.amplifier < 2 || ours && current.endsWithin(REFRESH_TICKS)) {
            player.addEffect(MobEffectInstance(effect, EFFECT_TICKS, 2, true, true))
        }
    }

    private fun step(player: Player, environment: Environment?, air: Air, state: SurvivalState): SurvivalState {
        if (environment == null || player.isCreative || player.isSpectator) return state
        var modifier = environment.thermalModifier(player.level())
        if (modifier == 0f) return state.normalise(3)

        val gear = gear(player)
        val padding = PADDING.map { gear[it] }
        val fullSet = padding.none { it.isEmpty }
        val strength = if (fullSet) abs(padding.sumOf(Protection::thermalStrength) / 4f) else 0f
        val tick = player.tickCount - 1
        val base = abs(Mth.floor(200 / modifier))
        var normaliseCooldown = Mth.floor(150 / strength)
        var level = state.thermalLevel

        if (fullSet) {
            val relative = max(1f, abs(modifier) / strength) / 1.5f
            normaliseCooldown = max(1, Mth.floor(normaliseCooldown / abs(modifier) * relative))
            if (tick % normaliseCooldown == 0) level = level.towardZero(1)
            modifier /= max(1f, strength / 2f)
        }
        if (air == Air.CONDITIONED) return state.copy(thermalLevel = level.towardZero(1), thermalNormalising = true)

        val cooldown = max(base, 1) + base * padding.count { !it.isEmpty }
        val stepCooldown = max(1, Mth.floor(cooldown / abs(modifier)))
        if (tick % stepCooldown == 0) level = (level + if (modifier < 0) -1 else 1).coerceIn(-LIMIT, LIMIT)
        val normalising = fullSet && stepCooldown > normaliseCooldown

        if (!normalising) {
            if (tick % cooldown == 0 && abs(level) >= LIMIT) player.hurt(HazardDamage.THERMAL, 1.5f)
        } else level = level.towardZero(2)
        return state.copy(thermalLevel = level, thermalNormalising = normalising)
    }

    private fun SurvivalState.normalise(step: Int) = copy(thermalLevel = thermalLevel.towardZero(step), thermalNormalising = true)

    private fun Int.towardZero(step: Int) = if (this < 0) minOf(this + step, 0) else maxOf(this - step, 0)
}
