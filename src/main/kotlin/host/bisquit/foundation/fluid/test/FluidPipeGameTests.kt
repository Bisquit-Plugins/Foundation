package host.bisquit.foundation.fluid.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.fluid.CanisterItem
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.fluid.pipe.FluidNetwork
import host.bisquit.foundation.fluid.pipe.FluidPipeBlock
import host.bisquit.foundation.fluid.pipe.FluidPipeBlockEntity
import host.bisquit.foundation.fluid.pipe.PipeColor
import host.bisquit.foundation.fluid.tank.FluidTankBlockEntity
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.InteractionHand
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.PipeBlock
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate
import kotlin.math.abs

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object FluidPipeGameTests {
    @GameTest(template = "empty")
    @JvmStatic
    fun pipeCachesFollowFillsAndReplacedEndpoints(helper: GameTestHelper) {
        place(helper, 1, "fluid_pipe")
        place(helper, 2, "fluid_tank")
        val pipe = pipe(helper, 1)
        val old = tank(helper, 2)
        helper.assertTrue(pipe.network.contents.isEmpty, "The initial aggregate must be empty")
        pipe.handler.fill(fuel(100), FluidAction.EXECUTE)
        helper.assertTrue(pipe.network.contents.amount == 100, "Filling must refresh the aggregate")
        pipe.network.contents.shrink(100)
        helper.assertTrue(pipe.network.contents.amount == 100, "Readers must not mutate the cached aggregate")
        var replacement: FluidTankBlockEntity? = null
        helper.startSequence()
            .thenExecuteAfter(3) {
                helper.assertTrue(old.contents.amount == 100 && pipe.network.contents.isEmpty, "Distribution must update the aggregate")
                helper.setBlock(BlockPos(2, 0, 0), Blocks.AIR)
                place(helper, 2, "fluid_tank")
                replacement = tank(helper, 2)
                pipe.handler.fill(fuel(100), FluidAction.EXECUTE)
            }
            .thenExecuteAfter(3) {
                helper.assertTrue(replacement?.contents?.amount == 100, "The replacement endpoint must receive the next fill")
                helper.assertTrue(old.contents.amount == 100, "The removed endpoint must stop receiving fluid")
            }
            .thenSucceed()
    }

    private fun place(helper: GameTestHelper, x: Int, id: String, y: Int = 0) {
        helper.setBlock(BlockPos(x, y, 0), BuiltInRegistries.BLOCK.get(Foundation.id(id)))
    }

    private fun pipe(helper: GameTestHelper, x: Int) = requireNotNull(helper.level.getBlockEntity(helper.absolutePos(BlockPos(x, 0,
        0))) as? FluidPipeBlockEntity)
    private fun tank(helper: GameTestHelper, x: Int, y: Int = 0) = requireNotNull(helper.level.getBlockEntity(helper.absolutePos(BlockPos(x, y,
        0))) as? FluidTankBlockEntity)
    private fun fuel(amount: Int) = FluidStack(SpaceFluids.FUEL.source.get(), amount)

    @GameTest(template = "empty", timeoutTicks = 100)
    @JvmStatic
    fun tanksTransferThroughThreePipesAndConserveFluid(helper: GameTestHelper) {
        place(helper, 0, "fluid_tank")
        place(helper, 1, "pull_fluid_pipe")
        place(helper, 2, "fluid_pipe")
        place(helper, 3, "sealable_fluid_pipe")
        place(helper, 4, "fluid_tank")
        tank(helper, 0).fill(fuel(3000), FluidAction.EXECUTE)
        helper.runAfterDelay(50) {
            val total = tank(helper, 0).contents.amount + tank(helper, 4).contents.amount + (1..3).sumOf { pipe(helper, it).buffer.amount }
            helper.assertTrue(total == 3000, "Transfer must conserve all 3000 mB")
            helper.assertTrue(tank(helper, 4).contents.amount == 3000, "Destination must receive all fluid through normal and enclosed pipes")
            helper.succeed()
        }
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun mergingAndSplittingFullNetworksConservesFluid(helper: GameTestHelper) {
        listOf(0, 1, 3, 4).forEach { place(helper, it, "fluid_pipe") }
        helper.assertTrue(pipe(helper, 0).handler.fill(fuel(401), FluidAction.SIMULATE) == 400, "Two pipes must hold 400 mB")
        helper.assertTrue(pipe(helper, 0).network.contents.isEmpty, "Simulation must not fill pipes")
        pipe(helper, 0).handler.fill(fuel(400), FluidAction.EXECUTE)
        pipe(helper, 4).handler.fill(fuel(400), FluidAction.EXECUTE)
        place(helper, 2, "fluid_pipe")
        helper.assertTrue(pipe(helper, 0).network === pipe(helper, 4).network, "Joining pipe must merge both networks")
        helper.assertTrue(pipe(helper, 2).handler.fill(fuel(200), FluidAction.EXECUTE) == 200, "Merged capacity must include joining pipe")
        helper.setBlock(BlockPos(2, 0, 0), Blocks.AIR)
        helper.assertTrue(pipe(helper, 0).network !== pipe(helper, 4).network, "Breaking joining pipe must split network")
        helper.assertTrue(listOf(0, 1, 3, 4).sumOf { pipe(helper, it).buffer.amount } == 800, "Rebuilt networks must clamp to their reduced capacity")
        helper.assertTrue(pipe(helper, 0).handler.fill(fuel(1), FluidAction.EXECUTE) == 0, "Overfull split must refuse additional fluid")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun differentColorsDisconnectAndUncoloredBridgesBoth(helper: GameTestHelper) {
        val block = BuiltInRegistries.BLOCK.get(Foundation.id("fluid_pipe"))
        helper.setBlock(BlockPos.ZERO, block.defaultBlockState().setValue(FluidPipeBlock.COLOR, PipeColor.RED))
        helper.setBlock(BlockPos(1, 0, 0), block.defaultBlockState().setValue(FluidPipeBlock.COLOR, PipeColor.BLUE))
        helper.assertTrue(!pipe(helper, 0).connects(Direction.EAST), "Red must not connect directly to blue")
        helper.assertTrue(pipe(helper, 0).network !== pipe(helper, 1).network, "Different colors must have separate networks")
        helper.setBlock(BlockPos(2, 0, 0), block.defaultBlockState().setValue(FluidPipeBlock.COLOR, PipeColor.BLUE))
        helper.setBlock(BlockPos(1, 0, 0), block.defaultBlockState())
        helper.assertTrue(pipe(helper, 1).connects(Direction.WEST) && pipe(helper, 1).connects(Direction.EAST), "Uncolored must connect to both colors")
        helper.assertTrue(pipe(helper, 0).network === pipe(helper, 2).network, "Uncolored bridge must join colored networks")
        val pos = helper.absolutePos(BlockPos(1, 0, 0))
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        val dye = ItemStack(Items.RED_DYE, 2)
        player.setItemInHand(InteractionHand.MAIN_HAND, dye)
        helper.level.getBlockState(pos).useItemOn(dye, helper.level, player, InteractionHand.MAIN_HAND, BlockHitResult(Vec3.atCenterOf(pos), Direction.UP,
            pos, false))
        helper.assertTrue(pipe(helper, 1).color == PipeColor.RED && dye.count == 1, "Dyeing must set color and consume one dye")
        helper.assertTrue(!pipe(helper, 1).blockState.getValue(PipeBlock.EAST), "Dyeing must remove incompatible visual connection")
        helper.assertTrue(pipe(helper, 0).network !== pipe(helper, 2).network, "Dyeing must split network immediately")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun pullPipeDrawsOneHundredFromPassiveTank(helper: GameTestHelper) {
        place(helper, 0, "fluid_tank")
        place(helper, 1, "fluid_pipe")
        tank(helper, 0).fill(fuel(500), FluidAction.EXECUTE)
        pipe(helper, 1).tick()
        helper.assertTrue(tank(helper, 0).contents.amount == 500 && pipe(helper, 1).buffer.isEmpty, "Normal pipe must wait for a push")
        place(helper, 1, "pull_fluid_pipe")
        val capability = helper.level.getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(BlockPos(1, 0, 0)), Direction.WEST)
        helper.assertTrue(capability != null, "Connected pipe side must expose a fluid handler")
        pipe(helper, 1).tick()
        helper.assertTrue(tank(helper, 0).contents.amount == 400 && pipe(helper, 1).buffer.amount == 100,
            "Pull rate must be 100 mB per tick without feeding source back")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun stackedTanksSettleAllFluidsDownAndDrainTheBottom(helper: GameTestHelper) {
        place(helper, 0, "fluid_tank")
        place(helper, 0, "fluid_tank", 1)
        val lower = tank(helper, 0)
        val upper = tank(helper, 0, 1)
        helper.assertTrue(upper.fill(fuel(17000), FluidAction.SIMULATE) == 17000 && lower.contents.isEmpty, "Stack simulation must not mutate contents")
        helper.assertTrue(upper.fill(fuel(17000), FluidAction.EXECUTE) == 17000, "Stack must accept 17000 mB from upper side")
        helper.assertTrue(lower.contents.amount == 16000 && upper.contents.amount == 1000, "Liquid must settle in bottom tank first")
        helper.assertTrue(lower.drain(32000, FluidAction.EXECUTE).amount == 16000, "A drain request must draw only from the bottom tank")
        upper.tick()
        helper.assertTrue(upper.drain(32000, FluidAction.EXECUTE).amount == 1000, "Remaining fluid settles down before the next drain")
        upper.fill(FluidStack(SpaceFluids.HYDROGEN.source.get(), 17000), FluidAction.EXECUTE)
        helper.assertTrue(lower.contents.amount == 16000 && upper.contents.amount == 1000, "Legacy tanks fill gases from the bottom too")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun fuelNetworkRefusesOilAndRebuildsSavedShares(helper: GameTestHelper) {
        (0..2).forEach { place(helper, it, "fluid_pipe") }
        pipe(helper, 0).handler.fill(fuel(511), FluidAction.EXECUTE)
        helper.assertTrue(pipe(helper, 2).handler.fill(FluidStack(SpaceFluids.OIL.source.get(), 1), FluidAction.EXECUTE) == 0, "Fuel network must reject oil")
        val registries = helper.level.registryAccess()
        val saved = (0..2).map { pipe(helper, it).saveWithoutMetadata(registries) }
        (0..2).forEach { index ->
            val pos = helper.absolutePos(BlockPos(index, 0, 0))
            val state = helper.level.getBlockState(pos)
            helper.level.removeBlockEntity(pos)
            val restored = FluidPipeBlockEntity(pos, state)
            restored.loadWithComponents(saved[index], registries)
            helper.level.setBlockEntity(restored)
        }
        helper.assertTrue(pipe(helper, 2).network.contents.amount == 511, "Network must rebuild exactly from serialized pipe shares")
        helper.assertTrue(pipe(helper, 0).handler.drain(100, FluidAction.EXECUTE).isEmpty, "Pipes only receive fluid through their capability")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun wrenchAndLastPipeDropKeepTheBuffer(helper: GameTestHelper) {
        place(helper, 0, "fluid_pipe")
        pipe(helper, 0).handler.fill(fuel(137), FluidAction.EXECUTE)
        val pos = helper.absolutePos(BlockPos.ZERO)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        val wrench = ItemStack(BuiltInRegistries.ITEM.get(Foundation.id("standard_wrench")))
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench)
        val state = helper.level.getBlockState(pos)
        repeat(10) { pipe(helper, 0).tick() }
        state.useItemOn(wrench, helper.level, player, InteractionHand.MAIN_HAND, BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false))
        helper.assertTrue(pipe(helper, 0).pull && pipe(helper, 0).buffer.amount == 137, "Wrench must change mode without losing fluid")
        val removed = pipe(helper, 0)
        val pullState = removed.blockState
        helper.setBlock(BlockPos.ZERO, Blocks.AIR)
        val drops = Block.getDrops(pullState, helper.level, pos, removed)
        val data = requireNotNull(drops.single().get(DataComponents.BLOCK_ENTITY_DATA)).copyTag()
        place(helper, 0, "fluid_pipe")
        pipe(helper, 0).loadWithComponents(data, helper.level.registryAccess())
        helper.assertTrue(pipe(helper, 0).buffer.amount == 137, "Last pipe's dropped item must carry its saved fluid")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun mergingUnlikeFluidsKeepsTheLargerBuffer(helper: GameTestHelper) {
        place(helper, 0, "fluid_pipe")
        place(helper, 2, "fluid_pipe")
        pipe(helper, 0).handler.fill(fuel(200), FluidAction.EXECUTE)
        pipe(helper, 2).handler.fill(FluidStack(SpaceFluids.OIL.source.get(), 100), FluidAction.EXECUTE)
        place(helper, 1, "fluid_pipe")
        helper.assertTrue(pipe(helper, 0).network === pipe(helper, 2).network, "Connected pipes must form one network even when their buffers differ")
        helper.assertTrue((0..2).sumOf { pipe(helper, it).buffer.amount } == 200, "Legacy merge keeps only the larger incompatible buffer")
        helper.assertTrue(pipe(helper, 0).network.contents.fluid === SpaceFluids.FUEL.source.get(), "Fuel network must retain fuel")
        helper.assertTrue(pipe(helper, 2).network.contents.fluid === SpaceFluids.FUEL.source.get(), "Merged network must use the larger buffer's fluid")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun networkSplitsCannotRepeatPullInTheSameTick(helper: GameTestHelper) {
        place(helper, 0, "fluid_tank")
        place(helper, 1, "pull_fluid_pipe")
        place(helper, 2, "fluid_pipe")
        tank(helper, 0).fill(fuel(1000), FluidAction.EXECUTE)
        pipe(helper, 1).tick()
        pipe(helper, 1).topologyChanged()
        pipe(helper, 2).tick()
        helper.assertTrue(tank(helper, 0).contents.amount == 900, "Rebuilding during a tick must not pull twice")
        val tag = pipe(helper, 1).getUpdateTag(helper.level.registryAccess())
        helper.assertTrue(tag.getFloat("Fraction") == .25f, "Chunk tracking must receive current network fill fraction")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun outputIsEvenAndMovingFluidRemainsVisible(helper: GameTestHelper) {
        place(helper, 0, "fluid_tank")
        place(helper, 1, "fluid_pipe")
        place(helper, 2, "fluid_tank")
        pipe(helper, 1).handler.fill(fuel(199), FluidAction.EXECUTE)
        pipe(helper, 1).tick()
        FluidNetwork.tickEnd(helper.level)
        val left = tank(helper, 0).contents.amount
        val right = tank(helper, 2).contents.amount
        helper.assertTrue(left + right == 199 && abs(left - right) == 1, "Consumers must receive equal shares with a conserved remainder")
        helper.assertTrue(pipe(helper, 1).buffer.isEmpty && !pipe(helper, 1).renderFluid.isEmpty, "Fluid crossing an emptied pipe must still render")
        helper.assertTrue(pipe(helper, 1).getUpdateTag(helper.level.registryAccess()).getFloat("Fraction") == 199f / 200,
            "Newly tracking clients must see the transfer")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun unrelatedNeighborsAndTankFillsKeepTheNetwork(helper: GameTestHelper) {
        place(helper, 0, "fluid_pipe")
        place(helper, 1, "fluid_pipe")
        place(helper, 2, "fluid_tank")
        val network = pipe(helper, 0).network
        helper.setBlock(BlockPos(0, 1, 0), Blocks.STONE)
        tank(helper, 2).fill(fuel(50), FluidAction.EXECUTE)
        helper.assertTrue(pipe(helper, 0).network === network, "Non-pipe neighbors and tank contents must not rebuild the network")
        pipe(helper, 0).handler.fill(fuel(100), FluidAction.EXECUTE)
        pipe(helper, 0).tick()
        FluidNetwork.tickEnd(helper.level)
        helper.assertTrue(tank(helper, 2).contents.amount == 150, "The endpoint recorded at build time must receive the network's fluid")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun tankColumnsFollowPlacedAndRemovedTanks(helper: GameTestHelper) {
        place(helper, 0, "fluid_tank")
        val lower = tank(helper, 0)
        helper.assertTrue(lower.fill(fuel(16500), FluidAction.EXECUTE) == 16000, "A single tank must hold 16000 mB")
        place(helper, 0, "fluid_tank", 1)
        helper.assertTrue(lower.fill(fuel(500), FluidAction.EXECUTE) == 500 && tank(helper, 0, 1).contents.amount == 500,
            "A tank placed on top must join the column")
        helper.setBlock(BlockPos(0, 1, 0), Blocks.AIR)
        helper.assertTrue(lower.getTankCapacity(0) == 16000 && lower.fill(fuel(1), FluidAction.SIMULATE) == 0, "A removed tank must leave the column")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun tankBucketsAndCanistersTransferByHand(helper: GameTestHelper) {
        place(helper, 0, "fluid_tank")
        val pos = helper.absolutePos(BlockPos.ZERO)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        val state = helper.level.getBlockState(pos)
        val hit = BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)
        fun use(stack: ItemStack) {
            player.setItemInHand(InteractionHand.MAIN_HAND, stack)
            helper.assertTrue(state.useItemOn(stack, helper.level, player, InteractionHand.MAIN_HAND, hit).consumesAction(),
                "Fluid container interaction must succeed")
        }
        use(ItemStack(BuiltInRegistries.ITEM.get(Foundation.id("fuel_bucket"))))
        helper.assertTrue(tank(helper, 0).contents.amount == 1000 && player.mainHandItem.item == Items.BUCKET, "Filled bucket must empty into tank")
        use(CanisterItem.emptyCanister())
        helper.assertTrue(tank(helper, 0).contents.isEmpty && CanisterItem.fillFraction(player.mainHandItem) == 1f, "Canister must fill from tank")
        use(player.mainHandItem)
        helper.assertTrue(tank(helper, 0).contents.amount == 1000, "Filled canister must empty into tank")
        use(ItemStack(Items.BUCKET))
        helper.assertTrue(tank(helper, 0).contents.isEmpty && player.mainHandItem.item == BuiltInRegistries.ITEM.get(Foundation.id("fuel_bucket")),
            "Empty bucket must fill from tank")
        helper.succeed()
    }
}
