package host.bisquit.foundation.compat.jei

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.crafting.NasaWorkbenchRecipe
import host.bisquit.foundation.crafting.SchematicPage
import host.bisquit.foundation.crafting.SchematicPages
import mezz.jei.api.helpers.IGuiHelper
import net.minecraft.world.item.crafting.RecipeHolder

internal class WorkbenchCategory(gui: IGuiHelper, val page: SchematicPage) {
    private val tallRocket = page.name in setOf("tier_2_rocket_gc", "tier_3_rocket_gc")
    private val cropY = when {
        tallRocket -> 0
        page.name == "astro_miner" -> 39
        else -> 4
    }
    private val height = when {
        tallRocket -> 126
        page.galaxySpace -> 151
        page.name == "astro_miner" -> 91
        page.name == "cargo_rocket" -> 125
        else -> 130
    }
    private val background = gui.createDrawable(
        if (tallRocket) texture("schematic_rocket_t${if (page.name == "tier_2_rocket_gc") 2 else 3}_recipe") else Foundation.id(page.texture),
        if (tallRocket) 0 else 3, cropY, if (page.galaxySpace) 187 else 168, height,
    )

    private fun y(index: Int, y: Int) = y - when {
        tallRocket && index < 19 -> 18
        page.name == "astro_miner" -> 13
        else -> 4
    }

    val category = SpaceCategory(
        holderType<NasaWorkbenchRecipe>("nasa_workbench/${page.name}"),
        jeiText("category.nasa_workbench").append(": ").append(page.title), background,
        gui.createDrawableItemLike(item("nasa_workbench")),
        layout = { builder, holder ->
            val recipe = holder.value
            page.slots.forEach { location ->
                val slot = builder.addInputSlot(location.x - 3, y(location.index, location.y))
                if (page.name == "tier_2_rocket" && location.index == 25) {
                    slot.setBackground(gui.createDrawable(Foundation.id(page.texture), 192, 21, 34, 34), -9, -9)
                        .setOverlay(gui.createDrawable(Foundation.id(page.texture), 192, 56, 34, 34), -9, -9)
                } else if (page.galaxySpace) slot.setBackground(gui.createDrawable(Foundation.id(page.texture), 192, 0, 20, 21), -2, -2)
                recipe.inputs[location.index]?.let(slot::addIngredients)
            }
            page.result?.let { location ->
                val slot = builder.addOutputSlot(location.x - 3, y(0, location.y)).addItemStack(recipe.result)
                if (page.galaxySpace) slot.setBackground(gui.createDrawable(Foundation.id(page.texture), 192, 21, 34, 34), -9, -9)
                if (!page.enabled) slot.addRichTooltipCallback { _, tooltip -> tooltip.add(jeiText("disabled_schematic")) }
            }
        }, extras = { graphics, _ ->
            page.decoration?.let { sprite ->
                graphics.blit(texture("schematics/schematic_parts"), sprite.x - 3, sprite.y - 4, sprite.u, sprite.v, sprite.width, sprite.height)
            }
        }, recipeId = RecipeHolder<NasaWorkbenchRecipe>::id,
    )
}

internal fun workbenchCategories(gui: IGuiHelper) = SchematicPages.all.filter { it.result != null }.map { WorkbenchCategory(gui, it) }
