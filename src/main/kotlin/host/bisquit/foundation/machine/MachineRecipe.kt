package host.bisquit.foundation.machine

import net.minecraft.core.HolderLookup
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.Recipe
import net.minecraft.world.item.crafting.RecipeInput

/**
 * Base for machine recipes: a fixed [result] from some input. A recipe type registers its [Recipe.getType] and
 * serializers with [MachineFamily.recipeType] and [MachineFamily.recipeSerializer]; see the compressing recipes.
 * Machine recipes stay out of the vanilla recipe book.
 */
abstract class MachineRecipe<I : RecipeInput>(val result: ItemStack) : Recipe<I> {
    override fun assemble(input: I, registries: HolderLookup.Provider): ItemStack = result.copy()
    override fun canCraftInDimensions(width: Int, height: Int) = true
    override fun getResultItem(registries: HolderLookup.Provider) = result
    override fun isSpecial() = true
}
