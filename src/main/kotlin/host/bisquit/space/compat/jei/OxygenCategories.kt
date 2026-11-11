package host.bisquit.space.compat.jei

import host.bisquit.space.fluid.SpaceFluids
import host.bisquit.space.oxygen.OxygenProcessor
import mezz.jei.api.gui.drawable.IDrawableAnimated.StartDirection
import mezz.jei.api.helpers.IGuiHelper
import mezz.jei.api.recipe.RecipeIngredientRole.INPUT
import mezz.jei.api.recipe.RecipeIngredientRole.OUTPUT
import mezz.jei.api.recipe.RecipeType
import net.minecraft.core.BlockPos
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.Items
import net.neoforged.neoforge.fluids.FluidStack

internal class OxygenCategories(gui: IGuiHelper) {
    val compressing = compression(gui, false)
    val decompressing = compression(gui, true)

    private fun compression(gui: IGuiHelper, reverse: Boolean): SpaceCategory<OxygenCompression> {
        val machine = OxygenProcessor(BlockPos.ZERO, block("oxygen_compressor"), false)
        val name = if (reverse) "oxygen_decompressor" else "oxygen_compressor"
        val bar = gui.animation("compressor", 197, 7, 54, 7, direction = StartDirection.RIGHT, inverted = !reverse)
        val label = gui.region("compressor", 187, 0, 10, 10)
        return SpaceCategory(
            RecipeType.create("bisquitspace", name, OxygenCompression::class.java), jeiText("category.$name"),
            gui.region(if (reverse) "decompressor" else "compressor", 3, 4, 168, 80), gui.createDrawableItemLike(item(name)),
            layout = { builder, recipe ->
                builder.addInputSlot(14, 62).setStandardSlotBackground().addItemStack(if (reverse) recipe.full else recipe.empty)
                builder.fluid(if (reverse) OUTPUT else INPUT, 48, 30,
                    FluidStack(SpaceFluids.OXYGEN.source, recipe.full.maxDamage), machine.fluidTank.capacity)
                builder.addOutputSlot(130, 62).addItemStack(if (reverse) recipe.empty else recipe.full)
            }, extras = { graphics, _ -> label.draw(graphics, 97, 15); bar.draw(graphics, 110, 16) },
        )
    }

    val refill = SpaceCategory(
        RecipeType.create("bisquitspace", "oxygen_refill", OxygenRefill::class.java), jeiText("category.oxygen_refill"),
        gui.createDrawable(ResourceLocation.withDefaultNamespace("textures/gui/container/crafting_table.png"), 29, 16, 116, 54),
        gui.createDrawableItemLike(Items.CRAFTING_TABLE),
        layout = { builder, recipe ->
            builder.addInputSlot(1, 1).addItemStack(recipe.supply)
            builder.addInputSlot(19, 1).addItemStack(recipe.tank)
            builder.addOutputSlot(95, 19).addItemStack(recipe.result)
            if (!recipe.remainder.isEmpty) builder.addOutputSlot(95, 37).setStandardSlotBackground().addItemStack(recipe.remainder)
                .addRichTooltipCallback { _, tooltip -> tooltip.add(jeiText("remainder")) }
            builder.setShapeless(60, 0)
        }, recipeId = OxygenRefill::id,
    )

}
