package host.bisquit.space.compat.jei

import host.bisquit.space.BisquitSpace
import host.bisquit.space.core.test.CoreGameTests
import host.bisquit.space.crafting.SchematicPages
import host.bisquit.space.crafting.Workbenches
import host.bisquit.space.recipe.OxygenRefillRecipe
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate

/** Kept independent of the plugin and JEI so a dedicated server can verify category recipe coverage. */
@GameTestHolder(BisquitSpace.ID)
@PrefixGameTestTemplate(false)
object RecipeCoverageGameTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun categoriesHaveRecipes(helper: GameTestHelper) {
        val types = setOf("compressing", "circuit_fabricating", "nasa_workbench", "assembling", "recycling", "rocket_assembling",
            "generator_fuel", "liquid_extracting", "liquid_separating")
        val registered = BuiltInRegistries.RECIPE_TYPE.keySet().filter { it.namespace == BisquitSpace.ID }.map { it.path }.toSet()
        helper.assertTrue(registered == types, "Every registered custom recipe type must have a JEI category: $registered")
        val recipes = helper.level.recipeManager.recipes
        types.forEach { id ->
            helper.assertTrue(recipes.any { BuiltInRegistries.RECIPE_TYPE.getKey(it.value.type) == BisquitSpace.id(id) }, "Empty JEI recipe type: $id")
        }
        val workbench = helper.level.recipeManager.getAllRecipesFor(Workbenches.RECIPES.get())
        SchematicPages.all.filter { it.result != null }.forEach { page ->
            helper.assertTrue(workbench.any { it.value.page == page.id }, "Empty JEI schematic category: ${page.id}")
        }
        helper.assertTrue(recipes.any { it.value is OxygenRefillRecipe }, "The oxygen refill category needs its crafting recipe")
        val compression = OxygenRecipes.compression()
        val refills = OxygenRecipes.refill(helper.level)
        helper.assertTrue(compression.isNotEmpty() && refills.isNotEmpty(), "Oxygen display recipes must include the registered tanks and supplies")
        BisquitSpace.LOGGER.info("JEI recipe coverage: {}; NASA pages: {}; oxygen compression/decompression: {}; oxygen refill: {}",
            types.associateWith { id -> recipes.count { BuiltInRegistries.RECIPE_TYPE.getKey(it.value.type) == BisquitSpace.id(id) } },
            SchematicPages.all.filter { it.result != null }.associate { page -> page.name to workbench.count { it.value.page == page.id } },
            compression.size, refills.size)
        helper.succeed()
    }
}
