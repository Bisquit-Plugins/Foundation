package host.bisquit.foundation.energy.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.core.blocks.CoreMachines
import host.bisquit.foundation.content.core.items.CoreItems
import host.bisquit.foundation.core.block.FacingBlock
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.energy.EnergyBuffer
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.energy.wire.WireBlock
import host.bisquit.foundation.energy.wire.WireGrid
import host.bisquit.foundation.machine.furnace.ElectricFurnaceBlockEntity
import host.bisquit.foundation.machine.generator.CoalGeneratorBlockEntity
import host.bisquit.foundation.machine.storage.EnergyStorageBlockEntity
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate
import kotlin.math.abs

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object EnergyGameTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun transferLimitsCanChangeThroughExistingViews(helper: GameTestHelper) {
        val buffer = EnergyBuffer(10000, 100)
        val input = buffer.input
        val output = buffer.output
        buffer.stored = 1000
        output.extractEnergy(100, false)
        buffer.maxExtract = 200
        helper.assertTrue(output.extractEnergy(1000, true) == 200 && input.receiveEnergy(1000, true) == 500,
            "Changing draw must refresh output allowance and the existing input's 2.5x limit")
        buffer.maxExtract = 40
        helper.assertTrue(output.extractEnergy(1000, true) == 40 && input.receiveEnergy(1000, true) == 100,
            "Lower limits must affect existing capability views immediately")
        buffer.maxReceive = 25
        helper.assertTrue(input.receiveEnergy(1000, true) == 25, "Explicit receive overrides must remain available")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun infiniteBatteryNeverDrains(helper: GameTestHelper) {
        val stack = ItemStack(CoreItems.INFINITE_BATTERY.get())
        val storage = requireNotNull(stack.getCapability(Capabilities.EnergyStorage.ITEM))
        helper.assertTrue(storage.energyStored == storage.maxEnergyStored && storage.energyStored > 0, "The infinite battery must report full charge")
        repeat(3) { helper.assertTrue(storage.extractEnergy(Int.MAX_VALUE, false) == Int.MAX_VALUE, "The infinite battery must supply the requested charge") }
        helper.assertTrue(storage.energyStored == storage.maxEnergyStored && storage.receiveEnergy(100, false) == 0,
            "An infinite battery never drains or accepts charge")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun wireTierDoesNotLimitThroughput(helper: GameTestHelper) {
        val light = helper.clusterLine(0, CoreMachines.ALUMINUM_WIRE.get())
        val heavy = helper.clusterLine(2, CoreMachines.HEAVY_ALUMINUM_WIRE.get())
        helper.runAfterDelay(10) {
            helper.assertTrue(light.stored > gj(840) * 10, "Aluminum wire must not impose an IC2 output cap on machines")
            helper.assertTrue(heavy.stored == light.stored, "Both wire tiers must carry the full requested amount")
            helper.succeed()
        }
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun coalGeneratorPowersMachineThroughWires(helper: GameTestHelper) {
        helper.place(BlockPos(0, 1, 0), CoreMachines.COAL_GENERATOR.get())
        helper.place(BlockPos(1, 1, 0), CoreMachines.ALUMINUM_WIRE.get())
        helper.place(BlockPos(2, 1, 0), CoreMachines.ALUMINUM_WIRE.get())
        helper.place(BlockPos(3, 1, 0), CoreMachines.ELECTRIC_FURNACE.get(), Direction.SOUTH)
        val generator = helper.getBlockEntity<CoalGeneratorBlockEntity>(BlockPos(0, 1, 0))
        generator.heat = CoalGeneratorBlockEntity.MAX_HEAT
        generator.inventory[0] = ItemStack(Items.COAL, 4)
        val furnace = helper.getBlockEntity<ElectricFurnaceBlockEntity>(BlockPos(3, 1, 0))
        helper.succeedWhen {
            helper.assertTrue(furnace.energy.stored > 0, "the furnace should get power from the generator")
            helper.assertTrue(generator.inventory[0].count < 4, "the generator should burn coal")
        }
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun breakingWireSplitsAndReplacingRejoins(helper: GameTestHelper) {
        val sink = helper.clusterLine(0, CoreMachines.ALUMINUM_WIRE.get(), length = 3)
        val grid = WireGrid.of(helper.level)
        val first = helper.absolutePos(BlockPos(1, 1, 0))
        val last = helper.absolutePos(BlockPos(3, 1, 0))
        var before = 0
        helper.startSequence()
            .thenExecuteAfter(3) {
                helper.assertTrue(sink.stored > 0, "power should reach the far end")
                helper.assertTrue(grid.networkAt(first) === grid.networkAt(last), "a wire line should be one network")
                helper.destroyBlock(BlockPos(2, 1, 0))
                val left = grid.networkAt(first)
                helper.assertTrue(left != null && left !== grid.networkAt(last), "breaking the middle wire should split the network")
                before = sink.stored
            }
            .thenExecuteAfter(5) {
                helper.assertTrue(sink.stored == before, "no power should cross the gap")
                helper.place(BlockPos(2, 1, 0), CoreMachines.ALUMINUM_WIRE.get())
                helper.assertTrue(grid.networkAt(first) === grid.networkAt(last), "replacing the wire should rejoin the network")
            }
            .thenExecuteAfter(3) { helper.assertTrue(sink.stored > before, "power should flow again") }
            .thenSucceed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun switchableWireCutsUnderRedstone(helper: GameTestHelper) {
        val sink = helper.clusterLine(0, CoreMachines.SWITCHABLE_ALUMINUM_WIRE.get())
        val switch = BlockPos(1, 2, 0)
        var before = 0
        helper.startSequence()
            .thenExecuteAfter(3) {
                helper.assertTrue(sink.stored > 0, "an unpowered switchable wire should conduct")
                helper.setBlock(switch, Blocks.REDSTONE_BLOCK)
                helper.assertTrue(helper.getBlockState(BlockPos(1, 1, 0)).getValue(WireBlock.POWERED), "redstone should switch the wire")
                before = sink.stored
            }
            .thenExecuteAfter(5) {
                helper.assertTrue(sink.stored == before, "a switched wire should carry nothing")
                helper.setBlock(switch, Blocks.AIR)
            }
            .thenExecuteAfter(3) { helper.assertTrue(sink.stored > before, "removing the signal should reconnect") }
            .thenSucceed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun replacingReceiverRefreshesNetworkDemand(helper: GameTestHelper) {
        val old = helper.clusterLine(0, CoreMachines.ALUMINUM_WIRE.get())
        var replacement: EnergyStorageBlockEntity? = null
        var oldCharge = 0
        helper.startSequence()
            .thenExecuteAfter(3) {
                helper.assertTrue(old.stored > 0, "The original receiver must receive power")
                oldCharge = old.stored
                helper.setBlock(BlockPos(2, 1, 0), Blocks.AIR)
                helper.place(BlockPos(2, 1, 0), CoreMachines.ENERGY_STORAGE_MODULE.get())
                replacement = helper.getBlockEntity(BlockPos(2, 1, 0))
            }
            .thenExecuteAfter(3) {
                helper.assertTrue((replacement?.energy?.stored ?: 0) > 0, "Demand must follow the replacement receiver")
                helper.assertTrue(old.stored == oldCharge, "The removed receiver must stop receiving power")
            }
            .thenSucceed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun bothReceiversKeepPowerAfterNetworksJoinAndSplit(helper: GameTestHelper) {
        val a = helper.clusterLine(0, CoreMachines.ALUMINUM_WIRE.get(), length = 3)
        val b = helper.clusterLine(2, CoreMachines.ALUMINUM_WIRE.get(), length = 3)
        val grid = WireGrid.of(helper.level)
        val first = helper.absolutePos(BlockPos(2, 1, 0))
        val second = helper.absolutePos(BlockPos(2, 1, 2))
        var aBefore = 0
        var bBefore = 0
        helper.startSequence()
            .thenExecuteAfter(3) {
                helper.assertTrue(a.stored > 0 && b.stored > 0, "Both separate networks must dispatch")
                helper.place(BlockPos(2, 1, 1), CoreMachines.ALUMINUM_WIRE.get())
                helper.assertTrue(grid.networkAt(first) === grid.networkAt(second), "The bridge must merge both networks")
                aBefore = a.stored
                bBefore = b.stored
            }
            .thenExecuteAfter(3) {
                helper.assertTrue(a.stored > aBefore && b.stored > bBefore, "Both receivers must remain in the merged dispatch")
                helper.setBlock(BlockPos(2, 1, 1), Blocks.AIR)
                helper.assertTrue(grid.networkAt(first) !== grid.networkAt(second), "Removing the bridge must split dispatch again")
                aBefore = a.stored
                bBefore = b.stored
            }
            .thenExecuteAfter(3) {
                helper.assertTrue(a.stored > aBefore && b.stored > bBefore, "Neither split network may disappear from dispatch")
            }
            .thenSucceed()
    }

    /** One producer shares its output between two equal storage modules. */
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun powerDividesEvenly(helper: GameTestHelper) {
        helper.place(BlockPos(0, 1, 1), CoreMachines.ENERGY_STORAGE_CLUSTER.get())
        helper.getBlockEntity<EnergyStorageBlockEntity>(BlockPos(0, 1, 1)).energy.let { it.stored = it.capacity }
        helper.place(BlockPos(1, 1, 1), CoreMachines.ALUMINUM_WIRE.get())
        helper.place(BlockPos(2, 1, 1), CoreMachines.ALUMINUM_WIRE.get())
        helper.place(BlockPos(2, 1, 0), CoreMachines.ENERGY_STORAGE_MODULE.get(), Direction.WEST)
        helper.place(BlockPos(2, 1, 2), CoreMachines.ENERGY_STORAGE_MODULE.get(), Direction.EAST)
        val a = helper.getBlockEntity<EnergyStorageBlockEntity>(BlockPos(2, 1, 0)).energy
        val b = helper.getBlockEntity<EnergyStorageBlockEntity>(BlockPos(2, 1, 2)).energy
        helper.runAfterDelay(10) {
            val total = a.stored + b.stored
            helper.assertTrue(a.stored > 0 && b.stored > 0, "both modules should get power: ${a.stored}, ${b.stored}")
            helper.assertTrue(abs(a.stored - b.stored) <= 10, "equal modules should get equal shares: ${a.stored}, ${b.stored}")
            helper.succeed()
        }
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun wiresTakeOnlyWhatReceiversAccept(helper: GameTestHelper) {
        helper.place(BlockPos(1, 1, 0), CoreMachines.ALUMINUM_WIRE.get())
        helper.place(BlockPos(2, 1, 0), CoreMachines.ENERGY_STORAGE_CLUSTER.get())
        val sink = helper.getBlockEntity<EnergyStorageBlockEntity>(BlockPos(2, 1, 0)).energy
        val wire = requireNotNull(helper.level.getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(BlockPos(1, 1, 0)), Direction.WEST))
        val taken = wire.receiveEnergy(gj(1000), false)
        helper.assertTrue(taken > 0 && sink.stored == taken, "What the wire takes must already be in the receiver: $taken, ${sink.stored}")
        helper.setBlock(BlockPos(2, 1, 0), Blocks.AIR)
        helper.assertTrue(wire.receiveEnergy(gj(1000), false) == 0, "A wire whose receiver is gone must take nothing")
        helper.succeed()
    }

    private fun GameTestHelper.place(pos: BlockPos, block: Block, facing: Direction = Direction.NORTH) {
        val state = block.defaultBlockState()
        setBlock(pos, if (state.hasProperty(FacingBlock.FACING)) state.setValue(FacingBlock.FACING, facing) else state)
    }

    /**
     * A full cluster at x = 0, [length] wires, and an empty cluster after them, all in row [z]. Facing north, a
     * cluster sends power east and takes it from the west. Returns the empty cluster's energy.
     */
    private fun GameTestHelper.clusterLine(z: Int, wire: Block, length: Int = 1) = run {
        place(BlockPos(0, 1, z), CoreMachines.ENERGY_STORAGE_CLUSTER.get())
        getBlockEntity<EnergyStorageBlockEntity>(BlockPos(0, 1, z)).energy.let { it.stored = it.capacity }
        for (x in 1..length) place(BlockPos(x, 1, z), wire)
        place(BlockPos(length + 1, 1, z), CoreMachines.ENERGY_STORAGE_CLUSTER.get())
        getBlockEntity<EnergyStorageBlockEntity>(BlockPos(length + 1, 1, z)).energy
    }
}
