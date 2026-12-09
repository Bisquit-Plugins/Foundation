package host.bisquit.foundation.energy.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.core.blocks.CoreMachines
import host.bisquit.foundation.content.core.items.CoreItems
import host.bisquit.foundation.core.block.FacingBlock
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.energy.EnergyBuffer
import host.bisquit.foundation.energy.energyHandler
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.energy.wire.WireBlock
import host.bisquit.foundation.energy.wire.WireGrid
import host.bisquit.foundation.machine.furnace.ElectricFurnaceBlockEntity
import host.bisquit.foundation.machine.simulate
import host.bisquit.foundation.machine.transact
import host.bisquit.foundation.machine.generator.CoalGeneratorBlockEntity
import host.bisquit.foundation.machine.storage.EnergyStorageBlockEntity
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import host.bisquit.foundation.core.test.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.neoforged.neoforge.capabilities.Capabilities
import kotlin.math.abs

object EnergyGameTests {
    @GameTest
    @JvmStatic
    fun transferLimitsCanChangeThroughExistingViews(helper: GameTestHelper) {
        val buffer = EnergyBuffer(10000, 100)
        val input = buffer.input
        val output = buffer.output
        buffer.stored = 1000
        transact { output.extract(100, it) }
        buffer.maxExtract = 200
        helper.assertTrue(simulate { output.extract(1000, it) } == 200 && simulate { input.insert(1000, it) } == 500,
            "Changing draw must refresh output allowance and the existing input's 2.5x limit")
        buffer.maxExtract = 40
        helper.assertTrue(simulate { output.extract(1000, it) } == 40 && simulate { input.insert(1000, it) } == 100,
            "Lower limits must affect existing capability views immediately")
        buffer.maxReceive = 25
        helper.assertTrue(simulate { input.insert(1000, it) } == 25, "Explicit receive overrides must remain available")
        helper.assertTrue(simulate { input.extract(10, it) } == 0 && simulate { output.insert(10, it) } == 0, "Each side view must only go one way")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun infiniteBatteryNeverDrains(helper: GameTestHelper) {
        val stack = ItemStack(CoreItems.INFINITE_BATTERY.get())
        val storage = requireNotNull(stack.energyHandler)
        helper.assertTrue(storage.amountAsLong == storage.capacityAsLong && storage.amountAsLong > 0, "The infinite battery must report full charge")
        repeat(3) { helper.assertTrue(transact { storage.extract(Int.MAX_VALUE, it) } == Int.MAX_VALUE, "The infinite battery must supply the requested charge") }
        helper.assertTrue(storage.amountAsLong == storage.capacityAsLong && transact { storage.insert(100, it) } == 0,
            "An infinite battery never drains or accepts charge")
        helper.succeed()
    }

    @GameTest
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

    @GameTest
    @JvmStatic
    fun coalGeneratorPowersMachineThroughWires(helper: GameTestHelper) {
        helper.place(BlockPos(0, 1, 0), CoreMachines.COAL_GENERATOR.get())
        helper.place(BlockPos(1, 1, 0), CoreMachines.ALUMINUM_WIRE.get())
        helper.place(BlockPos(2, 1, 0), CoreMachines.ALUMINUM_WIRE.get())
        helper.place(BlockPos(3, 1, 0), CoreMachines.ELECTRIC_FURNACE.get(), Direction.SOUTH)
        val generator = helper.getBlockEntity(BlockPos(0, 1, 0), CoalGeneratorBlockEntity::class.java)
        generator.heat = CoalGeneratorBlockEntity.MAX_HEAT
        generator.inventory[0] = ItemStack(Items.COAL, 4)
        val furnace = helper.getBlockEntity(BlockPos(3, 1, 0), ElectricFurnaceBlockEntity::class.java)
        helper.succeedWhen {
            helper.assertTrue(furnace.energy.stored > 0, "the furnace should get power from the generator")
            helper.assertTrue(generator.inventory[0].count < 4, "the generator should burn coal")
        }
    }

    @GameTest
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

    @GameTest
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

    @GameTest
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
                replacement = helper.getBlockEntity(BlockPos(2, 1, 0), EnergyStorageBlockEntity::class.java)
            }
            .thenExecuteAfter(3) {
                helper.assertTrue((replacement?.energy?.stored ?: 0) > 0, "Demand must follow the replacement receiver")
                helper.assertTrue(old.stored == oldCharge, "The removed receiver must stop receiving power")
            }
            .thenSucceed()
    }

    @GameTest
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
    @GameTest
    @JvmStatic
    fun powerDividesEvenly(helper: GameTestHelper) {
        helper.place(BlockPos(0, 1, 1), CoreMachines.ENERGY_STORAGE_CLUSTER.get())
        helper.getBlockEntity(BlockPos(0, 1, 1), EnergyStorageBlockEntity::class.java).energy.let { it.stored = it.capacity }
        helper.place(BlockPos(1, 1, 1), CoreMachines.ALUMINUM_WIRE.get())
        helper.place(BlockPos(2, 1, 1), CoreMachines.ALUMINUM_WIRE.get())
        helper.place(BlockPos(2, 1, 0), CoreMachines.ENERGY_STORAGE_MODULE.get(), Direction.WEST)
        helper.place(BlockPos(2, 1, 2), CoreMachines.ENERGY_STORAGE_MODULE.get(), Direction.EAST)
        val a = helper.getBlockEntity(BlockPos(2, 1, 0), EnergyStorageBlockEntity::class.java).energy
        val b = helper.getBlockEntity(BlockPos(2, 1, 2), EnergyStorageBlockEntity::class.java).energy
        helper.runAfterDelay(10) {
            val total = a.stored + b.stored
            helper.assertTrue(a.stored > 0 && b.stored > 0, "both modules should get power: ${a.stored}, ${b.stored}")
            helper.assertTrue(abs(a.stored - b.stored) <= 10, "equal modules should get equal shares: ${a.stored}, ${b.stored}")
            helper.succeed()
        }
    }

    @GameTest
    @JvmStatic
    fun wiresTakeOnlyWhatReceiversAccept(helper: GameTestHelper) {
        helper.place(BlockPos(1, 1, 0), CoreMachines.ALUMINUM_WIRE.get())
        helper.place(BlockPos(2, 1, 0), CoreMachines.ENERGY_STORAGE_CLUSTER.get())
        val sink = helper.getBlockEntity(BlockPos(2, 1, 0), EnergyStorageBlockEntity::class.java).energy
        val wire = requireNotNull(helper.level.getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(BlockPos(1, 1, 0)), Direction.WEST))
        helper.assertTrue(simulate { wire.insert(gj(1000), it) } > 0 && sink.stored == 0, "A simulated offer must leave the receiver as it was")
        val taken = transact { wire.insert(gj(1000), it) }
        helper.assertTrue(taken > 0 && sink.stored == taken, "What the wire takes must already be in the receiver: $taken, ${sink.stored}")
        helper.setBlock(BlockPos(2, 1, 0), Blocks.AIR)
        helper.assertTrue(transact { wire.insert(gj(1000), it) } == 0, "A wire whose receiver is gone must take nothing")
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
        getBlockEntity(BlockPos(0, 1, z), EnergyStorageBlockEntity::class.java).energy.let { it.stored = it.capacity }
        for (x in 1..length) place(BlockPos(x, 1, z), wire)
        place(BlockPos(length + 1, 1, z), CoreMachines.ENERGY_STORAGE_CLUSTER.get())
        getBlockEntity(BlockPos(length + 1, 1, z), EnergyStorageBlockEntity::class.java).energy
    }
}
