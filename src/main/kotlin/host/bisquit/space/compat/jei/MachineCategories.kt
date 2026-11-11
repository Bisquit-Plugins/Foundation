package host.bisquit.space.compat.jei

import host.bisquit.space.BisquitSpace
import host.bisquit.space.crafting.CircuitFabricatingRecipe
import host.bisquit.space.gsmachine.*
import host.bisquit.space.machine.compressor.CompressingRecipe
import host.bisquit.space.machine.compressor.Compressors
import host.bisquit.space.machine.compressor.ShapedCompressingRecipe
import mezz.jei.api.helpers.IGuiHelper
import mezz.jei.api.recipe.RecipeIngredientRole.INPUT
import mezz.jei.api.recipe.RecipeIngredientRole.OUTPUT
import mezz.jei.api.recipe.RecipeType
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.Recipe
import net.minecraft.world.item.crafting.RecipeHolder

internal fun item(id: String) = BuiltInRegistries.ITEM.get(BisquitSpace.id(id))
internal fun block(id: String) = BuiltInRegistries.BLOCK.get(BisquitSpace.id(id)).defaultBlockState()
internal fun <R : Recipe<*>> holderType(id: String) = RecipeType.createRecipeHolderType<R>(BisquitSpace.id(id))

internal class MachineCategories(gui: IGuiHelper) {
    val compressing = run {
        val arrow = gui.animation("ingot_compressor", 176, 13, 52, 17, Compressors.PROCESS_TIME)
        SpaceCategory(
            holderType<CompressingRecipe>("compressing"), jeiText("category.compressing"),
            gui.region("ingot_compressor", 18, 17, 137, 78), gui.createDrawableItemLike(item("compressor")),
            layout = { builder, holder ->
                val recipe = holder.value
                val width = if (recipe is ShapedCompressingRecipe) recipe.pattern.width() else 3
                repeat(9) { index ->
                    val column = index % 3
                    val row = index / 3
                    val ingredientIndex = row * width + column
                    val ingredient = if (column < width) recipe.ingredients.getOrNull(ingredientIndex) else null
                    val slot = builder.addInputSlot(column * 18 + 1, row * 18 + 1)
                    if (ingredient != null) slot.addIngredients(ingredient)
                }
                if (recipe !is ShapedCompressingRecipe) builder.setShapeless()
                builder.addOutputSlot(120, 21).addItemStack(recipe.result)
            },
            extras = { graphics, _ -> arrow.draw(graphics, 59, 19) }, recipeId = RecipeHolder<CompressingRecipe>::id,
        )
    }

    val fabricating = run {
        val arrow = gui.animation("circuit_fabricator", 176, 17, 51, 10)
        val positions = listOf(12 to 13, 71 to 42, 71 to 60, 119 to 42, 142 to 16)
        SpaceCategory(
            holderType<CircuitFabricatingRecipe>("circuit_fabricating"), jeiText("category.circuit_fabricating"),
            gui.region("circuit_fabricator", 3, 4, 168, 101), gui.createDrawableItemLike(item("circuit_fabricator")),
            layout = { builder, holder ->
                positions.forEachIndexed { index, (x, y) -> builder.addInputSlot(x, y).addIngredients(holder.value.inputs[index]) }
                builder.addOutputSlot(149, 82).addItemStack(holder.value.result)
            }, extras = { graphics, _ -> arrow.draw(graphics, 85, 16) }, recipeId = RecipeHolder<CircuitFabricatingRecipe>::id,
        )
    }

