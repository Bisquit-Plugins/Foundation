package host.bisquit.foundation.mob

import com.mojang.serialization.Codec
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import net.minecraft.core.registries.Registries
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.item.enchantment.EnchantmentHelper
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.GameRules
import net.minecraft.world.level.storage.loot.LootContext
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryType
import net.minecraft.world.level.storage.loot.parameters.LootContextParams
import net.minecraft.world.level.storage.loot.providers.number.LootNumberProviderType
import net.minecraft.world.level.storage.loot.providers.number.NumberProvider
import net.neoforged.neoforge.event.EventHooks
import net.neoforged.neoforge.registries.DeferredRegister
import java.util.WeakHashMap
import kotlin.math.roundToInt

object MobLoot {
    val register = DeferredRegister.create(Registries.LOOT_NUMBER_PROVIDER_TYPE, Foundation.ID)
    val COUNT = register.register("mob_drop_count") { -> LootNumberProviderType(MobDropCount.CODEC) }
    val entries = DeferredRegister.create(Registries.LOOT_POOL_ENTRY_TYPE, Foundation.ID)
    val LAZY_ITEM = entries.register("mob_item") { -> LootPoolEntryType(LazyMobLootItem.CODEC) }
    val CHALLENGE_DROPS = GameRules.register("foundationChallengeMobDrops", GameRules.Category.DROPS, GameRules.BooleanValue.create(false))
}

enum class DropRoll { FLESH, BONES, EXTRA_BONE, STRING, SPIDER_EYE, CREEPER, COPPER, LAPIS, CHALLENGE, MEDIUM_TANK, HEAVY_TANK }

/** Preserves integer loot rolls and the shared flesh/bone roll used by challenge drops. */
class MobDropCount(private val roll: DropRoll) : NumberProvider {
    override fun getType() = MobLoot.COUNT.get()
    override fun getReferencedContextParams() = setOf(LootContextParams.ATTACKING_ENTITY)
    override fun getFloat(context: LootContext) = when (roll) {
        DropRoll.MEDIUM_TANK -> 1f - (getInt(context) + 0.25f) / 1800f
        DropRoll.HEAVY_TANK -> 1f - (getInt(context) + 0.25f) / 2700f
        else -> getInt(context).toFloat()
    }

    override fun getInt(context: LootContext): Int {
        val enchantment = context.level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.LOOTING)
        val attacker = context.getParamOrNull(LootContextParams.ATTACKING_ENTITY) as? LivingEntity
        val looting = EventHooks.getEntityLootEnchantmentLevel(enchantment, attacker?.let { EnchantmentHelper.getEnchantmentLevel(enchantment, it) } ?: 0,
            context).coerceAtLeast(0)
        val random = context.random
        val challenge = AdminConfig.challenge(2) || context.level.gameRules.getBoolean(MobLoot.CHALLENGE_DROPS)
        return when (roll) {
            DropRoll.FLESH -> shared(context, roll) { random.nextInt(2) + if (looting > 0) random.nextInt(looting + 1) else 0 }
            DropRoll.BONES -> (random.nextInt(3) + (if (looting > 0) random.nextInt(looting + 1) else 0) - 1).coerceAtLeast(0)
            DropRoll.EXTRA_BONE -> shared(context, roll) { if (random.nextInt(3 + looting) > 1) 1 else 0 }
            DropRoll.STRING -> random.nextInt(3) + (random.nextFloat() * (looting - 1).coerceAtLeast(0)).roundToInt()
            DropRoll.SPIDER_EYE -> if (random.nextInt(3) == 0) 1 else 0
            DropRoll.CREEPER -> random.nextInt(3) + if (looting > 0) random.nextInt(looting + 1) else 0
            DropRoll.COPPER -> if (challenge && MobDropCount(DropRoll.FLESH).getInt(context) > 0 && random.nextInt(6) <= (looting + 1) / 2) 1 else 0
            DropRoll.LAPIS -> if (challenge && MobDropCount(DropRoll.EXTRA_BONE).getInt(context) > 0 && random.nextInt(12) <= looting) 1 else 0
            DropRoll.CHALLENGE -> if (challenge) 1 else 0
            DropRoll.MEDIUM_TANK -> 901 + random.nextInt(900)
            DropRoll.HEAVY_TANK -> 901 + random.nextInt(900)
        }
    }

    companion object {
        val CODEC = Codec.STRING.xmap({ MobDropCount(DropRoll.valueOf(it)) }, { it.roll.name }).fieldOf("roll")
        private val rolls = WeakHashMap<LootContext, MutableMap<DropRoll, Int>>()

        private fun shared(context: LootContext, roll: DropRoll, sample: () -> Int) = synchronized(rolls) {
            rolls.getOrPut(context, ::mutableMapOf).getOrPut(roll, sample)
        }
    }
}
