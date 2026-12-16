package host.bisquit.foundation.content.gs.solar.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.core.items.CoreItems
import host.bisquit.foundation.content.gs.solar.EnceladusContent
import host.bisquit.foundation.content.gs.solar.EuropaContent
import host.bisquit.foundation.content.gs.solar.HaumeaContent
import host.bisquit.foundation.content.gs.solar.MarsContent
import host.bisquit.foundation.content.gs.solar.TitanContent
import host.bisquit.foundation.core.test.GameTest
import net.minecraft.core.registries.Registries
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.storage.loot.LootParams
import net.minecraft.world.level.storage.loot.parameters.LootContextParams
import net.minecraft.world.phys.Vec3

object SolarGameTests {
    @GameTest
    @JvmStatic
    fun oreBonusesAndSilkTouch(helper: GameTestHelper) {
        var tool = ItemStack(Items.DIAMOND_PICKAXE)
        val enchantments = helper.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
        fun drops(block: Block) = block.defaultBlockState().getDrops(
            LootParams.Builder(helper.level)
                .withParameter(LootContextParams.TOOL, tool)
                .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                .withParameter(LootContextParams.BLOCK_STATE, block.defaultBlockState()),
        )

        helper.assertTrue(drops(MarsContent.MARS_REDSTONE_ORE.get()).single().count == 5, "Mars redstone must drop five dust")
        for (block in listOf(MarsContent.MARS_SILICON_ORE.get(), EuropaContent.EUROPA_SILICON_ORE.get())) {
            helper.assertTrue(drops(block).single().`is`(CoreItems.RAW_SILICON.get()), "Silicon ores must drop the registered raw silicon item")
        }
        repeat(32) {
            helper.assertTrue(drops(EnceladusContent.ENCELADUS_COAL_ORE.get()).single().count in 5..6, "Enceladus coal must drop five or six")
        }
        tool.enchant(enchantments.getOrThrow(Enchantments.FORTUNE), 3)
        repeat(32) {
            helper.assertTrue(drops(MarsContent.MARS_REDSTONE_ORE.get()).single().count in 5..8,
                "Fortune must multiply the base drop before adding the fixed bonus")
            helper.assertTrue(drops(TitanContent.TITAN_LAPIS_ORE.get()).single().count in setOf(11, 20, 29, 38),
                "Titan lapis Fortune must retain its fixed bonus")
            helper.assertTrue(drops(EnceladusContent.ENCELADUS_COAL_ORE.get()).single().count in 5..6, "Fortune must not multiply Enceladus coal")
        }
        val silkTool = ItemStack(Items.DIAMOND_PICKAXE)
        silkTool.enchant(enchantments.getOrThrow(Enchantments.SILK_TOUCH), 1)
        tool = silkTool
        helper.assertTrue(drops(MarsContent.MARS_REDSTONE_ORE.get()).single().`is`(MarsContent.MARS_REDSTONE_ORE.asItem()), "Silk Touch must preserve the ore")
        helper.assertTrue(drops(HaumeaContent.HAUMEA_STONE.get()).single().`is`(HaumeaContent.HAUMEA_STONE.asItem()), "Silk Touch must preserve Haumea stone")
        helper.succeed()
    }
}