    val assembling = run {
        val arrow = gui.animation("modern_gui", 181, 125, 36, 16)
        val blank = gui.region("modern_gui", 181, 109, 36, 15)
        SpaceCategory(
            holderType<AssemblyRecipe>("assembling"), jeiText("category.assembling"), modernBackground(),
            gui.createDrawableItemLike(item("assembly_machine")),
            layout = { builder, holder ->
                repeat(9) { index ->
                    val slot = builder.addInputSlot(index % 3 * 19 + 11, index / 3 * 19 + 21).setStandardSlotBackground()
                    holder.value.inputs.getOrNull(index)?.let(slot::addIngredients)
                }
                builder.addOutputSlot(140, 40).setStandardSlotBackground().addItemStack(holder.value.result)
                if (!holder.value.shaped) builder.setShapeless()
            }, extras = { graphics, _ -> blank.draw(graphics, 85, 39); arrow.draw(graphics, 85, 38) },
            recipeId = RecipeHolder<AssemblyRecipe>::id,
        )
    }

    val rocketAssembling = run {
        val arrow = gui.animation("rocket_assembly", 206, 229, 50, 9)
        val blank = gui.region("rocket_assembly", 204, 96, 52, 9)
        val slot = gui.region("rocket_assembly", 204, 75, 20, 20)
        val result = gui.region("rocket_assembly", 215, 144, 34, 34)
        val positions = listOf(37 to 12, 37 to 39, 37 to 67, 37 to 97, 13 to 72, 61 to 72, 13 to 107, 61 to 107,
            77 to 24, 100 to 24, 121 to 24, 142 to 24)
        SpaceCategory(
            holderType<AssemblyRecipe>("rocket_assembling"), jeiText("category.rocket_assembling"),
            gui.region("rocket_assembly", 3, 15, 161, 141), gui.createDrawableItemLike(item("rocket_assembler")),
            layout = { builder, holder ->
                positions.forEachIndexed { index, (x, y) ->
                    val input = builder.addInputSlot(x, y).setBackground(slot, -2, -2)
                    holder.value.inputs.getOrNull(index)?.let(input::addIngredients)
                }
                builder.addOutputSlot(135, 70).setBackground(result, -9, -9).addItemStack(holder.value.result)
                builder.setShapeless(85, 125)
            }, extras = { graphics, _ -> blank.draw(graphics, 106, 105); arrow.draw(graphics, 107, 105) },
            recipeId = RecipeHolder<AssemblyRecipe>::id,
        )
    }

    val recycling = run {
        val machine = RecyclerBlockEntity(BlockPos.ZERO, block("universal_recycler"))
        val arrow = gui.animation("modern_gui", 181, 125, 36, 16, machine.processTime)
        val blank = gui.region("modern_gui", 181, 109, 36, 15)
        val tank = gui.region("modern_gui", 180, 67, 18, 40)
        val overlay = gui.region("modern_gui", 201, 67, 18, 40)
        SpaceCategory(
            holderType<RecyclingRecipe>("recycling"), jeiText("category.recycling"), modernBackground(),
            gui.createDrawableItemLike(item("universal_recycler")),
            layout = { builder, holder ->
                val recipe = holder.value
                builder.addInputSlot(21, 36).setStandardSlotBackground()
                    .addItemStacks(recipe.input.items.map { it.copyWithCount(recipe.count) })
                recipe.outputs.forEachIndexed { index, output ->
                    builder.addOutputSlot(91 + index * 22, 36).setStandardSlotBackground().addItemStack(output.stack)
                        .addRichTooltipCallback { _, tooltip -> tooltip.add(jeiText("chance").append(": ${output.chance}%")) }
                }
                if (recipe.fluid.amount > 0) builder.fluid(OUTPUT, 147, 24, recipe.fluid.stack(), machine.fluidTank.capacity)
                    .setBackground(tank, -1, -1).setOverlay(overlay, 0, -1)
            }, extras = { graphics, _ -> blank.draw(graphics, 45, 39); arrow.draw(graphics, 45, 38) },
            recipeId = RecipeHolder<RecyclingRecipe>::id,
        )
    }

