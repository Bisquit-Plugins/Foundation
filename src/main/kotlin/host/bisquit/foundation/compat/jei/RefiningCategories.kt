package host.bisquit.foundation.compat.jei

import host.bisquit.foundation.refining.GasLiquefier
import host.bisquit.foundation.refining.MethaneSynthesizer
import host.bisquit.foundation.refining.Refinery
import host.bisquit.foundation.refining.WaterElectrolyzer
import mezz.jei.api.gui.drawable.IDrawableAnimated.StartDirection
import mezz.jei.api.helpers.IGuiHelper
import mezz.jei.api.recipe.RecipeIngredientRole.INPUT
import mezz.jei.api.recipe.RecipeIngredientRole.OUTPUT
import mezz.jei.api.recipe.RecipeIngredientRole.RENDER_ONLY
import mezz.jei.api.recipe.RecipeType
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.neoforged.neoforge.fluids.FluidStack

internal class RefiningCategories(gui: IGuiHelper) {
    val refinery = run {
        val machine = Refinery(BlockPos.ZERO, block("refinery"))
        val oil = gui.animation("refinery_recipe", 176, 0, 16, 38, direction = StartDirection.TOP, inverted = true)
        val fuel = gui.animation("refinery_recipe", 192, 0, 16, 38, direction = StartDirection.BOTTOM)
        SpaceCategory(
            RecipeType.create("foundation", "refinery", RefiningConversion::class.java), jeiText("category.refinery"),
            gui.region("refinery_recipe", 3, 4, 168, 64), gui.createDrawableItemLike(item("refinery")),
            layout = { builder, recipe ->
                builder.addInputSlot(40, 3).addItemStack(RefiningRecipes.canister(recipe.oils.first()))
                builder.addOutputSlot(114, 3).addItemStack(RefiningRecipes.canister(recipe.fuel))
                builder.fluid(INPUT, 40, 24, recipe.oils, machine.oilTank.capacity)
                builder.fluid(OUTPUT, 114, 24, recipe.fuel, machine.fuelTank.capacity)
                    .addRichTooltipCallback { _, tooltip -> tooltip.add(cycleTimes(Refinery::cycleTicks)) }
            }, extras = { graphics, _ -> oil.draw(graphics, 40, 24); fuel.draw(graphics, 114, 24) },
        )
    }

    val liquefier = run {
        val machine = GasLiquefier(BlockPos.ZERO, block("gas_liquefier"))
        val gasBars = listOf(1, 18, 34, 85).map { u ->
            gui.animation("gases_methane_oxygen_nitrogen", u, 0, 16, 38, direction = StartDirection.TOP, inverted = true)
        }
        val air = gui.animation("gases_methane_oxygen_nitrogen", 34, 0, 16, 38, direction = StartDirection.TOP, inverted = true)
        val products = listOf(
            gui.animation("gas_liquefier_recipe", 176, 0, 16, 38, direction = StartDirection.BOTTOM),
            gui.animation("gases_methane_oxygen_nitrogen", 18, 0, 16, 38, direction = StartDirection.BOTTOM),
            gui.animation("gases_methane_oxygen_nitrogen", 68, 0, 16, 38, direction = StartDirection.BOTTOM),
            gui.animation("gases_methane_oxygen_nitrogen", 85, 0, 16, 38, direction = StartDirection.BOTTOM),
        )
        SpaceCategory(
            RecipeType.create("foundation", "gas_liquefier", LiquefyingConversion::class.java), jeiText("category.gas_liquefier"),
            gui.region("gas_liquefier_recipe", 3, 4, 168, 64), gui.createDrawableItemLike(item("gas_liquefier")),
            layout = { builder, recipe ->
                val outputX = if (recipe.product <= 1) 124 else 105
                val input = builder.addInputSlot(40, 3)
                val inputContainer = if (recipe.atmospheric) ItemStack(item("atmospheric_valve")) else RefiningRecipes.canister(recipe.input)
                if (!inputContainer.isEmpty) input.addItemStack(inputContainer)
                val output = builder.addOutputSlot(outputX, 3)
                val outputContainer = RefiningRecipes.canister(
                    if (recipe.product == 0) FluidStack(GasLiquefier.METHANE_CONTAINER_PRODUCT.source, recipe.output.amount) else recipe.output,
                )
                if (!outputContainer.isEmpty) output.addItemStack(outputContainer)
                builder.fluid(INPUT, 40, 24, recipe.input, machine.gasTank.capacity)
                builder.fluid(OUTPUT, outputX, 24, recipe.output, machine.liquidTank.capacity)
                    .addRichTooltipCallback { _, tooltip ->
                        tooltip.add(cycleTimes(GasLiquefier::cycleTicks))
                        if (recipe.atmospheric) tooltip.add(Component.translatable("jei.foundation.atmospheric_yields",
                            GasLiquefier.MAX_LIQUID_OUTPUT, GasLiquefier.MIXED_ATMOSPHERE_OUTPUT,
                            GasLiquefier.ATMOSPHERIC_YIELD_DIVISOR, GasLiquefier.MIN_LIQUID_OUTPUT))
                    }
            }, extras = { graphics, recipe ->
                (if (recipe.atmospheric) air else gasBars[recipe.product]).draw(graphics, 40, 24)
                products[recipe.product].draw(graphics, if (recipe.product <= 1) 124 else 105, 24)
            },
        )
    }

