package host.bisquit.foundation.compat.jei

import host.bisquit.foundation.crafting.Fabricators
import host.bisquit.foundation.crafting.Workbenches
import host.bisquit.foundation.gsmachine.GsFluidRecipes
import host.bisquit.foundation.gsmachine.GsRecipes
import host.bisquit.foundation.machine.compressor.Compressors
import net.minecraft.world.item.crafting.RecipeType
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.OnDatapackSyncEvent

/**
 * Recipes live only on the server, so the server sends the types JEI shows to every client with each datapack sync. Call
 * [register] once at mod construction on both sides; the plugin reads what arrives.
 */
object JeiRecipes {
    /** Crafting is included for the oxygen refill recipe, which JEI shows in its own category. */
    val types: List<RecipeType<*>>
        get() = listOf(
            Compressors.COMPRESSING.get(), Fabricators.RECIPES.get(), GsRecipes.ASSEMBLING.get(), GsRecipes.ROCKET_ASSEMBLING.get(),
            GsRecipes.RECYCLING.get(), GsFluidRecipes.GENERATOR_FUEL.get(), GsFluidRecipes.LIQUID_EXTRACTING.get(),
            GsFluidRecipes.LIQUID_SEPARATING.get(), Workbenches.RECIPES.get(), RecipeType.CRAFTING,
        )

    fun register() {
        NeoForge.EVENT_BUS.addListener { event: OnDatapackSyncEvent -> event.sendRecipes(types) }
    }
}
