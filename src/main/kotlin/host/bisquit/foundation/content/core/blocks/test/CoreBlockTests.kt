package host.bisquit.foundation.content.core.blocks.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.core.blocks.CoreBlocks
import host.bisquit.foundation.content.core.blocks.CoreMachines
import host.bisquit.foundation.content.core.blocks.FluidTankBlock
import host.bisquit.foundation.content.core.blocks.MoonBlocks
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.core.test.GameTest
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtOps
import net.minecraft.nbt.NbtUtils
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.PipeBlock
import net.minecraft.world.level.storage.loot.LootParams
import net.minecraft.world.level.storage.loot.parameters.LootContextParams
import net.minecraft.world.phys.Vec3

object CoreBlockTests {
    @GameTest
    @JvmStatic
    fun oldCopperOreLoadsAsVanillaCopper(helper: GameTestHelper) {
        val oldId = Foundation.id("copper_ore")
        helper.assertTrue(oldId !in BuiltInRegistries.BLOCK.keySet(), "Duplicate copper block must not remain registered")
        helper.assertTrue(oldId !in BuiltInRegistries.ITEM.keySet(), "Duplicate copper item must not remain registered")
        val blockTag = CompoundTag().also { it.putString("id", oldId.toString()) }
        val state = NbtUtils.readBlockState(BuiltInRegistries.BLOCK, blockTag)
        helper.assertTrue(state.`is`(Blocks.COPPER_ORE), "Saved copper blocks must load as vanilla copper")
        val itemTag = CompoundTag().also { it.putString("id", oldId.toString()); it.putInt("count", 3) }
        val stack = ItemStack.OPTIONAL_CODEC.parse(helper.level.registryAccess().createSerializationContext(NbtOps.INSTANCE), itemTag).getOrThrow()
        helper.assertTrue(stack.`is`(Items.COPPER_ORE) && stack.count == 3, "Saved copper stacks must retain their count")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun oreCountsRespectTheirIndividualFortuneRules(helper: GameTestHelper) {
        var tool = ItemStack(Items.DIAMOND_PICKAXE)
        val enchantments = helper.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
        tool.enchant(enchantments.getOrThrow(Enchantments.FORTUNE), 5)
        fun drops(block: Block) = block.defaultBlockState().getDrops(
            LootParams.Builder(helper.level)
                .withParameter(LootContextParams.TOOL, tool)
                .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                .withParameter(LootContextParams.BLOCK_STATE, block.defaultBlockState()),
        )
        repeat(32) {
            helper.assertTrue(drops(MoonBlocks.MOON_CHEESE_ORE.get()).single().count == 2, "Cheese Fortune grants at most one extra curd")
            helper.assertTrue(drops(MoonBlocks.MOON_SAPPHIRE_ORE.get()).single().count == 1, "Fortune does not multiply lunar sapphire")
            helper.assertTrue(drops(CoreBlocks.FALLEN_METEOR.get()).single().count in 1..2, "Fortune does not multiply meteor drops")
        }
        tool = ItemStack(Items.DIAMOND_PICKAXE).also { it.enchant(enchantments.getOrThrow(Enchantments.SILK_TOUCH), 1) }
        for (block in listOf(MoonBlocks.MOON_CHEESE_ORE.get(), MoonBlocks.MOON_SAPPHIRE_ORE.get(), CoreBlocks.FALLEN_METEOR.get())) {
            helper.assertTrue(drops(block).single().`is`(block.asItem()), "Silk Touch must preserve the block")
        }
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun conduitsJoinOnlyTheirOwnNetwork(helper: GameTestHelper) {
        val wire = BlockPos(0, 1, 0)
        helper.setBlock(wire, CoreMachines.ALUMINUM_WIRE.get())
        helper.setBlock(wire.east(), CoreMachines.HEAVY_ALUMINUM_WIRE.get())
        helper.setBlock(wire.west(), CoreMachines.FLUID_PIPE.get())
        val state = helper.getBlockState(wire)
        helper.assertTrue(state.getValue(PipeBlock.EAST), "wire should join the heavy wire next to it")
        helper.assertFalse(state.getValue(PipeBlock.WEST), "wire should not join a fluid pipe")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun stackedFluidTanksJoin(helper: GameTestHelper) {
        val bottom = BlockPos(0, 1, 0)
        helper.setBlock(bottom, CoreMachines.FLUID_TANK.get())
        helper.setBlock(bottom.above(), CoreMachines.FLUID_TANK.get())
        helper.assertTrue(helper.getBlockState(bottom).getValue(FluidTankBlock.UP), "bottom tank should join the tank above")
        helper.assertFalse(helper.getBlockState(bottom).getValue(FluidTankBlock.DOWN), "bottom tank has nothing below")
        helper.succeed()
    }
}