    val synthesizer = run {
        val machine = MethaneSynthesizer(BlockPos.ZERO, block("methane_synthesizer"))
        val hydrogen = gui.animation("gases_methane_oxygen_nitrogen", 35, 0, 16, 38, direction = StartDirection.TOP, inverted = true)
        val carbon = gui.animation("gases_methane_oxygen_nitrogen", 35, 0, 16, 20, direction = StartDirection.TOP, inverted = true)
        val methane = gui.animation("gases_methane_oxygen_nitrogen", 1, 0, 16, 38, direction = StartDirection.BOTTOM)
        SpaceCategory(
            RecipeType.create("foundation", "methane_synthesizer", SynthesizingConversion::class.java), jeiText("category.methane_synthesizer"),
            gui.region("methane_synthesizer_recipe", 3, 4, 168, 66), gui.createDrawableItemLike(item("methane_synthesizer")),
            layout = { builder, recipe ->
                builder.addInputSlot(29, 3).addItemStack(RefiningRecipes.canister(recipe.hydrogen))
                if (recipe.fragments > 0) builder.addInputSlot(50, 49).addItemStack(ItemStack(item("carbon_fragments"), recipe.fragments))
                else {
                    builder.addInputSlot(50, 3).addItemStack(ItemStack(item("atmospheric_valve")))
                    builder.fluid(INPUT, 50, 24, recipe.carbonDioxide, machine.carbonDioxideTank.capacity, height = 20)
                }
                builder.addOutputSlot(114, 3).addItemStack(RefiningRecipes.canister(recipe.methane))
                builder.fluid(INPUT, 29, 24, recipe.hydrogen, machine.hydrogenTank.capacity)
                builder.fluid(OUTPUT, 114, 24, recipe.methane, machine.methaneTank.capacity)
                    .addRichTooltipCallback { _, tooltip -> tooltip.add(cycleTimes(MethaneSynthesizer::cycleTicks)) }
            }, extras = { graphics, recipe ->
                hydrogen.draw(graphics, 29, 24)
                if (recipe.fragments == 0) carbon.draw(graphics, 50, 24)
                methane.draw(graphics, 114, 24)
            },
        )
    }

    val electrolyzer = run {
        val machine = WaterElectrolyzer(BlockPos.ZERO, block("water_electrolyzer"))
        val oxygen = gui.animation("gases_methane_oxygen_nitrogen", 18, 0, 16, 38, direction = StartDirection.BOTTOM)
        val hydrogen = gui.animation("gases_methane_oxygen_nitrogen", 35, 0, 16, 38, direction = StartDirection.BOTTOM)
        SpaceCategory(
            RecipeType.create("foundation", "water_electrolyzer", ElectrolyzingConversion::class.java), jeiText("category.water_electrolyzer"),
            gui.region("gas_liquefier", 3, 4, 168, 66), gui.createDrawableItemLike(item("water_electrolyzer")),
            layout = { builder, recipe ->
                builder.addSlot(RENDER_ONLY, 4, 3).addItemStack(ItemStack(Items.WATER_BUCKET))
                builder.addSlot(RENDER_ONLY, 129, 3).addItemStack(ItemStack(item("atmospheric_valve")))
                builder.addSlot(RENDER_ONLY, 150, 3).addItemStack(ItemStack(item("atmospheric_valve")))
                builder.fluid(INPUT, 4, 24, recipe.water, machine.waterTank.capacity)
                builder.fluid(OUTPUT, 129, 24, recipe.oxygen, machine.oxygenTank.capacity)
                builder.fluid(OUTPUT, 150, 24, recipe.hydrogen, machine.hydrogenTank.capacity)
                    .addRichTooltipCallback { _, tooltip -> tooltip.add(cycleTimes(WaterElectrolyzer::cycleTicks)) }
            }, extras = { graphics, _ -> oxygen.draw(graphics, 129, 24); hydrogen.draw(graphics, 150, 24) },
        )
    }

    private fun cycleTimes(ticks: (Int) -> Int) = Component.literal("T1: ${ticks(1)} t, T2: ${ticks(2)} t, T3+: ${ticks(3)} t")

    val all get() = listOf(refinery, liquefier, synthesizer, electrolyzer)
}
