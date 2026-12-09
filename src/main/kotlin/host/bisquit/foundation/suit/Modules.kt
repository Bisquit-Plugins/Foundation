package host.bisquit.foundation.suit

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.gsmachine.SuitModule
import host.bisquit.foundation.player.GearSlot
import host.bisquit.foundation.player.PlayerFeature
import host.bisquit.foundation.survival.Protection
import net.minecraft.core.Direction
import net.minecraft.core.component.DataComponents
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.ai.attributes.AttributeInstance
import net.minecraft.world.entity.ai.attributes.AttributeModifier
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.phys.Vec3

internal data class ModuleTick(val player: Player, val stack: ItemStack, val input: SuitInput, val state: SuitRuntime)

/** Costs are gJ per second, except jump's impulse cost and the jetpack's flight cost. */
internal interface ModuleEffect {
    val cost: Int get() = 0
    fun tick(context: ModuleTick, active: Boolean)
}

internal object Autofeeding : ModuleEffect {
    override val cost = 4
    override fun tick(context: ModuleTick, active: Boolean) {
        val player = context.player
        if (!active || !player.foodData.needsFood()) return
        val food = player.inventory.nonEquipmentItems.firstOrNull { it.has(DataComponents.FOOD) } ?: return
        player.foodData.eat(food.get(DataComponents.FOOD) ?: return)
        food.shrink(1)
    }
}

internal object Nightvision : ModuleEffect {
    override val cost = 4
    override fun tick(context: ModuleTick, active: Boolean) {
        if (active) {
            if (context.player.getEffect(MobEffects.NIGHT_VISION)?.endsWithin(20 * 11) != false) {
                context.player.addEffect(MobEffectInstance(MobEffects.NIGHT_VISION, 20 * 15, 0, true, false))
            }
            context.state.nightvision = true
        } else if (context.state.nightvision) {
            context.player.removeEffect(MobEffects.NIGHT_VISION)
            context.state.nightvision = false
        }
    }
}

internal object Sensor : ModuleEffect {
    override val cost = 2
    override fun tick(context: ModuleTick, active: Boolean) {}
}

internal object Speed : ModuleEffect {
    override val cost = 4
    override fun tick(context: ModuleTick, active: Boolean) {
        val player = context.player
        if (active && context.input.forward && player.onGround() && !player.isInWater) {
            player.moveRelative(0.12f, Vec3(0.0, 0.0, 1.0))
            player.syncVelocity = true
        }
    }
}

internal object Jump : ModuleEffect {
    override fun tick(context: ModuleTick, active: Boolean) {
        val player = context.player
        val state = context.state
        if (!active || !context.input.jump || energy(context.stack) < gj(5)) {
            state.jumpCharge = 0f
            return
        }
        if (player.onGround()) state.jumpCharge = 1f
        if (player.deltaMovement.y >= 0 && state.jumpCharge > 0f && !player.isInWater && consume(context.stack, 5)) {
            player.fallDistance = 0.3
            player.deltaMovement = player.deltaMovement.add(0.0, (state.jumpCharge * 0.25f).toDouble(), 0.0)
            state.jumpCharge *= 0.75f
            player.syncVelocity = true
        }
    }
}

internal object Gravity : ModuleEffect {
    override val cost = 2
    override fun tick(context: ModuleTick, active: Boolean) {}
}

internal object Stepassist : ModuleEffect {
    val MODIFIER = AttributeModifier(Foundation.id("suit_stepassist"), 0.5, AttributeModifier.Operation.ADD_VALUE)
    override val cost = 4
    override fun tick(context: ModuleTick, active: Boolean) {
        if (active && context.input.forward) context.state.stepAssist = true
    }
}

internal object WaterBreathing : ModuleEffect {
    override fun tick(context: ModuleTick, active: Boolean) {
        val player = context.player
        if (!active || !player.isInWater || player.airSupply >= 300) return
        val gear = player.getData(PlayerFeature.gear)
        val tank = listOf(GearSlot.LEFT_TANK, GearSlot.RIGHT_TANK).map { gear[it] }.firstOrNull(Protection::hasOxygen) ?: return
        player.airSupply = 300
        if (!tank.`is`(Protection.INFINITE_OXYGEN)) tank.damageValue++
    }
}

internal object Energy : ModuleEffect {
    override fun tick(context: ModuleTick, active: Boolean) {}
}

internal object ProtectionModule : ModuleEffect {
    override fun tick(context: ModuleTick, active: Boolean) {}
}

internal object Jetpack : ModuleEffect {
    override fun tick(context: ModuleTick, active: Boolean) {
        if (tickFlight(context.player, context.stack, active && context.input.jump)) context.state.flight = true
    }
}

internal val moduleEffects = mapOf(
    SuitModule.AUTOFEEDING to Autofeeding, SuitModule.NIGHTVISION to Nightvision, SuitModule.SENSOR to Sensor,
    SuitModule.SPEED to Speed, SuitModule.JUMP to Jump, SuitModule.GRAVITY to Gravity,
    SuitModule.STEPASSIST to Stepassist, SuitModule.WATER_BREATHING to WaterBreathing,
    SuitModule.ENERGY to Energy, SuitModule.PROTECTION to ProtectionModule, SuitModule.JETPACK to Jetpack,
)

internal fun tickFlight(player: Player, stack: ItemStack, thrust: Boolean): Boolean {
    if (!thrust || energy(stack) < gj(1) || player.isSpectator || player.abilities.flying || player.isPassenger) return false
    val limit = (player.level().height / 1.28f).toInt()
    val power = ((limit - player.y) / 25.0).coerceIn(0.0, 1.0)
    if (power <= 0) return false
    if (!player.onGround() && !consume(stack, 1)) return false
    player.deltaMovement = player.deltaMovement.with(Direction.Axis.Y, minOf(player.deltaMovement.y + power * 0.15f, 0.6000000238418579))
    player.fallDistance = 0.0
    player.syncVelocity = true
    return true
}

/** Thrusting grants flight permission so the server accepts the climb; the caller applies it with [toggle]. */
internal val FLIGHT_PERMISSION = AttributeModifier(Foundation.id("jetpack_flight"), 1.0, AttributeModifier.Operation.ADD_VALUE)

/** Adds or removes a constant modifier only when its presence changes, since each change resyncs the attribute. */
internal fun AttributeInstance.toggle(modifier: AttributeModifier, on: Boolean) {
    if (hasModifier(modifier.id()) == on) return
    if (on) addTransientModifier(modifier) else removeModifier(modifier.id())
}
