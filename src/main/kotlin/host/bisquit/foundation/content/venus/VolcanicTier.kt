package host.bisquit.foundation.content.venus

import net.minecraft.tags.BlockTags
import net.minecraft.world.item.Tier
import net.minecraft.world.item.crafting.Ingredient

internal object VolcanicTier : Tier {
    override fun getUses() = 1561
    override fun getSpeed() = 32f
    override fun getAttackDamageBonus() = 1.5f
    override fun getIncorrectBlocksForDrops() = BlockTags.INCORRECT_FOR_DIAMOND_TOOL
    override fun getEnchantmentValue() = 10
    override fun getRepairIngredient(): Ingredient = Ingredient.EMPTY
}
