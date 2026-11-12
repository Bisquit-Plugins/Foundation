package host.bisquit.foundation.compat.jei

import host.bisquit.foundation.oxygen.OxygenMachine
import host.bisquit.foundation.recipe.OxygenRefillRecipe
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.CraftingInput
import net.minecraft.world.level.Level

internal data class OxygenCompression(val empty: ItemStack, val full: ItemStack)
internal data class OxygenRefill(val id: ResourceLocation, val supply: ItemStack, val tank: ItemStack, val result: ItemStack, val remainder: ItemStack)

/** Builds display snapshots through the same public tank capacities and crafting implementation used by the server. */
internal object OxygenRecipes {
    fun compression() = tanks().map { full -> OxygenCompression(full.copy().apply { damageValue = maxDamage }, full) }

    fun refill(level: Level): List<OxygenRefill> {
        val supplies = BuiltInRegistries.ITEM.map { it.defaultInstance }.filter(OxygenMachine::isSupply)
        val tanks = tanks().map { it.copy().apply { damageValue = maxDamage } }
        return level.recipeManager.recipes.flatMap { holder ->
            val recipe = holder.value as? OxygenRefillRecipe ?: return@flatMap emptyList()
            supplies.flatMap { supply -> tanks.mapNotNull { tank ->
                val input = CraftingInput.of(2, 1, listOf(supply, tank))
                if (!recipe.matches(input, level)) return@mapNotNull null
                OxygenRefill(holder.id, supply, tank, recipe.assemble(input, level.registryAccess()), recipe.getRemainingItems(input)[0])
            } }
        }
    }

    private fun tanks() = BuiltInRegistries.ITEM.map { it.defaultInstance }.filter(OxygenMachine::isTank)
}
