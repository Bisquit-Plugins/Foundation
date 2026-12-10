package host.bisquit.foundation.machine

import com.mojang.serialization.Codec
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.ItemStackTemplate
import net.minecraft.world.item.crafting.Ingredient
import net.minecraft.world.item.crafting.PlacementInfo
import net.minecraft.world.item.crafting.Recipe
import net.minecraft.world.item.crafting.RecipeBookCategories
import net.minecraft.world.item.crafting.RecipeBookCategory
import net.minecraft.world.item.crafting.RecipeInput

/**
 * Base for machine recipes: a fixed result from some input, made of [ingredients]. Recipes load before item
 * components exist, so they keep [resultTemplate] and create stacks on use. A recipe type registers its
 * [Recipe.getType] and serializers with [MachineFamily.recipeType] and [MachineFamily.recipeSerializer]; see the
 * compressing recipes. Machine recipes stay out of the vanilla recipe book: they have no displays, and their
 * category is never shown.
 */
abstract class MachineRecipe<I : RecipeInput>(open val resultTemplate: ItemStackTemplate? = null) : Recipe<I> {
    /** A new stack of the result. */
    val result: ItemStack get() = resultTemplate?.create() ?: ItemStack.EMPTY

    /** What the recipe consumes, for machines that check what may go in and for recipe viewers. */
    open val ingredients: List<Ingredient> get() = emptyList()

    override fun assemble(input: I): ItemStack = result
    override fun isSpecial() = true
    override fun showNotification() = false
    override fun group() = ""
    override fun placementInfo(): PlacementInfo = PlacementInfo.NOT_PLACEABLE
    override fun recipeBookCategory(): RecipeBookCategory = RecipeBookCategories.CRAFTING_MISC

}
