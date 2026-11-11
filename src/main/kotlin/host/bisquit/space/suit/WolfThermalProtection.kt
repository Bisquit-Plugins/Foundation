package host.bisquit.space.suit

import host.bisquit.space.creature.AstroWolf
import host.bisquit.space.space.Environment
import host.bisquit.space.survival.HazardDamage
import host.bisquit.space.survival.thermalModifier
import kotlin.math.abs

/** Astro wolves need their thermal suit whenever the original thermal modifier reaches either +/-1. */
internal fun tickWolfThermal(wolf: AstroWolf, environment: Environment?) {
    if (wolf.tickCount % 20 == 0 && wolf.thermalSuit.isEmpty && environment != null && abs(environment.thermalModifier(wolf.level())) >= 1f) {
        wolf.hurt(wolf.damageSources().source(HazardDamage.THERMAL), 0.2f)
    }
}
