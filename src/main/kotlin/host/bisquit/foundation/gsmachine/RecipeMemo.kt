package host.bisquit.foundation.gsmachine

import net.minecraft.server.level.ServerLevel
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.RecipeManager
import net.neoforged.neoforge.fluids.FluidStack

/**
 * Remembers a machine's recipe lookup, hit or miss, until recipes reload or an input changes. Inputs are compared by
 * identity and size: machine inventories and tanks replace or resize a stack on every change. Output room is not part
 * of the lookup, so callers keep checking it live.
 */
internal class RecipeMemo<T : Any> {
    private var recipes: RecipeManager? = null
    private var items = emptyList<ItemStack>()
    private var fluids = emptyList<FluidStack>()
    private var sizes = IntArray(0)
    private var flag = false
    private var result: T? = null

    fun get(level: ServerLevel, items: List<ItemStack>, fluids: List<FluidStack> = emptyList(), flag: Boolean = false, find: () -> T?): T? {
        val manager = level.recipeAccess()
        if (recipes !== manager || flag != this.flag || !same(items, fluids)) {
            recipes = manager
            this.items = items
            this.fluids = fluids
            this.flag = flag
            sizes = IntArray(items.size + fluids.size) { if (it < items.size) items[it].count else fluids[it - items.size].amount }
            result = find()
        }
        return result
    }

    private fun same(items: List<ItemStack>, fluids: List<FluidStack>) =
        items.size == this.items.size && fluids.size == this.fluids.size &&
            items.indices.all { items[it] === this.items[it] && items[it].count == sizes[it] } &&
            fluids.indices.all { fluids[it] === this.fluids[it] && fluids[it].amount == sizes[items.size + it] }
}