    val generatorFuel = run {
        val liquid = FluidGeneratorBlockEntity(BlockPos.ZERO, block("fuel_generator"), false)
        val gas = FluidGeneratorBlockEntity(BlockPos.ZERO, block("gas_generator"), true)
        val arrow = gui.animation("modern_gui", 181, 125, 36, 16)
        SpaceCategory(
            holderType<GeneratorFuelRecipe>("generator_fuel"), jeiText("category.generator_fuel"), modernBackground(),
            gui.createDrawableItemLike(item("fuel_generator")),
            layout = { builder, holder ->
                val recipe = holder.value
                builder.modernFluid(gui, INPUT, 16, 36, listOf(recipe.fuel) + recipe.alternatives.map { it.copyWithAmount(recipe.fuel.amount) },
                    if (recipe.gas) gas.fluidTank.capacity else liquid.fluidTank.capacity)
                builder.addSlot(mezz.jei.api.recipe.RecipeIngredientRole.RENDER_ONLY, 122, 35)
                    .addItemStack(ItemStack(item(if (recipe.gas) "gas_generator" else "fuel_generator")))
            }, extras = { graphics, holder ->
                arrow.draw(graphics, 45, 40)
                val font = net.minecraft.client.Minecraft.getInstance().font
                graphics.drawString(font, Component.literal("${holder.value.duration} t"), 86, 20, 0xFFFFFF, false)
                graphics.drawString(font, Component.literal("×${holder.value.multiplier}"), 86, 57, 0xFFFFFF, false)
            }, recipeId = RecipeHolder<GeneratorFuelRecipe>::id,
        )
    }

    val extracting = run {
        val machine = LiquidExtractorBlockEntity(BlockPos.ZERO, block("liquid_extractor"))
        val arrow = gui.animation("modern_gui", 181, 125, 36, 16)
        SpaceCategory(
            holderType<LiquidExtractingRecipe>("liquid_extracting"), jeiText("category.liquid_extracting"), modernBackground(),
            gui.createDrawableItemLike(item("liquid_extractor")),
            layout = { builder, holder ->
                builder.addInputSlot(21, 36).setStandardSlotBackground().addItemStacks(holder.value.blocks.map(::ItemStack))
                builder.modernFluid(gui, OUTPUT, 125, 24, listOf(holder.value.fluid), machine.fluidTank.capacity)
            }, extras = { graphics, _ -> arrow.draw(graphics, 65, 38) }, recipeId = RecipeHolder<LiquidExtractingRecipe>::id,
        )
    }

    val separating = separator(gui, false)
    val combining = separator(gui, true)

    private fun separator(gui: IGuiHelper, reverse: Boolean): SpaceCategory<RecipeHolder<LiquidSeparatingRecipe>> {
        val machine = LiquidSeparatorBlockEntity(BlockPos.ZERO, block("liquid_separator"))
        val right = gui.animation("modern_gui", 192, 125, 26, 15)
        val left = gui.animation("modern_gui", 181, 158, 26, 15)
        return SpaceCategory(
            holderType<LiquidSeparatingRecipe>(if (reverse) "liquid_combining" else "liquid_separating"),
            jeiText(if (reverse) "category.liquid_combining" else "category.liquid_separating"), modernBackground(),
            gui.createDrawableItemLike(item("liquid_separator")),
            layout = { builder, holder ->
                val recipe = holder.value
                builder.modernFluid(gui, if (reverse) OUTPUT else INPUT, 69, 25, listOf(recipe.input), machine.fluidTank.capacity)
                builder.modernFluid(gui, if (reverse) INPUT else OUTPUT, 125, 25, listOf(recipe.first), machine.firstTank.capacity)
                builder.modernFluid(gui, if (reverse) INPUT else OUTPUT, 10, 25, listOf(recipe.second), machine.secondTank.capacity)
            }, extras = { graphics, _ ->
                (if (reverse) left else right).draw(graphics, 100, 35)
                (if (reverse) right else left).draw(graphics, 35, 35)
            }, recipeId = RecipeHolder<LiquidSeparatingRecipe>::id,
        )
    }

    val all get() = listOf(compressing, fabricating, assembling, rocketAssembling, recycling, generatorFuel, extracting, separating, combining)
}
