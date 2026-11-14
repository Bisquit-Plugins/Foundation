package host.bisquit.foundation.survival

import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.mob.Breathless
import host.bisquit.foundation.oxygen.Air
import host.bisquit.foundation.oxygen.Breathability
import host.bisquit.foundation.player.GearSlot
import host.bisquit.foundation.space.Environment
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level

internal object OxygenRules {
    const val DRAIN_INTERVAL = 9
    val SUFFOCATION_INTERVAL get() = AdminConfig.suffocationCooldown.get()
    val SUFFOCATION_DAMAGE get() = AdminConfig.suffocationDamage.get().toFloat()
    const val RECHARGE_INTERVAL = 10
    private val RECHARGE_AMOUNT get() = AdminConfig.oxygenRecharge.get()

    /**
     * Outside breathable air a player drains one unit of oxygen every [DRAIN_INTERVAL] ticks, left tank
     * first, and is fine while wearing a mask, oxygen gear and a tank with oxygen left. Otherwise they take
     * [SUFFOCATION_DAMAGE] every [SUFFOCATION_INTERVAL] ticks.
     */
    fun tick(player: Player, environment: Environment?, air: Air, state: SurvivalState): SurvivalState {
        val level = player.level()
        val gear = gear(player)
        val tanks = listOf(gear[GearSlot.LEFT_TANK], gear[GearSlot.RIGHT_TANK])
        val cooldown = (state.nextSuffocation - 1).coerceAtLeast(0)
        val atmosphere = Breathability.atmosphereBreathable(level, player.eyePosition, environment)
        if ((level.dimension() == Level.OVERWORLD || air != Air.NONE) && player.tickCount % RECHARGE_INTERVAL == 0) tanks.forEach(::recharge)

        val exempt = player.isCreative || player.isSpectator || Protection.lifeSupported(player)
        if (atmosphere || exempt) return state.copy(oxygenValid = true, suffocationHits = 0, nextSuffocation = cooldown)
        if (air == Air.NONE && (player.tickCount - 1) % DRAIN_INTERVAL == 0) tanks.firstOrNull(Protection::hasOxygen)?.let(::drain)

        val valid = if (player.onClimbable()) state.oxygenValid else air != Air.NONE || !gear[GearSlot.MASK].isEmpty && !gear[GearSlot.GEAR].isEmpty &&
            tanks.any(Protection::hasOxygen)
        if (valid) return state.copy(oxygenValid = true, suffocationHits = 0, nextSuffocation = cooldown)
        if (cooldown > 0) return state.copy(oxygenValid = false, nextSuffocation = cooldown)
        player.hurt(HazardDamage.OXYGEN_SUFFOCATION, SUFFOCATION_DAMAGE * (2 + state.suffocationHits) / 2)
        return state.copy(oxygenValid = false, nextSuffocation = SUFFOCATION_INTERVAL.toLong(),
            suffocationHits = if (AdminConfig.hardMode.get()) state.suffocationHits + 1 else 0)
    }

    /** Cheap checks that rule out [tickMob] for this tick before anything looks at the level. */
    fun mobMayChoke(entity: LivingEntity) = entity !is Player && entity.tickCount % SUFFOCATION_INTERVAL == 0 &&
        !entity.type.`is`(Protection.BREATHLESS) && (entity as? Breathless)?.canBreatheWithoutOxygen != true

    /** Mobs that are neither [Breathless] nor tagged [Protection.BREATHLESS] lose one health every [SUFFOCATION_INTERVAL] ticks outside breathable air. */
    fun tickMob(entity: LivingEntity, environment: Environment?) {
        if (!mobMayChoke(entity)) return
        if (!Breathability.isBreathable(entity.level(), entity.eyePosition, environment)) {
            entity.hurt(HazardDamage.OXYGEN_SUFFOCATION, SUFFOCATION_DAMAGE / 2)
        }
    }

    private fun drain(tank: ItemStack) {
        if (!tank.`is`(Protection.INFINITE_OXYGEN)) tank.damageValue += 1
    }

    private fun recharge(tank: ItemStack) {
        if (tank.`is`(Protection.RECHARGING_OXYGEN)) tank.damageValue -= RECHARGE_AMOUNT
    }
}
