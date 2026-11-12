package host.bisquit.foundation.content.mars

import host.bisquit.foundation.Foundation
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.Registries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.ItemLike
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object MarsGameTests {
    @GameTest(template = "empty")
    @JvmStatic
    fun vineLightFollowsLengthInLightingChunk(helper: GameTestHelper) {
        val vine = MarsBlocks.CAVERNOUS_VINE.get()
        val pos = BlockPos(8, 8, 8)
        helper.setBlock(pos.above(), Blocks.STONE)
        helper.setBlock(pos, vine)
        val absolute = helper.absolutePos(pos)
        val chunk = requireNotNull(helper.level.chunkSource.getChunkForLighting(absolute.x shr 4, absolute.z shr 4))
        fun emission() = vine.defaultBlockState().getLightEmission(helper.level, absolute)
        helper.assertTrue(emission() == 15, "A one-block vine must emit 15")
        helper.setBlock(pos.below(), vine)
        helper.assertTrue(emission() == 11, "Extending a vine must change its light immediately")
        helper.assertTrue(emission() == vine.defaultBlockState().getLightEmission(chunk, absolute), "Lighting and level reads must agree")
        helper.setBlock(pos.below(), Blocks.AIR)
        helper.assertTrue(emission() == 15, "Removing the bottom must restore the light")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun silkTouchAndDeshFortune(helper: GameTestHelper) {
        val enchantments = helper.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
        val pick = ItemStack(MarsItems.DESH_PICKAXE.get())
        val silk = pick.copy().apply { enchant(enchantments.getOrThrow(Enchantments.SILK_TOUCH), 1) }
        val fortune = pick.copy().apply { enchant(enchantments.getOrThrow(Enchantments.FORTUNE), 20) }
        fun drops(block: Block, tool: ItemStack) = Block.getDrops(block.defaultBlockState(), helper.level, BlockPos.ZERO, null, null, tool)

        val stone = MarsTerrain.STONE.get()
        val ore = MarsTerrain.DESH_ORE.get()
        fun assertDrop(block: Block, tool: ItemStack, item: ItemLike, count: Int) {
            val loot = drops(block, tool)
            helper.assertTrue(loot.size == 1 && loot.single().`is`(item.asItem()) && loot.single().count == count, "Unexpected drops for $block: $loot")
        }
        assertDrop(stone, pick, MarsTerrain.COBBLESTONE, 1)
        assertDrop(stone, silk, MarsTerrain.STONE, 1)
        assertDrop(stone, fortune, MarsTerrain.COBBLESTONE, 1)
        assertDrop(ore, pick, MarsItems.RAW_DESH, 1)
        assertDrop(ore, silk, MarsTerrain.DESH_ORE, 1)
        repeat(16) { assertDrop(ore, fortune, MarsItems.RAW_DESH, 2) }
        repeat(16) {
            helper.assertTrue(ore.getExpDrop(ore.defaultBlockState(), helper.level, BlockPos.ZERO, null, null, pick) in 2..5, "Desh experience must be 2..5")
        }
        helper.succeed()
    }
}
