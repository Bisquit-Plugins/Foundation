package host.bisquit.foundation.content.venus

import host.bisquit.foundation.Foundation
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.Registries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.block.Block
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object VenusGameTests {
    @GameTest(template = "empty")
    @JvmStatic
    fun webStringsRequireShears(helper: GameTestHelper) {
        listOf(VenusContent.VENUS_WEB_STRING, VenusContent.VENUS_GLOWING_WEB_STRING).forEach { entry ->
            val state = entry.get().defaultBlockState()
            val position = helper.absolutePos(BlockPos.ZERO)
            helper.assertTrue(Block.getDrops(state, helper.level, position, null, null, ItemStack(Items.DIAMOND_SWORD)).isEmpty(),
                "Web strings must not drop when cut with a sword")
            val sheared = Block.getDrops(state, helper.level, position, null, null, ItemStack(Items.SHEARS))
            helper.assertTrue(sheared.size == 1 && sheared.single().`is`(entry.asItem()), "Shears must preserve the web variant")
        }
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun fortuneDoesNotMultiplyQuartzOrSolarDust(helper: GameTestHelper) {
        val pickaxe = ItemStack(Items.DIAMOND_PICKAXE)
        pickaxe.enchant(helper.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE), 5)
        listOf(VenusContent.VENUS_QUARTZ_ORE to Items.QUARTZ, VenusContent.VENUS_SOLAR_ORE to VenusContent.SOLAR_DUST.asItem()).forEach { (ore, item) ->
            val drops = Block.getDrops(ore.get().defaultBlockState(), helper.level, helper.absolutePos(BlockPos.ZERO), null, null, pickaxe)
            helper.assertTrue(drops.size == 1 && drops.single().count == 1 && drops.single().`is`(item),
                "Quartz and solar ore must each drop one mineral regardless of Fortune")
        }
        helper.succeed()
    }
}
