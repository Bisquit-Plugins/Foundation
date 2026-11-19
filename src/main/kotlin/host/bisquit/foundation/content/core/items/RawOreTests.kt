package host.bisquit.foundation.content.core.items

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.test.CoreGameTests
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.crafting.AbstractCookingRecipe
import net.minecraft.world.item.crafting.RecipeType
import net.minecraft.world.item.crafting.SingleRecipeInput
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.block.Block
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object RawOreTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun metalOresDropTheSharedRawItem(helper: GameTestHelper) {
        val position = helper.absolutePos(BlockPos.ZERO)
        val pickaxe = ItemStack(Items.NETHERITE_PICKAXE)
        val silkPickaxe = ItemStack(Items.NETHERITE_PICKAXE).also {
            it.enchant(helper.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1)
        }
        val expected = mapOf(
            "tin_ore" to "foundation:raw_tin", "deepslate_tin_ore" to "foundation:raw_tin", "deepslate_aluminum_ore" to "foundation:raw_aluminum", "mars_tin_ore" to "foundation:raw_tin", "barnarda_c1_tin_ore" to "foundation:raw_tin",
            "mars_iron_ore" to "minecraft:raw_iron", "proxima_b_gold_ore" to "minecraft:raw_gold",
            "venus_copper_ore" to "minecraft:raw_copper", "venus_galena_ore" to "foundation:raw_lead",
            "mercury_magnesium_ore" to "foundation:raw_magnesium", "miranda_cobalt_ore" to "foundation:raw_cobalt",
            "callisto_cobalt_ore" to "foundation:raw_cobalt",
        )
        for ((oreId, rawId) in expected) {
            val ore = BuiltInRegistries.BLOCK.get(Foundation.id(oreId))
            val drops = Block.getDrops(ore.defaultBlockState(), helper.level, position, null, null, pickaxe)
            helper.assertTrue(drops.singleOrNull()?.item?.let(BuiltInRegistries.ITEM::getKey).toString() == rawId,
                "$oreId must drop $rawId, dropped $drops")
            val preserved = Block.getDrops(ore.defaultBlockState(), helper.level, position, null, null, silkPickaxe)
            helper.assertTrue(preserved.singleOrNull()?.`is`(ore.asItem()) == true, "Silk Touch must keep $oreId")
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun rawMetalsCookIntoTheirOresIngot(helper: GameTestHelper) {
        val ores = mapOf("tin" to "tin_ore", "aluminum" to "aluminum_ore", "cobalt" to "cobalt_ore", "nickel" to "nickel_ore",
            "magnesium" to "mercury_magnesium_ore", "lead" to "venus_galena_ore")
        for (metal in RawOres.METALS) {
            val ingot = smelt(helper, RecipeType.SMELTING, ItemStack(BuiltInRegistries.ITEM.get(Foundation.id(ores.getValue(metal)))))
            for (type in listOf(RecipeType.SMELTING, RecipeType.BLASTING)) {
                val result = smelt(helper, type, ItemStack(BuiltInRegistries.ITEM.get(Foundation.id("raw_$metal"))))
                helper.assertTrue(!result.isEmpty && result.item == ingot.item, "raw_$metal must cook into ${ingot.item}")
            }
        }
        helper.succeed()
    }

    private fun <T : AbstractCookingRecipe> smelt(helper: GameTestHelper, type: RecipeType<T>, stack: ItemStack) =
        helper.level.recipeManager.getRecipeFor(type, SingleRecipeInput(stack), helper.level)
            .map { it.value().getResultItem(helper.level.registryAccess()) }.orElse(ItemStack.EMPTY)
}
