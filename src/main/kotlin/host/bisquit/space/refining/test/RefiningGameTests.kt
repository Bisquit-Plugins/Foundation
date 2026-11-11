package host.bisquit.space.refining.test

import host.bisquit.space.BisquitSpace
import host.bisquit.space.content.core.blocks.CoreMachines
import host.bisquit.space.content.mars.MarsTerrain
import host.bisquit.space.content.mars.MarsBlocks
import host.bisquit.space.core.test.CoreGameTests
import host.bisquit.space.fluid.CanisterItem
import host.bisquit.space.fluid.SpaceFluids
import host.bisquit.space.machine.Face
import host.bisquit.space.refining.FuelLoader
import host.bisquit.space.refining.GasLiquefier
import host.bisquit.space.refining.MethaneSynthesizer
import host.bisquit.space.refining.Refinery
import host.bisquit.space.refining.Terraformer
import host.bisquit.space.refining.WaterElectrolyzer
import host.bisquit.space.rocket.LandingPadBlockEntity
import host.bisquit.space.rocket.PadKind
import host.bisquit.space.rocket.RocketFeature
import net.minecraft.core.BlockPos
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

@GameTestHolder(BisquitSpace.ID)
@PrefixGameTestTemplate(false)
object RefiningGameTests {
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
            helper.assertTrue(machine.liquidTank.fluid.fluid.isSame(SpaceFluids.LIQUID_METHANE.source.get()), "Methane must produce liquid methane")
            helper.assertTrue(machine.gasTank.fluidAmount + machine.liquidTank.fluidAmount * 2 == 60, "Liquefaction must use two gas per liquid")
            helper.assertTrue(machine.energy.stored < machine.energy.capacity, "Liquefaction must consume energy")
        }
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 200)
    @JvmStatic
    fun liquefierSeparatesAtmosphereIntoTwoOutputs(helper: GameTestHelper) {
        val pos = BlockPos(4, 2, 4)
        helper.setBlock(pos, MarsBlocks.GAS_LIQUEFIER.get())
        val machine = helper.getBlockEntity<GasLiquefier>(pos)
        machine.energy.stored = machine.energy.capacity
        machine.inventory[1] = item("atmospheric_valve")
        helper.succeedWhen {
            helper.assertTrue(machine.liquidTank.fluidAmount > 0 && machine.liquidTank2.fluidAmount > 0, "Atmospheric valve must collect air and liquefy two constituents separately")
            val fluids = setOf(machine.liquidTank.fluid.fluid, machine.liquidTank2.fluid.fluid)
            helper.assertTrue(fluids == setOf(SpaceFluids.LIQUID_NITROGEN.source.get(), SpaceFluids.LIQUID_OXYGEN.source.get()), "Overworld air must yield nitrogen and oxygen")
            val output = requireNotNull(machine.fluidsFor(Face.RIGHT.of(machine.facing)))
            helper.assertTrue(output.tanks == 2, "Shared output side must enumerate both liquid tanks")
            val before = machine.liquidTank2.fluidAmount
            helper.assertTrue(output.drain(machine.liquidTank2.fluid.copyWithAmount(1), FluidAction.SIMULATE).amount == 1, "Fluid-specific draining must select the second output tank")
            helper.assertTrue(machine.liquidTank2.fluidAmount == before, "Simulated shared-side draining must preserve fluid")
        }
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 100)
    @JvmStatic
    fun liquefierDispensesMethaneCondensateIntoFuelCanister(helper: GameTestHelper) {
        val pos = BlockPos(4, 2, 4)
        helper.setBlock(pos, MarsBlocks.GAS_LIQUEFIER.get())
        val machine = helper.getBlockEntity<GasLiquefier>(pos)
        machine.liquidTank.fill(FluidStack(SpaceFluids.LIQUID_METHANE.source, 1000), FluidAction.EXECUTE)
        machine.inventory[2] = CanisterItem.emptyCanister()
        helper.succeedWhen {
            val contents = requireNotNull(machine.inventory[2].getCapability(Capabilities.FluidHandler.ITEM)).getFluidInTank(0)
            helper.assertTrue(machine.liquidTank.isEmpty && contents.amount == 1000, "Liquid methane must fill the legacy fuel-canister output without losing fluid")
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
            helper.assertTrue(machine.hydrogenTank.fluidAmount + machine.methaneTank.fluidAmount * 8 == 160, "Synthesis must consume eight hydrogen per methane")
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
            helper.assertTrue(machine.fluidTank.fluidAmount < 2000 && machine.energy.stored < machine.energy.capacity, "Terraforming must consume water and power")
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
        helper.assertTrue(machine.waterTank.fluidAmount == 1000 && machine.oxygenTank.fluidAmount == 2000 && machine.hydrogenTank.fluidAmount == 4000, "All three tanks must retain independent contents after reload")
        val handler = requireNotNull(helper.level.getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(pos), null))
        helper.assertTrue(handler.tanks == 3, "Unsided capability must enumerate all tanks")
        helper.assertTrue(handler.drain(FluidStack(SpaceFluids.HYDROGEN.source, 100), FluidAction.SIMULATE).amount == 100, "Fluid-specific simulation must find the correct tank")
        helper.assertTrue(machine.hydrogenTank.fluidAmount == 4000, "Simulation must preserve fluid")
        helper.assertTrue(machine.fluidsFor(Face.TOP.of(machine.facing)) == null, "Unconnected sides must not expose fluid")
        helper.succeed()
    }

    private fun item(id: String) = ItemStack(BuiltInRegistries.ITEM.get(BisquitSpace.id(id)))
}
