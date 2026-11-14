package host.bisquit.foundation.recipe

import net.minecraft.world.item.crafting.Recipe
import net.minecraft.world.item.crafting.RecipeHolder
import net.minecraft.world.item.crafting.RecipeInput
import net.minecraft.world.item.crafting.RecipeManager
import net.minecraft.world.item.crafting.RecipeType
import java.util.WeakHashMap

private class RecipeLists(val source: Collection<RecipeHolder<*>>) {
    val byType = HashMap<RecipeType<*>, List<RecipeHolder<*>>>()
}

private val recipeLists = WeakHashMap<RecipeManager, RecipeLists>()

/**
 * [RecipeManager.getAllRecipesFor] without its per-call copy. The list is rebuilt when the manager's recipe set is replaced,
 * which happens on every datapack reload and recipe sync.
 */
fun <I : RecipeInput, T : Recipe<I>> RecipeManager.recipesOf(type: RecipeType<T>): List<RecipeHolder<T>> = synchronized(recipeLists) {
    val source = recipes
    val lists = recipeLists[this]?.takeIf { it.source === source } ?: RecipeLists(source).also { recipeLists[this] = it }
    @Suppress("UNCHECKED_CAST")
    lists.byType.getOrPut(type) { getAllRecipesFor(type) } as List<RecipeHolder<T>>
}
