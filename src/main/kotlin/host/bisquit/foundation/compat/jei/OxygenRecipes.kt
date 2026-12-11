package host.bisquit.foundation.compat.jei

import host.bisquit.foundation.content.oxygenCapacity
import host.bisquit.foundation.oxygen.OxygenMachine
import host.bisquit.foundation.recipe.OxygenRefillRecipe
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.CraftingInput
import net.minecraft.world.item.crafting.CraftingRecipe
import net.minecraft.world.item.crafting.RecipeHolder
import net.minecraft.world.level.Level

internal data class OxygenCompression(val empty: ItemStack, val full: ItemStack)
internal data class OxygenRefill(val id: Identifier, val supply: ItemStack, val tank: ItemStack, val result: ItemStack, val remainder: ItemStack)

/** Builds display snapshots through the same public tank capacities and crafting implementation used by the server. */
internal object OxygenRecipes {
    fun compression() = tanks().map { full -> OxygenCompression(full.copy().apply { damageValue = oxygenCapacity }, full) }

    /** One display per supply and empty tank that the oxygen refill recipes among [crafting] accept. */
    fun refill(crafting: Collection<RecipeHolder<CraftingRecipe>>, level: Level): List<OxygenRefill> {
        val supplies = BuiltInRegistries.ITEM.map { it.defaultInstance }.filter(OxygenMachine::isSupply)
        val tanks = tanks().map { it.copy().apply { damageValue = oxygenCapacity } }
        return crafting.filter { it.value() is OxygenRefillRecipe }.flatMap { holder ->
            val recipe = holder.value()
            supplies.flatMap { supply -> tanks.mapNotNull { tank ->
                val input = CraftingInput.of(2, 1, listOf(supply, tank))
                if (!recipe.matches(input, level)) return@mapNotNull null
                OxygenRefill(holder.id().identifier(), supply, tank, recipe.assemble(input), recipe.getRemainingItems(input)[0])
            } }
        }
    }

    private fun tanks() = BuiltInRegistries.ITEM.map { it.defaultInstance }.filter(OxygenMachine::isTank)
}
