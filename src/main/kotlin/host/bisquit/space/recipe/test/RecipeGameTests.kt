package host.bisquit.space.recipe.test

import host.bisquit.space.BisquitSpace
import host.bisquit.space.core.test.CoreGameTests
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.CraftingInput
import net.minecraft.world.item.crafting.RecipeType
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate

@GameTestHolder(BisquitSpace.ID)
@PrefixGameTestTemplate(false)
object RecipeGameTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun everyConvertedRecipeLoads(helper: GameTestHelper) {
        val manager = helper.level.recipeManager
        val missing = convertedRecipeIds.filter { manager.byKey(BisquitSpace.id(it)).isEmpty }
        helper.assertTrue(missing.isEmpty(), "Converted recipes missing from the server recipe manager: $missing")
        val incomplete = convertedRecipeIds.filter {
            manager.byKey(BisquitSpace.id(it)).orElseThrow().value().isIncomplete
        }
        helper.assertTrue(incomplete.isEmpty(), "Converted recipes with empty ingredients or tags: $incomplete")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun galacticraftOxygenFanCrafts(helper: GameTestHelper) {
        assertCrafts(
            helper, "oxygen_fan", "oxygen_fan", 1,
            listOf(
                "compressed_steel", "", "compressed_steel",
                "", "basic_wafer", "",
                "compressed_steel", "minecraft:redstone", "compressed_steel",
            ),
        )
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun galaxyspaceFuturisticGlassCrafts(helper: GameTestHelper) {
        assertCrafts(
            helper, "futuristic_glass", "futuristic_glass", 8,
            List(9) { if (it == 4) "steel_pole" else "minecraft:glass" },
        )
        helper.succeed()
    }

    private fun assertCrafts(helper: GameTestHelper, recipeId: String, resultId: String, count: Int, grid: List<String>) {
        val input = CraftingInput.of(3, 3, grid.map { id ->
            if (id.isEmpty()) ItemStack.EMPTY
            else ItemStack(BuiltInRegistries.ITEM.get(
                if (':' in id) ResourceLocation.parse(id) else BisquitSpace.id(id),
            ))
        })
        val holder = helper.level.recipeManager.getRecipeFor(
            RecipeType.CRAFTING, input, helper.level, BisquitSpace.id(recipeId),
        ).orElseThrow { IllegalStateException("No crafting recipe for $recipeId") }
        helper.assertTrue(holder.id() == BisquitSpace.id(recipeId), "Expected $recipeId, matched ${holder.id()}")
        val result = holder.value().assemble(input, helper.level.registryAccess())
        helper.assertTrue(
            result.item === BuiltInRegistries.ITEM.get(BisquitSpace.id(resultId)) && result.count == count,
            "$recipeId should produce $count $resultId, got $result",
        )
    }
}
