package host.bisquit.foundation.survival

import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.gsmachine.isRadiationShielded
import host.bisquit.foundation.player.GearSlot
import host.bisquit.foundation.space.CelestialBodies
import host.bisquit.foundation.space.Environment
import host.bisquit.foundation.space.celestialBody
import net.minecraft.ChatFormatting
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack

internal object PressureRules {
    const val INTERVAL = 50

    /** GalaxySpace cancels non-android exposure. Matter Overdrive compatibility is absent, so exposure defaults to cancelled. */
    fun tick(player: Player, environment: Environment?, cancelled: Boolean = true) {
        if (cancelled || !AdminConfig.pressureEnabled.get() || environment == null || player.tickCount % INTERVAL != 0 || exempt(player) ||
            protectedFromPressure(player)) return
        val pressure = environment.atmosphere.pressure
        if (pressure > 10) player.addEffect(MobEffectInstance(MobEffects.NAUSEA, 200))
        if (pressure > 35) player.addEffect(MobEffectInstance(MobEffects.BLINDNESS, 200))
        if (pressure > 25) player.addEffect(MobEffectInstance(MobEffects.SLOWNESS, 280, 4))
        if (pressure > 45) player.hurt(HazardDamage.PRESSURE, 2.5f * AdminConfig.pressureDamageMultiplier.get().toFloat())
    }
}

internal object RadiationRules {
    const val INTERVAL = 20
    const val MAX = 58
    const val SICKNESS = 54
    const val WARNING = 45
    private const val DECAY_INTERVAL = 600

    /** Cancelled exposure still permits decay outside radiating bodies; full protective armor cures sickness. */
    fun tick(player: Player, environment: Environment?, state: SurvivalState, cancelled: Boolean = true): SurvivalState {
        if (environment == null || exempt(player)) return state
        val radiation = state.radiation
        if (!environment.radiation || player.level().celestialBody?.key() == CelestialBodies.MOON && !AdminConfig.enableSolarRadiationOnMoon.get()) {
            return if (radiation > 0 && player.tickCount % DECAY_INTERVAL == 0) state.copy(radiation = radiation - 1) else state
        }
        if (Protection.wearsFullSet(player, Protection.RADIATION_PROOF)) {
            player.removeEffect(SurvivalFeature.radiation)
            return state
        }
        if (cancelled || !AdminConfig.radiationEnabled.get() || Protection.lifeSupported(player) || isRadiationShielded(player.level(),
            player.blockPosition())) return state
        if (player.tickCount % INTERVAL != 0) return state
        val level = player.level()
        val next = when {
            radiation < MAX && level.isBrightOutside && level.canSeeSky(player.blockPosition()) -> radiation + 1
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
        if (environment?.atmosphere?.corrosive != true) return
        val shield = gear(player)[GearSlot.SHIELD_CONTROLLER]
        if (!shield.isEmpty) {
            if (shield.`is`(Protection.TEMPORARY_SHIELD) && !player.isCreative) wearDown(player, shield)
            return
        }
        if (player.tickCount % INTERVAL != 0) return
        EquipmentSlot.entries.filter { it.type == EquipmentSlot.Type.HUMANOID_ARMOR }.forEach { slot ->
            val armor = player.getItemBySlot(slot)
            if (armor.get(DataComponents.EQUIPPABLE)?.slot() == slot && !armor.`is`(Protection.CORROSION_RESISTANT)) armor.hurtAndBreak(1, player, slot)
        }
    }

    private fun wearDown(player: Player, shield: ItemStack) {
        val seconds = shield.get(SurvivalFeature.shieldTime)
        if (seconds == null) {
            shield.set(SurvivalFeature.shieldTime, SurvivalFeature.SHIELD_SECONDS)
            return
        }
        if (seconds > 0) {
            if (player.tickCount % INTERVAL == 0) shield.set(SurvivalFeature.shieldTime, seconds - 1)
        } else {
            shield.shrink(1)
            player.sendSystemMessage(Component.translatable("message.foundation.shield_broken").withStyle(ChatFormatting.DARK_RED))
        }
    }
}

internal fun exempt(player: Player) = player.isCreative || player.isSpectator

/** Whether high atmospheric pressure leaves this player alone. */
fun protectedFromPressure(player: Player) =
    Protection.wearsFullSet(player, Protection.PRESSURIZED) || Protection.lifeSupported(player)
