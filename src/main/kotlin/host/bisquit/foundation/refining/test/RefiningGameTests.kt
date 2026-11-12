package host.bisquit.foundation.refining.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.core.blocks.CoreMachines
import host.bisquit.foundation.content.mars.MarsBlocks
import host.bisquit.foundation.content.mars.MarsTerrain
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.fluid.CanisterItem
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.machine.Face
import host.bisquit.foundation.refining.FuelLoader
import host.bisquit.foundation.refining.GasLiquefier
import host.bisquit.foundation.refining.MethaneSynthesizer
import host.bisquit.foundation.refining.Refinery
import host.bisquit.foundation.refining.Terraformer
import host.bisquit.foundation.refining.WaterElectrolyzer
import host.bisquit.foundation.rocket.LandingPadBlockEntity
import host.bisquit.foundation.rocket.PadKind
import host.bisquit.foundation.rocket.RocketFeature
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.material.Fluids
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object RefiningGameTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun loaderWaitsForScanAndChargesForPreviousLoad(helper: GameTestHelper) {
        val center = BlockPos(7, 2, 7)
        PadKind.STANDARD.area(center).forEach { helper.setBlock(it, PadKind.STANDARD.single) }
        val rocket = requireNotNull(RocketFeature.rocket.get().create(helper.level))
        val absolute = helper.absolutePos(center)
        rocket.setPos(absolute.x + .5, absolute.y + .2, absolute.z + .5)
        helper.level.addFreshEntity(rocket)
        helper.setBlock(center.east(2), CoreMachines.FUEL_LOADER.get())
        val loader = helper.getBlockEntity<FuelLoader>(center.east(2))
        loader.energy.stored = loader.energy.capacity
        loader.fluidTank.fill(FluidStack(SpaceFluids.FUEL.source, 1000), FluidAction.EXECUTE)
        repeat(99) { loader.serverTick() }
        helper.assertTrue(rocket.fuelTank.isEmpty, "A newly placed loader must wait for its hundredth tick scan")
        loader.serverTick()
        helper.assertTrue(rocket.fuelTank.fluidAmount == 2 && loader.loadedFuel, "The scan must attach and load the receiver")
        rocket.fuelTank.fill(FluidStack(SpaceFluids.FUEL.source, rocket.fuelTank.capacity), FluidAction.EXECUTE)
        val before = loader.energy.stored
        loader.serverTick()
        helper.assertTrue(before - loader.energy.stored == loader.energyUsage && !loader.loadedFuel,
            "A now-full receiver must still charge for the previous successful load")
        val stopped = loader.energy.stored
        loader.serverTick()
        helper.assertTrue(loader.energy.stored == stopped, "An unsuccessful previous load must not draw normal power")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun refineryCombinesOilAliases(helper: GameTestHelper) {
        val pos = BlockPos(4, 2, 4)
        helper.setBlock(pos, CoreMachines.REFINERY.get())
        val machine = helper.getBlockEntity<Refinery>(pos)
        machine.oilTank.fill(FluidStack(SpaceFluids.OIL_GC.source, 400), FluidAction.EXECUTE)
        helper.assertTrue(machine.oilTank.fill(FluidStack(SpaceFluids.OIL.source, 600), FluidAction.EXECUTE) == 600,
            "Both oil aliases must share a refinery tank")
        helper.assertTrue(machine.oilTank.fluidAmount == 1000, "Normalizing oil must conserve its amount")
        machine.oilTank.fluid = FluidStack(SpaceFluids.OIL_GC.source, 1000)
        machine.fuelTank.fluid = FluidStack(SpaceFluids.FUEL_GC.source, 200)
        val saved = machine.saveWithoutMetadata(helper.level.registryAccess())
        machine.loadWithComponents(saved, helper.level.registryAccess())
        helper.assertTrue(machine.oilTank.fluid.fluid.isSame(SpaceFluids.OIL.source.get()) &&
            machine.fuelTank.fluid.fluid.isSame(SpaceFluids.FUEL.source.get()), "Saved oil and fuel aliases must normalize on reload")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun loaderCyclesAndSavesFluidAndEnergySides(helper: GameTestHelper) {
        val pos = BlockPos(4, 2, 4)
        helper.setBlock(pos, CoreMachines.FUEL_LOADER.get())
        val machine = helper.getBlockEntity<FuelLoader>(pos)
        machine.cyclePowerSides()
        helper.assertTrue(machine.energyInput == Face.BACK && machine.fluidInputs == setOf(Face.RIGHT),
            "First side change must move power to the rear and retain the right fluid input")
        val saved = machine.saveWithoutMetadata(helper.level.registryAccess())
        machine.cyclePowerSides()
        machine.loadWithComponents(saved, helper.level.registryAccess())
        helper.assertTrue(machine.energyInput == Face.BACK && machine.fluidInputs == setOf(Face.RIGHT),
            "Side choices must survive saving and loading")
        repeat(5) { machine.cyclePowerSides() }
        helper.assertTrue(machine.energyInput == Face.LEFT && machine.fluidInputs == setOf(Face.RIGHT),
            "Six side changes must return to the default pair")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 200)
    @JvmStatic
    fun refineryDrainsCanisterAndRefinesOnPower(helper: GameTestHelper) {
        val pos = BlockPos(4, 2, 4)
        helper.setBlock(pos, CoreMachines.REFINERY.get())
        val refinery = helper.getBlockEntity<Refinery>(pos)
        refinery.energy.stored = refinery.energy.capacity
        refinery.inventory[1] = item("oil_canister")
        helper.succeedWhen {
            helper.assertTrue(refinery.fuelTank.fluidAmount > 0, "Powered refinery must make fuel")
            helper.assertTrue(refinery.energy.stored < refinery.energy.capacity, "Refining must consume energy")
            helper.assertTrue(CanisterItem.fillFraction(refinery.inventory[1]) == 0f, "Oil canister must empty into the input tank")
            helper.assertTrue(refinery.oilTank.fluidAmount + refinery.fuelTank.fluidAmount == CanisterItem.CAPACITY, "Refining must conserve fluid one to one")
        }
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 200)
    @JvmStatic
    fun loaderFuelsRocketThroughAssembledPad(helper: GameTestHelper) {
        val center = BlockPos(7, 2, 7)
        PadKind.STANDARD.area(center).forEach { helper.setBlock(it, PadKind.STANDARD.single) }
        val rocket = requireNotNull(RocketFeature.rocket.get().create(helper.level))
        val absolute = helper.absolutePos(center)
        rocket.setPos(absolute.x + .5, absolute.y + .2, absolute.z + .5)
        helper.level.addFreshEntity(rocket)
        val loaderPos = center.east(2)
        helper.setBlock(loaderPos, CoreMachines.FUEL_LOADER.get())
        val loader = helper.getBlockEntity<FuelLoader>(loaderPos)
        loader.energy.stored = loader.energy.capacity
        loader.fluidTank.fill(FluidStack(SpaceFluids.FUEL.source, 1000), FluidAction.EXECUTE)
        helper.succeedWhen {
            helper.assertTrue(helper.getBlockEntity<LandingPadBlockEntity>(center).dockedRocket === rocket, "Rocket must remain docked on the full pad")
            helper.assertTrue(rocket.fuelTank.fluidAmount > 0, "Loader beside a pad part must fill the docked rocket")
            helper.assertTrue(loader.fluidTank.fluidAmount + rocket.fuelTank.fluidAmount == 1000, "Loading must conserve fuel")
            helper.assertTrue(loader.energy.stored < loader.energy.capacity, "Loading must consume energy")
        }
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 200)
    @JvmStatic
    fun liquefierCondensesMethane(helper: GameTestHelper) {
        val pos = BlockPos(4, 2, 4)
        helper.setBlock(pos, MarsBlocks.GAS_LIQUEFIER.get())
        val machine = helper.getBlockEntity<GasLiquefier>(pos)
        machine.energy.stored = machine.energy.capacity
        machine.gasTank.fill(FluidStack(SpaceFluids.METHANE.source, 60), FluidAction.EXECUTE)
        helper.succeedWhen {
            helper.assertTrue(machine.liquidTank.fluidAmount > 0, "Liquefier must condense methane")
            helper.assertTrue(machine.liquidTank.fluid.fluid.isSame(SpaceFluids.FUEL.source.get()), "Methane must condense directly into rocket fuel")
            helper.assertTrue(machine.gasTank.fluidAmount + machine.liquidTank.fluidAmount * 2 == 60, "Liquefaction must use two gas per liquid")
            helper.assertTrue(machine.energy.stored < machine.energy.capacity, "Liquefaction must consume energy")
        }
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 200)
    @JvmStatic
    fun liquefierKeepsOneAtmosphericProductAtATime(helper: GameTestHelper) {
        val pos = BlockPos(4, 2, 4)
        helper.setBlock(pos, MarsBlocks.GAS_LIQUEFIER.get())
        val machine = helper.getBlockEntity<GasLiquefier>(pos)
        machine.energy.stored = machine.energy.capacity
        machine.inventory[1] = item("atmospheric_valve")
        helper.succeedWhen {
            helper.assertTrue(machine.liquidTank.fluidAmount > 0, "Atmospheric valve must collect and condense air")
            helper.assertTrue(machine.liquidTank.fluid.fluid.isSame(SpaceFluids.LIQUID_NITROGEN.source.get()),
                "The first atmospheric constituent must claim the single liquid tank")
            val output = requireNotNull(machine.fluidsFor(Face.RIGHT.of(machine.facing)))
            helper.assertTrue(output.tanks == 1, "The output side must expose exactly one tank")
            helper.assertTrue(output.drain(FluidStack(SpaceFluids.LIQUID_OXYGEN.source, 1), FluidAction.SIMULATE).isEmpty,
                "A second constituent must not mix with the stored product")
        }
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun liquefierTopAcceptsOnlyBatteryAndShiftClickRoutesContainers(helper: GameTestHelper) {
        val pos = BlockPos(4, 2, 4)
        helper.setBlock(pos, MarsBlocks.GAS_LIQUEFIER.get())
        val machine = helper.getBlockEntity<GasLiquefier>(pos)
        val top = requireNotNull(machine.itemsFor(Direction.UP))
        helper.assertTrue(top.slots == 1 && !top.insertItem(0, CanisterItem.emptyCanister(), false).isEmpty,
            "Top automation must not access fluid-container slots")
        helper.assertTrue(machine.insertionOrder(CanisterItem.emptyCanister()) == listOf(2),
            "An empty canister must shift-click into the liquid output")
        helper.assertTrue(machine.insertionOrder(item("methane_canister")) == listOf(1),
            "A filled gas canister must shift-click into the gas input")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 100)
    @JvmStatic
    fun liquefierDispensesMethaneCondensateIntoFuelCanister(helper: GameTestHelper) {
        val pos = BlockPos(4, 2, 4)
        helper.setBlock(pos, MarsBlocks.GAS_LIQUEFIER.get())
        val machine = helper.getBlockEntity<GasLiquefier>(pos)
        machine.liquidTank.fill(FluidStack(SpaceFluids.FUEL.source, 1000), FluidAction.EXECUTE)
        machine.inventory[2] = CanisterItem.emptyCanister()
        helper.succeedWhen {
            val contents = requireNotNull(machine.inventory[2].getCapability(Capabilities.FluidHandler.ITEM)).getFluidInTank(0)
            helper.assertTrue(machine.liquidTank.isEmpty && contents.amount == 1000,
                "Liquid methane must fill the legacy fuel-canister output without losing fluid")
            helper.assertTrue(contents.fluid.isSame(SpaceFluids.FUEL.source.get()), "Methane condensate in a legacy canister must be usable as rocket fuel")
        }
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 200)
    @JvmStatic
    fun synthesizerUsesHydrogenAndCarbonFragments(helper: GameTestHelper) {
        val pos = BlockPos(4, 2, 4)
        helper.setBlock(pos, MarsBlocks.METHANE_SYNTHESIZER.get())
        val machine = helper.getBlockEntity<MethaneSynthesizer>(pos)
        machine.energy.stored = machine.energy.capacity
        machine.hydrogenTank.fill(FluidStack(SpaceFluids.HYDROGEN.source, 160), FluidAction.EXECUTE)
        machine.inventory[3] = item("carbon_fragments")
        helper.succeedWhen {
            helper.assertTrue(machine.methaneTank.fluidAmount > 0 && machine.inventory[3].isEmpty, "Synthesizer must consume carbon and produce methane")
            helper.assertTrue(machine.hydrogenTank.fluidAmount + machine.methaneTank.fluidAmount * 8 == 160,
                "Synthesis must consume eight hydrogen per methane")
            helper.assertTrue(machine.carbonPartial > 0, "A carbon fragment must support multiple processing cycles")
        }
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 200)
    @JvmStatic
    fun electrolyzerSplitsWaterAndSeparatesOutputSides(helper: GameTestHelper) {
        val pos = BlockPos(4, 2, 4)
        helper.setBlock(pos, MarsBlocks.ELECTROLYZER.get())
        val machine = helper.getBlockEntity<WaterElectrolyzer>(pos)
        machine.energy.stored = machine.energy.capacity
        machine.inventory[1] = ItemStack(Items.WATER_BUCKET)
        helper.succeedWhen {
            val oxygen = machine.oxygenTank.fluidAmount
            helper.assertTrue(oxygen > 0 && machine.hydrogenTank.fluidAmount == oxygen * 2, "Electrolysis must produce oxygen and twice as much hydrogen")
            helper.assertTrue(machine.waterTank.fluidAmount + oxygen / 2 == 1000, "Each water must yield two oxygen and four hydrogen")
            helper.assertTrue(machine.inventory[1].`is`(Items.BUCKET), "Water bucket must return an empty bucket")
            val oxygenSide = requireNotNull(machine.fluidsFor(Face.BACK.of(machine.facing)))
            val hydrogenSide = requireNotNull(machine.fluidsFor(Face.RIGHT.of(machine.facing)))
            helper.assertTrue(oxygenSide.getFluidInTank(0).fluid.isSame(SpaceFluids.OXYGEN.source.get()), "Rear side must expose oxygen only")
            helper.assertTrue(hydrogenSide.getFluidInTank(0).fluid.isSame(SpaceFluids.HYDROGEN.source.get()), "Right side must expose hydrogen only")
            helper.assertTrue(oxygenSide.fill(FluidStack(SpaceFluids.OXYGEN.source, 1), FluidAction.SIMULATE) == 0, "Output sides must reject insertion")
        }
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 400)
    @JvmStatic
    fun terraformerGrowsBubbleAndGreensMarsSurface(helper: GameTestHelper) {
        val pos = BlockPos(7, 3, 7)
        val surface = pos.east().below()
        helper.setBlock(pos, MarsBlocks.TERRAFORMER.get())
        helper.setBlock(surface, MarsTerrain.SURFACE.get())
        val machine = helper.getBlockEntity<Terraformer>(pos)
        machine.energy.stored = machine.energy.capacity
        machine.fluidTank.fill(FluidStack(Fluids.WATER, 2000), FluidAction.EXECUTE)
        machine.inventory[2] = ItemStack(Items.BONE_MEAL)
        machine.inventory[10] = ItemStack(Items.WHEAT_SEEDS)
        helper.succeedWhen {
            helper.assertTrue(helper.getBlockState(surface).`is`(Blocks.GRASS_BLOCK), "Terraformer must turn exposed Mars surface into grass inside its bubble")
            helper.assertTrue(machine.radius == Terraformer.MAX_RADIUS, "Terraforming must wait for the full bubble")
            helper.assertTrue(machine.fluidTank.fluidAmount < 2000 && machine.energy.stored < machine.energy.capacity,
                "Terraforming must consume water and power")
        }
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun multipleTanksPersistAndRestrictCapabilities(helper: GameTestHelper) {
        val pos = BlockPos(4, 2, 4)
        helper.setBlock(pos, MarsBlocks.ELECTROLYZER.get())
        val machine = helper.getBlockEntity<WaterElectrolyzer>(pos)
        machine.waterTank.fill(FluidStack(Fluids.WATER, 1000), FluidAction.EXECUTE)
        machine.oxygenTank.fill(FluidStack(SpaceFluids.OXYGEN.source, 2000), FluidAction.EXECUTE)
        machine.hydrogenTank.fill(FluidStack(SpaceFluids.HYDROGEN.source, 4000), FluidAction.EXECUTE)
        val saved = machine.saveWithoutMetadata(helper.level.registryAccess())
        machine.fluidPorts.forEach { it.tank.fluid = FluidStack.EMPTY }
        machine.loadWithComponents(saved, helper.level.registryAccess())
        helper.assertTrue(machine.waterTank.fluidAmount == 1000 && machine.oxygenTank.fluidAmount == 2000 && machine.hydrogenTank.fluidAmount == 4000,
            "All three tanks must retain independent contents after reload")
        @Suppress("TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS")
        val handler = requireNotNull(helper.level.getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(pos), null))
        helper.assertTrue(handler.tanks == 3, "Unsided capability must enumerate all tanks")
        helper.assertTrue(handler.drain(FluidStack(SpaceFluids.HYDROGEN.source, 100), FluidAction.SIMULATE).amount == 100,
            "Fluid-specific simulation must find the correct tank")
        helper.assertTrue(machine.hydrogenTank.fluidAmount == 4000, "Simulation must preserve fluid")
        helper.assertTrue(machine.fluidsFor(Face.TOP.of(machine.facing)) == null, "Unconnected sides must not expose fluid")
        helper.succeed()
    }

    private fun item(id: String) = ItemStack(BuiltInRegistries.ITEM.get(Foundation.id(id)))
}
