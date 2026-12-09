package host.bisquit.foundation.mob

import com.mojang.brigadier.arguments.BoolArgumentType
import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import net.minecraft.core.registries.Registries
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.flag.FeatureFlagSet
import net.minecraft.world.item.enchantment.EnchantmentHelper
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.gamerules.GameRule
import net.minecraft.world.level.gamerules.GameRuleCategory
import net.minecraft.world.level.gamerules.GameRuleType
import net.minecraft.world.level.gamerules.GameRuleTypeVisitor
import net.minecraft.world.level.storage.loot.LootContext
import net.minecraft.world.level.storage.loot.LootContextUser
import net.minecraft.world.level.storage.loot.ValidationContext
import net.minecraft.world.level.storage.loot.parameters.LootContextParams
import net.minecraft.world.level.storage.loot.providers.number.floats.ContextFloatProvider
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProvider
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.event.EventHooks
import net.neoforged.neoforge.registries.DeferredRegister
import java.util.WeakHashMap
import kotlin.math.roundToInt

object MobLoot {
    private val intProviders = DeferredRegister.create(Registries.CONTEXT_INT_PROVIDER_TYPE, Foundation.ID)
    private val floatProviders = DeferredRegister.create(Registries.CONTEXT_FLOAT_PROVIDER_TYPE, Foundation.ID)
    private val entries = DeferredRegister.create(Registries.LOOT_POOL_ENTRY_TYPE, Foundation.ID)
    private val gameRules = DeferredRegister.create(Registries.GAME_RULE, Foundation.ID)

    init {
        intProviders.register("mob_drop_count") { -> MobDropCount.CODEC }
        floatProviders.register("mob_drop_count") { -> MobDropCount.CODEC }
        entries.register("mob_item") { -> LazyMobLootItem.CODEC }
    }

    val CHALLENGE_DROPS = gameRules.register("challenge_mob_drops") { ->
        GameRule(GameRuleCategory.DROPS, GameRuleType.BOOL, BoolArgumentType.bool(), GameRuleTypeVisitor::visitBoolean, Codec.BOOL,
            { if (it) 1 else 0 }, false, FeatureFlagSet.of())
    }

    fun register(bus: IEventBus) {
        listOf(intProviders, floatProviders, entries, gameRules).forEach { it.register(bus) }
    }
}

enum class DropRoll { FLESH, BONES, EXTRA_BONE, STRING, SPIDER_EYE, CREEPER, COPPER, LAPIS, CHALLENGE, MEDIUM_TANK, HEAVY_TANK }

/**
 * Preserves integer loot rolls and the shared flesh/bone roll used by challenge drops. Registered as both an int
 * provider (counts) and a float provider (tank damage) under one id.
 */
class MobDropCount(private val roll: DropRoll) : ContextIntProvider, ContextFloatProvider, LootContextUser {
    override fun codec() = CODEC
    override fun getReferencedContextParams() = setOf(LootContextParams.ATTACKING_ENTITY)
    override fun validate(context: ValidationContext) = context.validateContextUsage(this)

    override fun getFloatUnsafe(context: LootContext) = when (roll) {
        DropRoll.MEDIUM_TANK -> 1f - (getIntUnsafe(context) + 0.25f) / 1800f
        DropRoll.HEAVY_TANK -> 1f - (getIntUnsafe(context) + 0.25f) / 2700f
        else -> getIntUnsafe(context).toFloat()
    }

    override fun getIntUnsafe(context: LootContext): Int {
        val enchantment = context.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING)
        val attacker = context.getOptional(LootContextParams.ATTACKING_ENTITY) as? LivingEntity
        val looting = EventHooks.getEntityLootEnchantmentLevel(enchantment, attacker?.let { EnchantmentHelper.getEnchantmentLevel(enchantment, it) } ?: 0,
            context).coerceAtLeast(0)
        val random = context.random
        val challenge = AdminConfig.challenge(2) || context.level.gameRules.get(MobLoot.CHALLENGE_DROPS.get())
        return when (roll) {
            DropRoll.FLESH -> shared(context, roll) { random.nextInt(2) + if (looting > 0) random.nextInt(looting + 1) else 0 }
            DropRoll.BONES -> (random.nextInt(3) + (if (looting > 0) random.nextInt(looting + 1) else 0) - 1).coerceAtLeast(0)
            DropRoll.EXTRA_BONE -> shared(context, roll) { if (random.nextInt(3 + looting) > 1) 1 else 0 }
            DropRoll.STRING -> random.nextInt(3) + (random.nextFloat() * (looting - 1).coerceAtLeast(0)).roundToInt()
            DropRoll.SPIDER_EYE -> if (random.nextInt(3) == 0) 1 else 0
            DropRoll.CREEPER -> random.nextInt(3) + if (looting > 0) random.nextInt(looting + 1) else 0
            DropRoll.COPPER -> if (challenge && MobDropCount(DropRoll.FLESH).getIntUnsafe(context) > 0 && random.nextInt(6) <= (looting + 1) / 2) 1 else 0
            DropRoll.LAPIS -> if (challenge && MobDropCount(DropRoll.EXTRA_BONE).getIntUnsafe(context) > 0 && random.nextInt(12) <= looting) 1 else 0
            DropRoll.CHALLENGE -> if (challenge) 1 else 0
            DropRoll.MEDIUM_TANK -> 901 + random.nextInt(900)
            DropRoll.HEAVY_TANK -> 901 + random.nextInt(900)
        }
    }

    companion object {
        val CODEC: MapCodec<MobDropCount> = Codec.STRING.xmap({ MobDropCount(DropRoll.valueOf(it)) }, { it.roll.name }).fieldOf("roll")
        private val rolls = WeakHashMap<LootContext, MutableMap<DropRoll, Int>>()

        private fun shared(context: LootContext, roll: DropRoll, sample: () -> Int) = synchronized(rolls) {
            rolls.getOrPut(context, ::mutableMapOf).getOrPut(roll, sample)
        }
    }
}
