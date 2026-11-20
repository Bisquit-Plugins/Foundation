package host.bisquit.foundation.compat.jei

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.crafting.SchematicPages
import host.bisquit.foundation.crafting.Workbenches
import host.bisquit.foundation.recipe.OxygenRefillRecipe
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.refining.GasLiquefier
import host.bisquit.foundation.refining.MethaneSynthesizer
import host.bisquit.foundation.refining.Refinery
import host.bisquit.foundation.refining.WaterElectrolyzer
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate

/** Kept independent of the plugin and JEI so a dedicated server can verify category recipe coverage. */
@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object RecipeCoverageGameTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun categoriesHaveRecipes(helper: GameTestHelper) {
        val types = setOf("compressing", "circuit_fabricating", "rocket_assembler", "assembling", "recycling", "rocket_assembling",
            "generator_fuel", "liquid_extracting", "liquid_separating")
        val registered = BuiltInRegistries.RECIPE_TYPE.keySet().filter { it.namespace == Foundation.ID }.map { it.path }.toSet()
        helper.assertTrue(registered == types, "Every registered custom recipe type must have a JEI category: $registered")
        val recipes = helper.level.recipeManager.recipes
        types.forEach { id ->
            helper.assertTrue(recipes.any { BuiltInRegistries.RECIPE_TYPE.getKey(it.value.type) == Foundation.id(id) }, "Empty JEI recipe type: $id")
        }
        val workbench = helper.level.recipeManager.getAllRecipesFor(Workbenches.RECIPES.get())
        SchematicPages.all.filter { it.result != null }.forEach { page ->
            helper.assertTrue(workbench.any { it.value.page == page.id }, "Empty JEI schematic category: ${page.id}")
        }
        helper.assertTrue(recipes.any { it.value is OxygenRefillRecipe }, "The oxygen refill category needs its crafting recipe")
        val compression = OxygenRecipes.compression()
        val refills = OxygenRecipes.refill(helper.level)
        helper.assertTrue(compression.isNotEmpty() && refills.isNotEmpty(), "Oxygen display recipes must include the registered tanks and supplies")
        val refinery = Refinery(BlockPos.ZERO, BuiltInRegistries.BLOCK.get(Foundation.id("refinery")).defaultBlockState())
        val refining = RefiningRecipes.refining()
        helper.assertTrue(refining.isNotEmpty() && refining.all { recipe ->
            recipe.oils.isNotEmpty() && recipe.oils.all { refinery.oilTank.isFluidValid(0, it) } && refinery.fuelTank.isFluidValid(0, recipe.fuel)
        }, "Refinery displays must use accepted oil and fuel")
        val liquefying = RefiningRecipes.liquefying()
        GasLiquefier.gases.forEach { gas ->
            helper.assertTrue(liquefying.any { it.input.fluid.isSame(gas.source.get()) }, "Missing liquefier gas: ${gas.id}")
        }
        GasLiquefier.products.forEach { product ->
            helper.assertTrue(liquefying.any { it.atmospheric && it.output.fluid.isSame(product.source.get()) }, "Missing atmospheric product: ${product.id}")
        }
        GasLiquefier.containerGases.forEach { (liquid, _) ->
            helper.assertTrue(liquefying.any { it.input.fluid.isSame(liquid.source.get()) }, "Missing liquefier container input: ${liquid.id}")
        }
        val synthesizing = RefiningRecipes.synthesizing()
        helper.assertTrue(synthesizing.any { it.fragments > 0 } && synthesizing.any { !it.carbonDioxide.isEmpty },
            "Methane displays must cover carbon fragments and atmospheric carbon dioxide")
        helper.assertTrue(synthesizing.all { it.hydrogen.amount == it.methane.amount * MethaneSynthesizer.HYDROGEN_PER_METHANE },
            "Methane displays must supply enough hydrogen for their full output")
        val electrolyzing = RefiningRecipes.electrolyzing()
        helper.assertTrue(electrolyzing.isNotEmpty() && electrolyzing.all {
            it.water.amount == WaterElectrolyzer.WATER_INPUT && it.oxygen.fluid.isSame(SpaceFluids.OXYGEN.source.get()) &&
                it.hydrogen.fluid.isSame(SpaceFluids.HYDROGEN.source.get())
        }, "Electrolyzer displays must include water and both gas outputs")
        Foundation.LOGGER.info("JEI refining coverage: refinery {}; liquefier {}; synthesizer {}; electrolyzer {}",
            refining.size, liquefying.size, synthesizing.size, electrolyzing.size)
        Foundation.LOGGER.info("JEI recipe coverage: {}; NASA pages: {}; oxygen compression/decompression: {}; oxygen refill: {}",
            types.associateWith { id -> recipes.count { BuiltInRegistries.RECIPE_TYPE.getKey(it.value.type) == Foundation.id(id) } },
            SchematicPages.all.filter { it.result != null }.associate { page -> page.name to workbench.count { it.value.page == page.id } },
            compression.size, refills.size)
        helper.succeed()
    }
}
