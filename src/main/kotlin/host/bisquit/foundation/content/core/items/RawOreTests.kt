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
    fun metalOresDropTheirOwnRawItemAndSmeltIntoTheirIngot(helper: GameTestHelper) {
        val position = helper.absolutePos(BlockPos.ZERO)
        val pickaxe = ItemStack(Items.NETHERITE_PICKAXE)
        val silkPickaxe = ItemStack(Items.NETHERITE_PICKAXE).also {
            it.enchant(helper.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1)
        }
        for (oreId in RawOres.ORES.keys) {
            val ore = BuiltInRegistries.BLOCK.get(Foundation.id(oreId))
            val raw = BuiltInRegistries.ITEM.get(Foundation.id(rawOreId(oreId)))
            val drops = Block.getDrops(ore.defaultBlockState(), helper.level, position, null, null, pickaxe)
            helper.assertTrue(drops.size == 1 && drops.single().`is`(raw), "$oreId must drop ${rawOreId(oreId)}, dropped $drops")
            val preserved = Block.getDrops(ore.defaultBlockState(), helper.level, position, null, null, silkPickaxe)
            helper.assertTrue(preserved.singleOrNull()?.`is`(ore.asItem()) == true, "Silk Touch must keep $oreId")

            val oreIngot = smelt(helper, RecipeType.SMELTING, ItemStack(ore))
            for (type in listOf(RecipeType.SMELTING, RecipeType.BLASTING)) {
                val ingot = smelt(helper, type, ItemStack(raw))
                helper.assertTrue(!ingot.isEmpty && ingot.item == oreIngot.item, "${rawOreId(oreId)} must cook into the ore's ingot")
            }
        }
        helper.succeed()
    }

    private fun <T : AbstractCookingRecipe> smelt(helper: GameTestHelper, type: RecipeType<T>, stack: ItemStack) =
        helper.level.recipeManager.getRecipeFor(type, SingleRecipeInput(stack), helper.level)
            .map { it.value().getResultItem(helper.level.registryAccess()) }.orElse(ItemStack.EMPTY)
}
