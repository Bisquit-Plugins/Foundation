package host.bisquit.foundation.survival

import host.bisquit.foundation.Foundation
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.world.damagesource.DamageType
import net.minecraft.world.effect.MobEffect
import net.minecraft.world.effect.MobEffectCategory
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.neoforged.neoforge.common.EffectCure

/** Damage types for the environment, defined in `data/foundation/damage_type`. */
object HazardDamage {
    val OXYGEN_SUFFOCATION = key("oxygen_suffocation")
    val THERMAL = key("thermal")
    val SOLAR = key("solar")
    val PRESSURE = key("pressure")
    val HEAT = key("heat")
    val COLD = key("cold")

    private fun key(name: String): ResourceKey<DamageType> = ResourceKey.create(Registries.DAMAGE_TYPE, Foundation.id(name))
}

internal fun LivingEntity.hurt(type: ResourceKey<DamageType>, amount: Float) = hurt(damageSources().source(type), amount)

/**
 * Hurts players with [damage] every `period >> amplifier` ticks, by [amount] for the amplifier.
 * Milk does not cure it.
 */
internal class HazardEffect(
    color: Int,
    private val damage: ResourceKey<DamageType>,
    private val period: Int,
    private val amount: (Int) -> Float,
) : MobEffect(MobEffectCategory.HARMFUL, color) {
    override fun shouldApplyEffectTickThisTick(duration: Int, amplifier: Int): Boolean {
        val interval = period shr amplifier
        return interval <= 0 || duration % interval == 0
    }

    override fun applyEffectTick(entity: LivingEntity, amplifier: Int): Boolean {
        if (entity is Player && !entity.level().isClientSide) entity.hurt(damage, amount(amplifier))
        return true
    }

    override fun fillEffectCures(cures: MutableSet<EffectCure>, effectInstance: MobEffectInstance) {}
}
