package host.bisquit.space.content.core.blocks

import host.bisquit.space.BisquitSpace
import host.bisquit.space.core.test.CoreGameTests
import net.minecraft.core.BlockPos
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.level.block.PipeBlock
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate

@GameTestHolder(BisquitSpace.ID)
@PrefixGameTestTemplate(false)
object CoreBlockTests {
    @GameTest(template = CoreGameTests.EMPTY)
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

    @GameTest(template = CoreGameTests.EMPTY)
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
