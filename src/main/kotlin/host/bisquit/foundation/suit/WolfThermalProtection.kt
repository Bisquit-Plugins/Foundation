package host.bisquit.foundation.suit

import host.bisquit.foundation.creature.AstroWolf
import host.bisquit.foundation.space.Environment
import host.bisquit.foundation.survival.HazardDamage
import host.bisquit.foundation.survival.thermalModifier
import kotlin.math.abs

/** Astro wolves need their thermal suit whenever the thermal modifier reaches either +/-1. */
internal fun tickWolfThermal(wolf: AstroWolf, environment: Environment?) {
    if (wolf.tickCount % 20 == 0 && wolf.thermalSuit.isEmpty && environment != null && abs(environment.thermalModifier(wolf.level())) >= 1f) {
        wolf.hurt(wolf.damageSources().source(HazardDamage.THERMAL), 0.2f)
    }
}
