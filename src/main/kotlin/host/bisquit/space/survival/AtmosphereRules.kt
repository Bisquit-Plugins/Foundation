package host.bisquit.space.survival

import host.bisquit.space.admin.AdminConfig
import host.bisquit.space.space.CelestialBodies
import host.bisquit.space.space.celestialBody
import host.bisquit.space.gsmachine.isRadiationShielded
import host.bisquit.space.player.GearSlot
import host.bisquit.space.space.Environment
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ArmorItem
import net.minecraft.world.item.ItemStack

internal object PressureRules {
    const val INTERVAL = 50

    /** Above 10 atmospheres unprotected players get dizzy, above 25 slow, above 35 blind, and above 45 crushed. */
    fun tick(player: Player, environment: Environment?) {
        if (!AdminConfig.pressureEnabled.get() || environment == null || player.tickCount % INTERVAL != 0 || exempt(player) || protectedFromPressure(player)) return
        val pressure = environment.atmosphere.pressure
        if (pressure > 10) player.addEffect(MobEffectInstance(MobEffects.CONFUSION, 200))
        if (pressure > 35) player.addEffect(MobEffectInstance(MobEffects.BLINDNESS, 200))
        if (pressure > 25) player.addEffect(MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 280, 4))
        if (pressure > 45) player.hurt(HazardDamage.PRESSURE, 2.5f * AdminConfig.pressureDamageMultiplier.get().toFloat())
    }
}

internal object RadiationRules {
    const val INTERVAL = 20
    const val MAX = 58
    const val SICKNESS = 54
    const val WARNING = 45
    private const val DECAY_INTERVAL = 600

    /**
     * Under a radiating sun the level climbs by one every [INTERVAL] ticks while the player stands in
     * daylight, and settles back to [WARNING] in the shade. Above [SICKNESS] the player gets radiation
     * sickness. Elsewhere the level decays by one every [DECAY_INTERVAL] ticks.
     */
    fun tick(player: Player, environment: Environment?, state: SurvivalState): SurvivalState {
        if (!AdminConfig.radiationEnabled.get() || environment == null || exempt(player)) return state
        val radiation = state.radiation
        if (!environment.radiation || player.level().celestialBody?.key() == CelestialBodies.MOON && !AdminConfig.enableSolarRadiationOnMoon.get()) {
            return if (radiation > 0 && player.tickCount % DECAY_INTERVAL == 0) state.copy(radiation = radiation - 1) else state
        }
        if (Protection.lifeSupported(player)) return state
        if (Protection.wearsFullSet(player, Protection.RADIATION_PROOF) || isRadiationShielded(player.level(), player.blockPosition())) {
            player.removeEffect(SurvivalFeature.radiation)
            return state
        }
        if (player.tickCount % INTERVAL != 0) return state
        val level = player.level()
        val next = when {
            radiation < MAX && level.isDay && level.canSeeSky(player.blockPosition()) -> radiation + 1
            radiation > WARNING -> radiation - 1
            else -> radiation
        }
        if (next > SICKNESS && player.y <= 1000) player.addEffect(MobEffectInstance(SurvivalFeature.radiation, 100))
        return state.copy(radiation = next)
    }
}

internal object CorrosionRules {
    const val INTERVAL = 20

    /**
     * A corrosive atmosphere wears armor down by one point a second unless the player carries a shield
     * controller. Temporary controllers last [SurvivalFeature.SHIELD_SECONDS] seconds of corrosion.
     */
    fun tick(player: Player, environment: Environment?) {
        if (environment?.atmosphere?.corrosive != true || player.tickCount % INTERVAL != 0) return
        val shield = gear(player)[GearSlot.SHIELD_CONTROLLER]
        if (!shield.isEmpty) {
            if (shield.`is`(Protection.TEMPORARY_SHIELD) && !player.isCreative) wearDown(player, shield)
            return
        }
        EquipmentSlot.entries.filter { it.type == EquipmentSlot.Type.HUMANOID_ARMOR }.forEach { slot ->
            val armor = player.getItemBySlot(slot)
            if (armor.item is ArmorItem && !armor.`is`(Protection.CORROSION_RESISTANT)) armor.hurtAndBreak(1, player, slot)
        }
    }

    private fun wearDown(player: Player, shield: ItemStack) {
        val seconds = shield.getOrDefault(SurvivalFeature.shieldTime, SurvivalFeature.SHIELD_SECONDS)
        if (seconds > 0) {
            shield.set(SurvivalFeature.shieldTime, seconds - 1)
        } else {
            shield.shrink(1)
            player.sendSystemMessage(Component.translatable("message.bisquitspace.shield_broken").withStyle(ChatFormatting.DARK_RED))
        }
    }
}

internal fun exempt(player: Player) = player.isCreative || player.isSpectator

/** Whether high atmospheric pressure leaves this player alone. */
fun protectedFromPressure(player: Player) =
    Protection.wearsFullSet(player, Protection.PRESSURIZED) || Protection.lifeSupported(player)
