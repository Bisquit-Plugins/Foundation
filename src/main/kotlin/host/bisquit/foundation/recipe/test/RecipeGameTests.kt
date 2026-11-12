package host.bisquit.foundation.recipe.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.fluid.CanisterItem
import host.bisquit.foundation.recipe.OxygenRefillRecipe
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.CraftingInput
import net.minecraft.world.item.crafting.RecipeType
import net.neoforged.neoforge.fluids.SimpleFluidContent
import net.neoforged.neoforge.fluids.capability.IFluidHandler
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object RecipeGameTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun oxygenMaskMakesAstroWolfGearUsableInSurvival(helper: GameTestHelper) {
        val player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL)
        val wolf = helper.spawn(net.minecraft.world.entity.EntityType.WOLF, 2, 2, 2)
        wolf.tame(player)
        wolf.health = 6f
        wolf.isOrderedToSit = true
        val mask = ItemStack(BuiltInRegistries.ITEM.get(Foundation.id("oxygen_mask")), 2)
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, mask)
        val event = net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract(player, net.minecraft.world.InteractionHand.MAIN_HAND, wolf)
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(event)
        val pet = helper.getEntities(host.bisquit.foundation.creature.CreatureFeature.astroWolf.get(), net.minecraft.core.BlockPos(2, 2, 2), 2.0).single()
        helper.assertTrue(event.isCanceled && wolf.isRemoved, "The mask must replace the tamed wolf")
        helper.assertTrue(pet.ownerUUID == player.uuid && pet.isTame && pet.isOrderedToSit && pet.health == 6f && pet.maxHealth == 30f,
            "Conversion must preserve the owner, sitting state and health, with the legacy conversion maximum")
        helper.assertTrue(mask.count == 2, "The legacy conversion does not consume the mask")
        helper.assertTrue(pet.gear.canPlaceItem(1, ItemStack(BuiltInRegistries.ITEM.get(Foundation.id("wolf_thermal_suit")))),
            "The converted wolf must accept the survival-crafted suit")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun everyLoadedRecipeHasResolvableIngredients(helper: GameTestHelper) {
        val broken = helper.level.recipeManager.recipes.filter { holder ->
            holder.id().namespace == Foundation.ID && holder.value().ingredients.any { ingredient ->
                !ingredient.isEmpty && ingredient.hasNoItems()
            }
        }.map { it.id() }
        helper.assertTrue(broken.isEmpty(), "Recipes with unresolved item ingredients or empty tags: $broken")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun liquidOxygenRefillRetainsTheLegacyRemainder(helper: GameTestHelper) {
        val recipe = helper.level.recipeManager.byKey(Foundation.id("oxygen_refill")).orElseThrow().value() as OxygenRefillRecipe
        fun stack(id: String) = ItemStack(BuiltInRegistries.ITEM.get(Foundation.id(id)))
        fun check(amount: Int, damage: Int, resultDamage: Int, remainder: Int) {
            val handler = CanisterItem.Handler(stack("liquid_oxygen_canister"))
            handler.drain(1000 - amount, IFluidHandler.FluidAction.EXECUTE)
            val supply = handler.container
            val tank = stack("heavy_oxygen_tank").apply { damageValue = damage }
            val input = CraftingInput.of(2, 1, listOf(supply, tank))
            helper.assertTrue(recipe.matches(input, helper.level), "LOX and a depleted tank must match")
            val result = recipe.assemble(input, helper.level.registryAccess())
            helper.assertTrue(result.`is`(tank.item) && result.damageValue == resultDamage && tank.damageValue == damage,
                "Refill must copy and fill the tank with legacy rounding")
            val left = recipe.getRemainingItems(input)[0]
            helper.assertTrue(left.getOrDefault(CanisterItem.CONTENTS, SimpleFluidContent.EMPTY).amount == remainder,
                "Refill must return $remainder mB of LOX")
            if (remainder == 0) helper.assertTrue(left.`is`(BuiltInRegistries.ITEM.get(Foundation.id("oil_canister"))),
                "Exhausted LOX must return an empty canister")
            helper.assertTrue(supply.getOrDefault(CanisterItem.CONTENTS, SimpleFluidContent.EMPTY).amount == amount, "Recipe preview must not consume LOX")
        }
        check(1000, 2700, 0, 750)
        check(250, 2700, 0, 0)
        check(100, 2700, 1620, 0)
        check(1000, 1, 0, 1000)
        val infinite = stack("infinite_oxygen")
        val input = CraftingInput.of(2, 1, listOf(infinite, stack("heavy_oxygen_tank").apply { damageValue = 2700 }))
        helper.assertTrue(recipe.matches(input, helper.level) && recipe.assemble(input, helper.level.registryAccess()).damageValue == 0,
            "Infinite oxygen also refills a tank")
        helper.assertTrue(ItemStack.matches(recipe.getRemainingItems(input)[0], infinite), "Infinite oxygen must be returned unchanged")
        val full = CraftingInput.of(2, 1, listOf(infinite, stack("heavy_oxygen_tank")))
        helper.assertFalse(recipe.matches(full, helper.level), "A full tank must not match")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun everyConvertedRecipeLoads(helper: GameTestHelper) {
        val manager = helper.level.recipeManager
        val missing = convertedRecipeIds.filter { manager.byKey(Foundation.id(it)).isEmpty }
        helper.assertTrue(missing.isEmpty(), "Converted recipes missing from the server recipe manager: $missing")
        val incomplete = convertedRecipeIds.filter {
            manager.byKey(Foundation.id(it)).orElseThrow().value().isIncomplete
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
                if (':' in id) ResourceLocation.parse(id) else Foundation.id(id),
            ))
        })
        val holder = helper.level.recipeManager.getRecipeFor(
            RecipeType.CRAFTING, input, helper.level, Foundation.id(recipeId),
        ).orElseThrow { IllegalStateException("No crafting recipe for $recipeId") }
        helper.assertTrue(holder.id() == Foundation.id(recipeId), "Expected $recipeId, matched ${holder.id()}")
        val result = holder.value().assemble(input, helper.level.registryAccess())
        helper.assertTrue(
            result.item === BuiltInRegistries.ITEM.get(Foundation.id(resultId)) && result.count == count,
            "$recipeId should produce $count $resultId, got $result",
        )
    }
}
