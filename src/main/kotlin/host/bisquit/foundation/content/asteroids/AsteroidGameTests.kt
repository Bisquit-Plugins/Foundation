package host.bisquit.foundation.content.asteroids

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
object AsteroidGameTests {
    @GameTest(template = "empty")
    @JvmStatic
    fun ilmeniteDropsBothShardsAndSilkTouchPreservesOre(helper: GameTestHelper) {
        val ore = AsteroidContent.ASTEROID_ILMENITE_ORE.get()
        val pickaxe = ItemStack(Items.DIAMOND_PICKAXE)
        val position = helper.absolutePos(BlockPos.ZERO)
        val drops = Block.getDrops(ore.defaultBlockState(), helper.level, position, null, null, pickaxe)
        helper.assertTrue(drops.size == 2 && drops.sumOf { it.count } == 2 &&
            drops.any { it.`is`(AsteroidContent.IRON_SHARD.get()) } &&
            drops.any { it.`is`(AsteroidContent.TITANIUM_SHARD.get()) }, "Ilmenite must drop one shard of each metal")

        val enchantments = helper.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
        pickaxe.enchant(enchantments.getOrThrow(Enchantments.FORTUNE), 5)
        val fortunate = Block.getDrops(ore.defaultBlockState(), helper.level, position, null, null, pickaxe)
        helper.assertTrue(fortunate.size == 2 && fortunate.all { it.count == 2 }, "Fortune V must yield two of each shard")

        val silkPickaxe = ItemStack(Items.DIAMOND_PICKAXE)
        silkPickaxe.enchant(enchantments.getOrThrow(Enchantments.SILK_TOUCH), 1)
        val preserved = Block.getDrops(ore.defaultBlockState(), helper.level, position, null, null, silkPickaxe)
        helper.assertTrue(preserved.size == 1 && preserved.single().`is`(ore.asItem()), "Silk Touch must preserve ilmenite")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun assembledMinerBaseDropsEightComponents(helper: GameTestHelper) {
        val drops = Block.getDrops(AsteroidContent.MINER_BASE_FULL.get().defaultBlockState(), helper.level,
            helper.absolutePos(BlockPos.ZERO), null, null, ItemStack(Items.DIAMOND_PICKAXE))
        helper.assertTrue(drops.size == 1 && drops.single().`is`(AsteroidContent.MINER_BASE.asItem()) && drops.single().count == 8,
            "An assembled miner base must return eight base blocks")
        helper.succeed()
    }
}
