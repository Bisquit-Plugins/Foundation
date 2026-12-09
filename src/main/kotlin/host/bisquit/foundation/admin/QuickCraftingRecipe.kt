package host.bisquit.foundation.admin

import host.bisquit.foundation.Foundation
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.CraftingInput
import net.minecraft.world.item.crafting.CraftingRecipe
import net.minecraft.world.item.crafting.RecipeSerializer
import net.minecraft.world.item.crafting.ShapedRecipe
import net.neoforged.neoforge.registries.DeferredRegister

/** The wire and battery recipes keep their ingredients and scale their output in quick mode. */
class QuickCraftingRecipe(val base: ShapedRecipe) : CraftingRecipe by base {
    override fun assemble(input: CraftingInput): ItemStack {
        val result = base.assemble(input)
        if (!AdminConfig.quickMode.get()) return result
        return result.copyWithCount(when (BuiltInRegistries.ITEM.getKey(result.item).path) {
            "aluminum_wire" -> 9
            "battery" -> 3
            else -> result.count
        })
    }

    override fun getSerializer() = SERIALIZER.get()

    companion object {
        val register = DeferredRegister.create(Registries.RECIPE_SERIALIZER, Foundation.ID)
        val SERIALIZER = register.register("quick_crafting") { ->
            RecipeSerializer(
                ShapedRecipe.MAP_CODEC.xmap(::QuickCraftingRecipe, QuickCraftingRecipe::base),
                ShapedRecipe.STREAM_CODEC.map(::QuickCraftingRecipe, QuickCraftingRecipe::base),
            )
        }
    }
}
