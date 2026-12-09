package host.bisquit.foundation.oxygen.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.test.AdminGameTests
import host.bisquit.foundation.content.core.blocks.CoreMachines
import host.bisquit.foundation.content.core.blocks.SealConnection
import host.bisquit.foundation.content.core.blocks.CoreTechnical
import host.bisquit.foundation.content.core.items.CoreItems
import host.bisquit.foundation.content.gs.blocks.GsMachines
import host.bisquit.foundation.core.block.FacingBlock
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.machine.Face
import host.bisquit.foundation.machine.MachineTank
import host.bisquit.foundation.machine.test.MachineGameTests
import host.bisquit.foundation.oxygen.AirLockController
import host.bisquit.foundation.oxygen.AirLockSealBlock
import host.bisquit.foundation.oxygen.Breathability
import host.bisquit.foundation.oxygen.OxygenAirBlock
import host.bisquit.foundation.oxygen.OxygenCollector
import host.bisquit.foundation.oxygen.OxygenControl
import host.bisquit.foundation.oxygen.OxygenDetectorBlock
import host.bisquit.foundation.oxygen.OxygenDetectorMenu
import host.bisquit.foundation.oxygen.OxygenDistributor
import host.bisquit.foundation.oxygen.OxygenMachines
import host.bisquit.foundation.oxygen.OxygenNetwork
import host.bisquit.foundation.oxygen.OxygenOption
import host.bisquit.foundation.oxygen.OxygenProcessor
import host.bisquit.foundation.oxygen.OxygenSealer
import host.bisquit.foundation.oxygen.OxygenStorage
import host.bisquit.foundation.oxygen.OxygenStorageBlock
import host.bisquit.foundation.oxygen.SealableBlocks
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.nbt.CompoundTag
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.LeavesBlock
import net.minecraft.world.level.block.SlabBlock
import net.minecraft.world.level.block.state.properties.SlabType
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object OxygenMachineGameTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun fluidOutputFollowsReplacedStorage(helper: GameTestHelper) {
        val pos = BlockPos(7, 2, 7)
        helper.setBlock(pos, CoreMachines.OXYGEN_STORAGE_MODULE.get())
        helper.setBlock(pos.west(), CoreMachines.OXYGEN_STORAGE_MODULE.get())
        val source = helper.getBlockEntity<OxygenStorage>(pos)
        val old = helper.getBlockEntity<OxygenStorage>(pos.west())
        source.fluidTank.fill(oxygen(5000), FluidAction.EXECUTE)
        var oldAmount = 0
        var replacement: OxygenStorage? = null
        helper.startSequence()
            .thenExecuteAfter(3) {
                helper.assertTrue(old.oxygen > 0, "The original receiver must receive oxygen")
                oldAmount = old.oxygen
                helper.setBlock(pos.west(), Blocks.AIR)
                helper.setBlock(pos.west(), CoreMachines.OXYGEN_STORAGE_MODULE.get())
                replacement = helper.getBlockEntity(pos.west())
                source.fluidTank.fill(oxygen(5000), FluidAction.EXECUTE)
            }
            .thenExecuteAfter(3) {
                helper.assertTrue((replacement?.oxygen ?: 0) > 0, "Fluid output must find the replacement capability")
                helper.assertTrue(old.oxygen == oldAmount, "The old tank must stop receiving fluid")
            }
            .thenSucceed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun collectorRescansChangedSectionPalette(helper: GameTestHelper) {
        val pos = BlockPos(7, 7, 7)
        helper.setBlock(pos, CoreMachines.OXYGEN_COLLECTOR.get())
        val collector = helper.getBlockEntity<OxygenCollector>(pos)
        helper.assertTrue(collector.plantOxygen() == 0, "An empty section must have no plant oxygen")
        helper.setBlock(pos.east(), Blocks.OAK_LEAVES)
        helper.setBlock(pos.west(), Blocks.OAK_LEAVES)
        helper.assertTrue(collector.plantOxygen() == 1, "New leaves must enter the next scan")
        helper.setBlock(pos.east(), Blocks.STONE)
        helper.setBlock(pos.west(), Blocks.STONE)
        helper.assertTrue(collector.plantOxygen() == 0, "Removed plants must leave the next scan")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun airLockRejectsForgedValuesAndSpectators(helper: GameTestHelper) {
        val pos = BlockPos(7, 1, 7)
        helper.setBlock(pos, CoreMachines.AIR_LOCK_CONTROLLER.get())
        val lock = helper.getBlockEntity<AirLockController>(pos)
        val player = AdminGameTests.mockPlayer(helper)
        val menu = OxygenMachines.AIR_LOCK_MENU.open(1, player.inventory, lock)
        player.containerMenu = menu
        lock.playerDistanceSelection = 1
        for (value in listOf(-1, Int.MAX_VALUE)) MachineGameTests.deliverPacket(player,
            OxygenControl(menu.containerId, OxygenOption.RANGE, value))
        helper.assertTrue(lock.playerDistanceSelection == 1, "Invalid range indexes must not be clamped into a setting")
        val before = lock.redstoneActivation
        MachineGameTests.deliverPacket(player,
            OxygenControl(menu.containerId, OxygenOption.REDSTONE, -1))
        player.setGameMode(GameType.SPECTATOR)
        MachineGameTests.deliverPacket(player,
            OxygenControl(menu.containerId, OxygenOption.REDSTONE, if (before) 0 else 1))
        helper.assertTrue(lock.redstoneActivation == before, "Invalid booleans and spectator settings must be ignored")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun collectorAreaTogglesFromItsMenu(helper: GameTestHelper) {
        val pos = BlockPos(7, 1, 7)
        helper.setBlock(pos, CoreMachines.OXYGEN_COLLECTOR.get())
        val collector = helper.getBlockEntity<OxygenCollector>(pos)
        helper.assertFalse(collector.areaVisible, "The collector area must start hidden")
        val player = AdminGameTests.mockPlayer(helper)
        val menu = OxygenMachines.COLLECTOR_MENU.open(1, player.inventory, collector)
        player.containerMenu = menu
        MachineGameTests.deliverPacket(player, OxygenControl(menu.containerId, OxygenOption.BUBBLE, 1))
        helper.assertFalse(collector.areaVisible, "Another machine's option must not show the area")
        MachineGameTests.deliverPacket(player, OxygenControl(menu.containerId, OxygenOption.AREA, 1))
        helper.assertTrue(collector.areaVisible, "The area option must show the area")
        MachineGameTests.deliverPacket(player, OxygenControl(menu.containerId, OxygenOption.AREA, 0))
        helper.assertFalse(collector.areaVisible, "The area option must hide the area again")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun porousBlocksNeverSeal(helper: GameTestHelper) {
        val pos = BlockPos(3, 2, 3)
        for (block in listOf(Blocks.GRAVEL, Blocks.WHITE_WOOL, Blocks.SPONGE, Blocks.WET_SPONGE)) {
            helper.setBlock(pos, block)
            helper.assertTrue(Direction.entries.none { SealableBlocks.seals(helper.level, helper.absolutePos(pos), it) },
                "${block.descriptionId} must pass oxygen on every side")
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun compressorAutomationWaitsForCompletedTank(helper: GameTestHelper) {
        val pos = BlockPos(3, 2, 3)
        helper.setBlock(pos, CoreMachines.OXYGEN_COMPRESSOR.get())
        val compressor = helper.getBlockEntity<OxygenProcessor>(pos)
        val tank = ItemStack(CoreItems.LIGHT_OXYGEN_TANK.get()).apply { damageValue = 5 }
        compressor.inventory[0] = tank
        helper.assertTrue(compressor.inventory.automation.extractItem(0, 1, true).isEmpty, "Automation must leave unfinished oxygen tanks in the compressor")
        tank.damageValue = 0
        helper.assertTrue(!compressor.inventory.automation.extractItem(0, 1, true).isEmpty, "Automation must extract full oxygen tanks")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 400)
    @JvmStatic
    fun poweredCollectorCollectsBesideLeaves(helper: GameTestHelper) {
        val pos = BlockPos(5, 2, 5)
        helper.setBlock(pos, CoreMachines.OXYGEN_COLLECTOR.get())
        helper.setBlock(pos.east(), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true))
        helper.setBlock(pos.west(), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true))
        helper.setBlock(pos.east(6), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true))
        helper.setBlock(pos.south().below(), Blocks.FARMLAND)
        helper.setBlock(pos.south(), Blocks.WHEAT)
        val collector = helper.getBlockEntity<OxygenCollector>(pos)
        helper.assertTrue(collector.plantOxygen() == 2, "Two leaves and one crop must produce floor(3 * .75), excluding plants more than five blocks away")
        collector.energy.stored = collector.energy.capacity
        helper.succeedWhen {
            helper.assertTrue(collector.oxygen > 0 && collector.collected > 0, "A powered collector beside leaves must collect oxygen")
            helper.assertTrue(collector.energy.stored < collector.energy.capacity, "Collecting must draw power")
        }
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 400)
    @JvmStatic
    fun compressorAndDecompressorUseTankDurability(helper: GameTestHelper) {
        val compressorPos = BlockPos(2, 2, 2)
        val decompressorPos = BlockPos(5, 2, 2)
        helper.setBlock(compressorPos, CoreMachines.OXYGEN_COMPRESSOR.get())
        helper.setBlock(decompressorPos, CoreMachines.OXYGEN_DECOMPRESSOR.get())
        val compressor = helper.getBlockEntity<OxygenProcessor>(compressorPos)
        val decompressor = helper.getBlockEntity<OxygenProcessor>(decompressorPos)
        compressor.energy.stored = compressor.energy.capacity
        compressor.fluidTank.fill(oxygen(20), FluidAction.EXECUTE)
        compressor.inventory[0] = ItemStack(CoreItems.LIGHT_OXYGEN_TANK.get()).apply { damageValue = 20 }
        helper.startSequence().thenWaitUntil {
            helper.assertTrue(compressor.inventory[0].damageValue == 0, "Compressor must fill the tank")
            helper.assertTrue(compressor.oxygen == 0, "Compressor must move exactly the missing oxygen")
        }.thenExecute {
            decompressor.inventory[0] = compressor.inventory[0]
            compressor.inventory[0] = ItemStack.EMPTY
            decompressor.energy.stored = decompressor.energy.capacity
        }.thenWaitUntil {
            helper.assertTrue(decompressor.inventory[0].damageValue > 0 && decompressor.oxygen > 0, "Decompressor must recover oxygen by damaging the tank")
            helper.assertTrue(decompressor.inventory[0].maxDamage - decompressor.inventory[0].damageValue + decompressor.oxygen == 900,
                "Decompression must conserve oxygen")
        }.thenSucceed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun machineTanksPersistAndRestrictSides(helper: GameTestHelper) {
        val pos = BlockPos(3, 2, 3)
        helper.setBlock(pos, CoreMachines.OXYGEN_STORAGE_MODULE.get())
        val storage = helper.getBlockEntity<OxygenStorage>(pos)
        fun side(face: Face) = helper.level.getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(pos), face.of(storage.facing))
        val input = requireNotNull(side(Face.LEFT))
        val output = requireNotNull(side(Face.RIGHT))
        helper.assertTrue(input.fill(oxygen(300), FluidAction.SIMULATE) == 300 && storage.oxygen == 0, "Simulation must not change a tank")
        helper.assertTrue(input.fill(oxygen(300), FluidAction.EXECUTE) == 300, "Input side must accept oxygen")
        helper.assertTrue(input.drain(10, FluidAction.EXECUTE).isEmpty, "Input side must not drain")
        helper.assertTrue(output.fill(oxygen(10), FluidAction.EXECUTE) == 0, "Output side must not fill")
        helper.assertTrue(output.drain(10, FluidAction.EXECUTE).amount == 10, "Output side must drain")
        helper.assertTrue(side(Face.FRONT) == null, "Other sides must not expose the tank")
        helper.assertTrue(input.fill(FluidStack(SpaceFluids.FUEL.source, 10), FluidAction.EXECUTE) == 0, "Oxygen machines must reject fuel")
        val saved = storage.saveWithoutMetadata(helper.level.registryAccess())
        storage.fluidTank.fluid = FluidStack.EMPTY
        storage.loadWithComponents(saved, helper.level.registryAccess())
        helper.assertTrue(storage.oxygen == 290, "Machine tank contents must survive save and load")
        val fuel = MachineTank(1000, { true }) {}
        fuel.fill(FluidStack(SpaceFluids.FUEL.source, 600), FluidAction.EXECUTE)
        val restored = MachineTank(1000, { true }) {}
        restored.readFromNBT(helper.level.registryAccess(), fuel.writeToNBT(helper.level.registryAccess(), CompoundTag()))
        helper.assertTrue(restored.fluidAmount == 600 && restored.fluid.fluid.isSame(SpaceFluids.FUEL.source.get()),
            "Kit tanks must also save arbitrary fluids")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 300)
    @JvmStatic
    fun storagePushesOxygenThroughPipes(helper: GameTestHelper) {
        helper.setBlock(3, 2, 3, CoreMachines.OXYGEN_STORAGE_MODULE.get())
        helper.setBlock(2, 2, 3, CoreMachines.FLUID_PIPE.get())
        helper.setBlock(1, 2, 3, CoreMachines.OXYGEN_COMPRESSOR.get().defaultBlockState().setValue(FacingBlock.FACING, Direction.SOUTH))
        val storage = helper.getBlockEntity<OxygenStorage>(BlockPos(3, 2, 3))
        val compressor = helper.getBlockEntity<OxygenProcessor>(BlockPos(1, 2, 3))
        helper.assertTrue(storage.fluidTank.capacity == 60000, "Core oxygen capacity must match the original")
        storage.fluidTank.fill(oxygen(2000), FluidAction.EXECUTE)
        helper.succeedWhen { helper.assertTrue(compressor.oxygen > 0 && storage.oxygen < 2000, "Storage must supply an oxygen machine through a fluid pipe") }
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 100)
    @JvmStatic
    fun advancedStorageShowsFill(helper: GameTestHelper) {
        val pos = BlockPos(3, 2, 3)
        helper.setBlock(pos, GsMachines.ADVANCED_OXYGEN_STORAGE_MODULE.get())
        val storage = helper.getBlockEntity<OxygenStorage>(pos)
        helper.assertTrue(storage.fluidTank.capacity == 240000 && storage.fluidOutputRate == 600,
            "Advanced oxygen storage must keep GalaxySpace capacity and output")
        storage.fluidTank.fill(oxygen(240000), FluidAction.EXECUTE)
        helper.succeedWhen { helper.assertTrue(helper.getBlockState(pos).getValue(OxygenStorageBlock.FILL) == 16,
            "Full advanced storage must display its full texture") }
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 700)
    @JvmStatic
    fun distributorBubbleProvidesOnlyItsSphere(helper: GameTestHelper) {
        val pos = BlockPos(7, 2, 7)
        helper.setBlock(pos, CoreMachines.OXYGEN_DISTRIBUTOR.get())
        val distributor = helper.getBlockEntity<OxygenDistributor>(pos)
        distributor.energy.stored = distributor.energy.capacity
        distributor.fluidTank.fill(oxygen(6000), FluidAction.EXECUTE)
        val inside = helper.absoluteVec(Vec3(8.5, 2.5, 7.5))
        val outside = helper.absoluteVec(Vec3(14.5, 14.5, 14.5))
        helper.startSequence().thenWaitUntil {
            helper.assertTrue(distributor.radius > 1.1 && Breathability.isBreathable(helper.level, inside, testEnvironment()),
                "Inside the growing bubble must be breathable in vacuum")
            helper.assertFalse(Breathability.isBreathable(helper.level, outside, testEnvironment()), "Outside the sphere must stay unbreathable")
            helper.assertTrue(distributor.oxygen < 6000 && distributor.energy.stored < distributor.energy.capacity, "Bubble must use oxygen and energy")
        }.thenExecute { distributor.fluidTank.fluid = FluidStack.EMPTY }.thenWaitUntil {
            helper.assertTrue(distributor.radius == 0f, "An unfed bubble must shrink away")
            helper.assertFalse(Breathability.isBreathable(helper.level, inside, testEnvironment()), "An exhausted distributor must stop supplying air")
        }.thenSucceed()
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 1600)
    @JvmStatic
    fun stoneRoomLeaksAndReseals(helper: GameTestHelper) {
        helper.room(BlockPos(2, 1, 2), BlockPos(6, 5, 6))
        val sealer = helper.sealer(BlockPos(4, 1, 4))
        val inside = BlockPos(4, 3, 4)
        val wall = BlockPos(2, 3, 4)
        helper.setBlock(inside.above(), CoreTechnical.BRIGHT_AIR.get())
        helper.startSequence().thenWaitUntil {
            helper.assertTrue(sealer.sealed && helper.getBlockState(inside).block is OxygenAirBlock, "Closed room must fill with breathable air")
            helper.assertTrue(sealer.leakTrace.isEmpty(), "A sealed room must not have a leak route")
            helper.assertTrue(Breathability.isBreathable(helper.level, helper.absolutePos(inside).center, testEnvironment()),
                "Room pressure must provide breathable air in vacuum")
            helper.assertTrue(helper.getBlockState(inside.above()).`is`(CoreTechnical.BRIGHT_BREATHABLE_AIR.get()), "Sealing must preserve bright air")
        }.thenExecute { helper.setBlock(wall, Blocks.AIR) }.thenWaitUntil {
            helper.assertFalse(sealer.sealed, "A missing wall must unseal the room")
            val route = sealer.leakTrace
            helper.assertTrue(route.firstOrNull() == sealer.blockPos, "Leak route must begin at the sealer")
            helper.assertTrue(route.lastOrNull() == helper.absolutePos(wall), "Leak route must end at the opening in the wall")
            helper.assertTrue(route.size <= OxygenNetwork.MAX_ROUTE, "Leak routes must fit the packet bound")
            helper.assertTrue(route.zipWithNext().all { (from, to) -> from.distManhattan(to) == 1 }, "Leak route must follow adjacent traversable cells")
            helper.assertTrue(helper.getBlockState(inside).`is`(Blocks.AIR), "Unsealing must remove breathable air")
            helper.assertTrue(helper.getBlockState(inside.above()).`is`(CoreTechnical.BRIGHT_AIR.get()), "Unsealing must preserve bright air")
        }.thenExecute { helper.setBlock(wall, Blocks.STONE) }.thenWaitUntil {
            helper.assertTrue(sealer.sealed && helper.getBlockState(inside).block is OxygenAirBlock, "Repairing the wall must reseal the room")
            helper.assertTrue(sealer.leakTrace.isEmpty(), "Resealing must clear the old route")
        }.thenExecute { sealer.disabled = true }.thenWaitUntil {
            helper.assertFalse(sealer.sealed, "Disabled sealers must stop sealing")
            helper.assertTrue(helper.getBlockState(inside).`is`(Blocks.AIR), "Stopping the sealer must clear the room")
        }.thenSucceed()
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 1200)
    @JvmStatic
    fun glassPaneSealsButDoorwayLeaks(helper: GameTestHelper) {
        helper.room(BlockPos(2, 1, 2), BlockPos(6, 5, 6))
        val pane = BlockPos(2, 3, 4)
        helper.setBlock(pane, Blocks.GLASS_PANE)
        val sealer = helper.sealer(BlockPos(4, 1, 4))
        helper.startSequence().thenWaitUntil {
            helper.assertTrue(helper.getBlockState(pane).`is`(SealableBlocks.TAG), "Default glass pane seal must come from the sealable tag")
            helper.assertTrue(sealer.sealed, "A glass pane in the wall must seal")
        }.thenExecute {
            helper.setBlock(pane, Blocks.AIR)
            helper.setBlock(pane.below(), Blocks.AIR)
        }.thenWaitUntil {
            helper.assertFalse(sealer.sealed, "An open doorway must leak")
        }.thenSucceed()
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 1800)
    @JvmStatic
    fun sealersShareTheirBudget(helper: GameTestHelper) {
        helper.room(BlockPos(1, 1, 1), BlockPos(12, 12, 12))
        val first = helper.sealer(BlockPos(3, 1, 3))
        val second = helper.sealer(BlockPos(5, 1, 5)).apply { disabled = true }
        helper.startSequence().thenWaitUntil {
            helper.assertTrue(!first.checking && first.roomSize > 0, "First sealer must finish checking the oversized room")
            helper.assertFalse(first.sealed, "A room over one sealer's budget must not seal")
        }.thenExecute { second.disabled = false }.thenWaitUntil {
            helper.assertTrue(first.sealed && second.sealed, "Two sealers must combine budgets in the same room")
        }.thenExecute { first.disabled = true }.thenWaitUntil {
            helper.assertFalse(second.sealed, "Removing one budget must unseal a room that needs both")
        }.thenSucceed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun partialSealsUseTheSideOfTheBlock(helper: GameTestHelper) {
        val bottom = BlockPos(3, 2, 3)
        helper.setBlock(bottom, Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM))
        val pos = helper.absolutePos(bottom)
        helper.assertTrue(SealableBlocks.seals(helper.level, pos, Direction.DOWN), "Bottom slab must seal its underside")
        helper.assertFalse(SealableBlocks.seals(helper.level, pos, Direction.UP), "Bottom slab must pass air above it")
        helper.assertFalse(SealableBlocks.seals(helper.level, pos, Direction.EAST), "Bottom slab must pass air along its sides")
        helper.setBlock(bottom, Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP))
        helper.assertTrue(SealableBlocks.seals(helper.level, pos, Direction.UP), "Top slab must seal its top")
        helper.assertFalse(SealableBlocks.seals(helper.level, pos, Direction.DOWN), "Top slab must pass air below it")
        helper.setBlock(bottom, GsMachines.ADVANCED_LANDING_PAD.get())
        helper.assertTrue(SealableBlocks.seals(helper.level, pos, Direction.DOWN), "GalaxySpace's full pad must seal its underside")
        helper.assertFalse(SealableBlocks.seals(helper.level, pos, Direction.UP), "The pad must pass air above it")
        helper.setBlock(bottom, GsMachines.ADVANCED_LANDING_PAD_PART.get())
        helper.assertTrue(Direction.entries.none { SealableBlocks.seals(helper.level, pos, it) },
            "GalaxySpace's filler parts must retain their permeable sides")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 400)
    @JvmStatic
    fun restoredUnpoweredSealerClearsPressure(helper: GameTestHelper) {
        helper.room(BlockPos(2, 1, 2), BlockPos(6, 5, 6))
        val pos = BlockPos(4, 1, 4)
        helper.setBlock(pos, CoreMachines.OXYGEN_SEALER.get())
        val sealer = helper.getBlockEntity<OxygenSealer>(pos)
        sealer.sealed = true
        for (air in BlockPos.betweenClosed(BlockPos(3, 2, 3), BlockPos(5, 4, 5))) {
            helper.level.setBlock(helper.absolutePos(air), CoreTechnical.BREATHABLE_AIR.get().defaultBlockState(),
                Block.UPDATE_CLIENTS or Block.UPDATE_KNOWN_SHAPE)
        }
        helper.succeedWhen {
            helper.assertFalse(sealer.sealed, "An unpowered restored sealer must lose its seal")
            helper.assertTrue(helper.getBlockState(BlockPos(4, 3, 4)).`is`(Blocks.AIR), "Persisted pressure must clear even before a room record is rebuilt")
        }
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 400)
    @JvmStatic
    fun detectorSignalsOnlyBesideBreathableAir(helper: GameTestHelper) {
        val pos = BlockPos(5, 3, 5)
        Direction.entries.forEach { helper.setBlock(pos.relative(it), Blocks.STONE) }
        helper.setBlock(pos, CoreMachines.OXYGEN_DETECTOR.get())
        helper.startSequence().thenWaitUntil {
            helper.assertTrue(helper.getBlockState(pos).getSignal(helper.level, helper.absolutePos(pos), Direction.UP) == 0,
                "A detector surrounded by stone must be off")
        }.thenExecute { helper.setBlock(pos.east(), CoreTechnical.BREATHABLE_AIR.get()) }.thenWaitUntil {
            val state = helper.getBlockState(pos)
            helper.assertTrue(state.getValue(OxygenDetectorBlock.ACTIVE) && state.getSignal(helper.level, helper.absolutePos(pos), Direction.UP) == 15,
                "Breathable adjacent air must power the detector")
        }.thenExecute { helper.setBlock(pos.east(), Blocks.STONE) }.thenWaitUntil {
            helper.assertTrue(helper.getBlockState(pos).getSignal(helper.level, helper.absolutePos(pos), Direction.UP) == 0,
                "Blocking breathable air must turn the detector off")
        }.thenSucceed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun detectorScreenInvertsTheSignal(helper: GameTestHelper) {
        val pos = BlockPos(5, 3, 5)
        Direction.entries.forEach { helper.setBlock(pos.relative(it), Blocks.STONE) }
        helper.setBlock(pos, CoreMachines.OXYGEN_DETECTOR.get())
        val player = AdminGameTests.mockPlayer(helper)
        val menu = OxygenDetectorMenu(0, player.inventory, helper.absolutePos(pos))
        fun signal() = helper.getBlockState(pos).getSignal(helper.level, helper.absolutePos(pos), Direction.UP)
        helper.assertTrue(signal() == 0 && !menu.powered, "A detector without air must start off")
        helper.assertTrue(menu.clickMenuButton(player, OxygenDetectorMenu.INVERT_BUTTON), "The invert button must be accepted")
        menu.broadcastChanges()
        helper.assertTrue(signal() == 15 && menu.inverted && menu.powered, "An inverted detector without air must power redstone")
        player.moveTo(helper.absoluteVec(Vec3(8.5, 2.0, 8.5)).add(0.0, 0.0, 20.0))
        helper.assertFalse(menu.clickMenuButton(player, OxygenDetectorMenu.INVERT_BUTTON), "A distant player must not toggle the detector")
        player.moveTo(helper.absoluteVec(Vec3(8.5, 2.0, 8.5)))
        menu.clickMenuButton(player, OxygenDetectorMenu.INVERT_BUTTON)
        helper.assertTrue(signal() == 0, "Toggling again must restore the plain signal")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 400)
    @JvmStatic
    fun airLockOpensAndClosesOnRedstone(helper: GameTestHelper) {
        for (x in 3..7) for (y in 2..6) if (x == 3 || x == 7 || y == 2 || y == 6) helper.setBlock(x, y, 5, CoreMachines.AIR_LOCK_FRAME.get())
        val controllerPos = BlockPos(3, 3, 5)
        helper.setBlock(controllerPos, CoreMachines.AIR_LOCK_CONTROLLER.get())
        val controller = helper.getBlockEntity<AirLockController>(controllerPos)
        controller.redstoneActivation = true
        controller.playerDistanceActivation = false
        controller.invertSelection = true
        val center = BlockPos(5, 4, 5)
        helper.startSequence().thenExecute { helper.setBlock(controllerPos.west(), Blocks.REDSTONE_BLOCK) }.thenWaitUntil {
            helper.assertTrue(controller.active && helper.getBlockState(center).block is AirLockSealBlock, "An active controller must fill the rectangle")
            helper.assertTrue(helper.getBlockState(center).getValue(AirLockSealBlock.CONNECTION) == SealConnection.Z,
                "An upright frame across z must seal with upright seals")
        }.thenExecute { helper.setBlock(controllerPos.west(), Blocks.AIR) }.thenWaitUntil {
            helper.assertTrue(!controller.active && helper.getBlockState(center).isAir, "Ending the condition must clear the opening")
        }.thenSucceed()
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 400)
    @JvmStatic
    fun airLockOpensWhenItsFrameBreaks(helper: GameTestHelper) {
        for (x in 3..7) for (y in 2..6) if (x == 3 || x == 7 || y == 2 || y == 6) helper.setBlock(x, y, 5, CoreMachines.AIR_LOCK_FRAME.get())
        val controllerPos = BlockPos(3, 3, 5)
        helper.setBlock(controllerPos, CoreMachines.AIR_LOCK_CONTROLLER.get())
        helper.getBlockEntity<AirLockController>(controllerPos).playerDistanceActivation = false
        val center = BlockPos(5, 4, 5)
        helper.startSequence().thenWaitUntil {
            helper.assertTrue(helper.getBlockState(center).block is AirLockSealBlock, "A complete frame must close")
        }.thenExecute { helper.setBlock(7, 6, 5, Blocks.AIR) }.thenWaitUntil {
            helper.assertTrue(helper.getBlockState(center).isAir, "A broken frame must open")
        }.thenSucceed()
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 400)
    @JvmStatic
    fun horizontalAirLockSurvivesReloadAndClearsOnBreak(helper: GameTestHelper) {
        for (x in 3..7) for (z in 3..7) if (x == 3 || x == 7 || z == 3 || z == 7) helper.setBlock(x, 3, z, CoreMachines.AIR_LOCK_FRAME.get())
        val pos = BlockPos(3, 3, 5)
        helper.setBlock(pos, CoreMachines.AIR_LOCK_CONTROLLER.get())
        val controller = helper.getBlockEntity<AirLockController>(pos)
        controller.playerDistanceActivation = false
        val center = BlockPos(5, 3, 5)
        helper.startSequence().thenWaitUntil {
            helper.assertTrue(helper.getBlockState(center).block is AirLockSealBlock, "A flat rectangle must be found and close without any setting")
            helper.assertTrue(helper.getBlockState(center).getValue(AirLockSealBlock.CONNECTION) == SealConnection.FLAT, "A flat frame must seal flat")
        }.thenExecute {
            val saved = controller.saveWithoutMetadata(helper.level.registryAccess())
            controller.loadWithComponents(saved, helper.level.registryAccess())
            helper.setBlock(pos, Blocks.AIR)
        }.thenWaitUntil {
            helper.assertTrue(helper.getBlockState(center).isAir, "Breaking a restored controller must remove its seals")
        }.thenSucceed()
    }

    private fun oxygen(amount: Int) = FluidStack(SpaceFluids.OXYGEN.source, amount)

    private fun GameTestHelper.sealer(pos: BlockPos): OxygenSealer {
        setBlock(pos, CoreMachines.OXYGEN_SEALER.get())
        return getBlockEntity<OxygenSealer>(pos).apply {
            energy.stored = energy.capacity
            fluidTank.fill(oxygen(fluidTank.capacity), FluidAction.EXECUTE)
        }
    }

    private fun GameTestHelper.room(min: BlockPos, max: BlockPos) {
        for (pos in BlockPos.betweenClosed(min, max)) {
            val wall = pos.x == min.x || pos.x == max.x || pos.y == min.y || pos.y == max.y || pos.z == min.z || pos.z == max.z
            setBlock(pos, if (wall) Blocks.STONE else Blocks.AIR)
        }
    }
}
