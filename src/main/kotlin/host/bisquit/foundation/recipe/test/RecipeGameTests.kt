package host.bisquit.foundation.recipe.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.fluid.CanisterItem
import host.bisquit.foundation.recipe.OxygenRefillRecipe
import net.minecraft.core.registries.BuiltInRegistries
import host.bisquit.foundation.core.test.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.CraftingInput
import host.bisquit.foundation.machine.MachineRecipe
import host.bisquit.foundation.machine.transact
import net.minecraft.core.NonNullList
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.world.item.crafting.Recipe
import net.neoforged.neoforge.fluids.SimpleFluidContent
import net.neoforged.neoforge.transfer.access.ItemAccess
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler
import net.neoforged.neoforge.transfer.item.ItemUtil

object RecipeGameTests {
    @GameTest
    @JvmStatic
    fun oxygenMaskMakesAstroWolfGearUsableInSurvival(helper: GameTestHelper) {
        val player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL)
        val wolf = helper.spawn(net.minecraft.world.entity.EntityTypes.WOLF, 2, 2, 2)
        wolf.tame(player)
        wolf.health = 6f
        wolf.isOrderedToSit = true
        val mask = ItemStack(BuiltInRegistries.ITEM.getValue(Foundation.id("oxygen_mask")), 2)
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, mask)
        val event = net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract(player, net.minecraft.world.InteractionHand.MAIN_HAND, wolf, wolf.position())
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(event)
        val pet = helper.getEntities(host.bisquit.foundation.creature.CreatureFeature.astroWolf.get(), net.minecraft.core.BlockPos(2, 2, 2), 2.0).single()
        helper.assertTrue(event.isCanceled && wolf.isRemoved, "The mask must replace the tamed wolf")
        helper.assertTrue(pet.ownerReference?.uuid == player.uuid && pet.isTame && pet.isOrderedToSit && pet.health == 6f && pet.maxHealth == 30f,
            "Conversion must preserve the owner, sitting state and health, with the legacy conversion maximum")
        helper.assertTrue(mask.count == 2, "The legacy conversion does not consume the mask")
        helper.assertTrue(pet.gear.canPlaceItem(1, ItemStack(BuiltInRegistries.ITEM.getValue(Foundation.id("wolf_thermal_suit")))),
            "The converted wolf must accept the survival-crafted suit")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun everyLoadedRecipeHasResolvableIngredients(helper: GameTestHelper) {
        val broken = helper.level.recipeAccess().recipes.filter { holder ->
            holder.id().identifier().namespace == Foundation.ID && incomplete(holder.value())
        }.map { it.id().identifier() }
        helper.assertTrue(broken.isEmpty(), "Recipes with unresolved item ingredients or empty tags: $broken")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun liquidOxygenRefillRetainsTheLegacyRemainder(helper: GameTestHelper) {
        val recipe = helper.level.recipeAccess().byKey(key("oxygen_refill")).orElseThrow().value() as OxygenRefillRecipe
        fun stack(id: String) = ItemStack(BuiltInRegistries.ITEM.getValue(Foundation.id(id)))
        fun check(amount: Int, damage: Int, resultDamage: Int, remainder: Int) {
            val slot = ItemStacksResourceHandler(NonNullList.of(ItemStack.EMPTY, stack("liquid_oxygen_canister")))
            val handler = CanisterItem.Handler(ItemAccess.forHandlerIndexStrict(slot, 0))
            transact { handler.extract(0, handler.getResource(0), 1000 - amount, it) }
            val supply = ItemUtil.getStack(slot, 0)
            val tank = stack("heavy_oxygen_tank").apply { damageValue = damage }
            val input = CraftingInput.of(2, 1, listOf(supply, tank))
            helper.assertTrue(recipe.matches(input, helper.level), "LOX and a depleted tank must match")
            val result = recipe.assemble(input)
            helper.assertTrue(result.`is`(tank.item) && result.damageValue == resultDamage && tank.damageValue == damage,
                "Refill must copy and fill the tank with legacy rounding")
            val left = recipe.getRemainingItems(input)[0]
            helper.assertTrue(left.getOrDefault(CanisterItem.CONTENTS, SimpleFluidContent.EMPTY).amount == remainder,
                "Refill must return $remainder mB of LOX")
            if (remainder == 0) helper.assertTrue(left.`is`(BuiltInRegistries.ITEM.getValue(Foundation.id("oil_canister"))),
                "Exhausted LOX must return an empty canister")
            helper.assertTrue(supply.getOrDefault(CanisterItem.CONTENTS, SimpleFluidContent.EMPTY).amount == amount, "Recipe preview must not consume LOX")
        }
        check(1000, 2700, 0, 750)
        check(250, 2700, 0, 0)
        check(100, 2700, 1620, 0)
        check(1000, 1, 0, 1000)
        val infinite = stack("infinite_oxygen")
        val input = CraftingInput.of(2, 1, listOf(infinite, stack("heavy_oxygen_tank").apply { damageValue = 2700 }))
        helper.assertTrue(recipe.matches(input, helper.level) && recipe.assemble(input).damageValue == 0,
            "Infinite oxygen also refills a tank")
        helper.assertTrue(ItemStack.matches(recipe.getRemainingItems(input)[0], infinite), "Infinite oxygen must be returned unchanged")
        val full = CraftingInput.of(2, 1, listOf(infinite, stack("heavy_oxygen_tank")))
        helper.assertFalse(recipe.matches(full, helper.level), "A full tank must not match")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun everyConvertedRecipeLoads(helper: GameTestHelper) {
        val manager = helper.level.recipeAccess()
        val missing = convertedRecipeIds.filter { manager.byKey(key(it)).isEmpty }
        helper.assertTrue(missing.isEmpty(), "Converted recipes missing from the server recipe manager: $missing")
        val incomplete = convertedRecipeIds.filter { incomplete(manager.byKey(key(it)).orElseThrow().value()) }
        helper.assertTrue(incomplete.isEmpty(), "Converted recipes with empty ingredients or tags: $incomplete")
        helper.succeed()
    }

    private fun key(id: String): ResourceKey<Recipe<*>> = ResourceKey.create(Registries.RECIPE, Foundation.id(id))

    /** Whether [recipe] lists an ingredient that no item matches, such as an empty tag. */
    private fun incomplete(recipe: Recipe<*>) = when (recipe) {
        is MachineRecipe<*> -> recipe.ingredients.any { it.isEmpty }
        else -> !recipe.isSpecial && recipe.placementInfo().isImpossibleToPlace
    }
}
