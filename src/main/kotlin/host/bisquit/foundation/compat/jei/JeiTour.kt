package host.bisquit.foundation.compat.jei

import host.bisquit.foundation.Foundation
import mezz.jei.api.runtime.IJeiRuntime
import kotlin.streams.asSequence

/** Opens this mod's JEI categories for the development tour (`devtour`); only touched when JEI is loaded. */
internal object JeiTour {
    var runtime: IJeiRuntime? = null

    private fun types() = runtime?.recipeManager?.createRecipeCategoryLookup()?.get()?.asSequence()
        ?.map { it.recipeType }?.filter { it.uid.namespace == Foundation.ID }?.toList().orEmpty()

    fun categories() = types().map { it.uid.path }

    fun order() = runtime?.ingredientFilter?.filteredItemStacks.orEmpty()
        .map { net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(it.item) }.filter { it.namespace == Foundation.ID }.map { it.path }

    fun show(path: String): Boolean {
        val type = types().find { it.uid.path == path } ?: return false
        checkNotNull(runtime).recipesGui.showTypes(listOf(type))
        return true
    }
}
