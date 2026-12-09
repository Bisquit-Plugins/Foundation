package host.bisquit.foundation.gsmachine.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.gs.blocks.GsMachines
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.fluid.CanisterItem
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.gsmachine.*
import host.bisquit.foundation.machine.Face
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import host.bisquit.foundation.core.test.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.material.Fluids
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.fluids.FluidStack
import host.bisquit.foundation.fluid.fluidHandler
import host.bisquit.foundation.machine.simulate
import host.bisquit.foundation.machine.transact
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.util.ProblemReporter
import net.minecraft.world.level.storage.TagValueInput
import net.neoforged.neoforge.transfer.ResourceHandler
import net.neoforged.neoforge.transfer.ResourceHandlerUtil
import net.neoforged.neoforge.transfer.fluid.FluidResource
import net.neoforged.neoforge.transfer.fluid.FluidUtil

object GsFluidGameTests {
    private val POS = BlockPos(7, 2, 7)

    private fun ResourceHandler<FluidResource>.fill(stack: FluidStack, simulate: Boolean = false) =
        if (simulate) simulate { insert(FluidResource.of(stack), stack.amount, it) } else transact { insert(FluidResource.of(stack), stack.amount, it) }

    private fun ResourceHandler<FluidResource>.drain(amount: Int, simulate: Boolean = false) =
        if (simulate) simulate { ResourceHandlerUtil.extractFirst(this, { true }, amount, it)?.amount ?: 0 }
        else ResourceHandlerUtil.extractFirst(this, { true }, amount, null)?.amount ?: 0

    @GameTest
    @JvmStatic
    fun generatorsUsePreviousHeatAndTileTickFuelPhase(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.FUEL_GENERATOR.get())
        val machine = helper.getBlockEntity(POS, FluidGeneratorBlockEntity::class.java)
        repeat(3) { machine.serverTick() }
        machine.fluidTank.fill(FluidStack(Fluids.LAVA, 20))
        machine.heat = 10f
        machine.serverTick()
        helper.assertTrue(machine.energy.stored == gj(9),
            "Generation must use heat from before this tick's warmup")
        helper.assertTrue(machine.fluidTank.fluidAmount == 20, "Fuel must wait for the tile's fifth tick")
        machine.serverTick()
        helper.assertTrue(machine.fluidTank.fluidAmount == 19, "Adding fuel must not restart the tile's burn phase")

        val gasPos = POS.east(2)
        helper.setBlock(gasPos, GsMachines.GAS_GENERATOR.get())
        val gas = helper.getBlockEntity(gasPos, FluidGeneratorBlockEntity::class.java)
        gas.fluidTank.fill(FluidStack(SpaceFluids.METHANE.source, 3))
        repeat(8) { gas.serverTick() }
        helper.assertTrue(gas.fluidTank.fluidAmount == 3 && gas.heat == 0f && gas.energy.stored == 0,
            "Exactly one gas batch must remain unburned")
        gas.fluidTank.fill(FluidStack(SpaceFluids.METHANE.source, 1))
        gas.serverTick()
        helper.assertTrue(gas.energy.stored == 0 && gas.heat > 0f, "Fresh gas must warm up before generating")
        gas.serverTick()
        helper.assertTrue(gas.energy.stored > 0, "The next tick must generate from the previous heat")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun everyLegacyFluidRecipeLoads(helper: GameTestHelper) {
        for (id in fluidRecipeIds) {
            val recipe = helper.level.recipeAccess().byKey(ResourceKey.create(Registries.RECIPE, Foundation.id(id))).orElseThrow().value()
            val type = when (id.substringBefore('/')) {
                "generator_fuel" -> GsFluidRecipes.GENERATOR_FUEL.get()
                "liquid_extracting" -> GsFluidRecipes.LIQUID_EXTRACTING.get()
                else -> GsFluidRecipes.LIQUID_SEPARATING.get()
            }
            helper.assertTrue(recipe.type === type, "$id must load with its registered recipe type")
        }
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun fuelGeneratorBurnsListedFuelAndRejectsWater(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.FUEL_GENERATOR.get())
        val machine = helper.getBlockEntity(POS, FluidGeneratorBlockEntity::class.java)
        val input = checkNotNull(helper.level.getCapability(Capabilities.Fluid.BLOCK, machine.blockPos, Face.LEFT.of(machine.facing)))
        helper.assertTrue(input.fill(FluidStack(Fluids.WATER, 1000)) == 0, "Water is not a listed generator fuel")
        helper.assertTrue(input.fill(FluidStack(SpaceFluids.FUEL_GC.source, 1000), simulate = true) == 1000,
            "The fuel recipe must also accept Galacticraft's historical fuel id")
        helper.assertTrue(input.fill(FluidStack(SpaceFluids.OIL_GC.source, 1000), simulate = true) == 1000,
            "The oil recipe must also accept Galacticraft's historical oil id")
        machine.inventory[0] = ItemStack(Items.LAVA_BUCKET)
        repeat(60) { machine.serverTick() }
        helper.assertTrue(machine.energy.stored > 0, "Listed lava fuel must generate power")
        helper.assertTrue(machine.fluidTank.fluidAmount in 1..999, "Lava must move out of its bucket and be consumed")
        helper.assertTrue(machine.inventory[0].`is`(Items.BUCKET), "The empty lava bucket must be returned")
        val power = checkNotNull(helper.level.getCapability(Capabilities.Energy.BLOCK, machine.blockPos, Face.RIGHT.of(machine.facing)))
        helper.assertTrue(transact { power.insert(1000, it) } == 0 && transact { power.extract(1000, it) } > 0, "The power side must only supply energy")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun gasGeneratorBurnsListedGasAndRejectsOxygen(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.GAS_GENERATOR.get())
        val machine = helper.getBlockEntity(POS, FluidGeneratorBlockEntity::class.java)
        val input = checkNotNull(helper.level.getCapability(Capabilities.Fluid.BLOCK, machine.blockPos, Face.LEFT.of(machine.facing)))
        helper.assertTrue(input.fill(FluidStack(SpaceFluids.OXYGEN.source, 1000)) == 0, "Oxygen is not a listed generator gas")
        helper.assertTrue(input.fill(FluidStack(Fluids.LAVA, 1000)) == 0, "Liquid fuels do not belong in a gas generator")
        machine.inventory[0] = ItemStack(item("methane_canister"))
        repeat(40) { machine.serverTick() }
        helper.assertTrue(machine.energy.stored > 0, "Listed methane must generate energy")
        helper.assertTrue(machine.fluidTank.fluidAmount in 1..999, "Methane must leave the canister and be consumed")
        helper.assertTrue(CanisterItem.fillFraction(machine.inventory[0]) == 0f, "Draining must return an empty canister")
        machine.fluidTank.fluid = FluidStack.EMPTY
        machine.serverTick()
        val stopped = machine.energy.stored
        repeat(10) { machine.serverTick() }
        helper.assertTrue(machine.energy.stored == stopped && machine.generating == 0, "An empty generator must stop generating")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun collectorPumpsGasBlocksInsteadOfManufacturingAtmosphere(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.GAS_COLLECTOR.get())
        val machine = helper.getBlockEntity(POS, GasCollectorBlockEntity::class.java)
        val source = POS.offset(-2, 0, -2)
        helper.setBlock(source, requireNotNull(SpaceFluids.NATURAL_GAS.block).get())
        machine.collect()
        helper.assertTrue(machine.fluidTank.fluidAmount == 1000, "A collection cycle must gather one gas source bucket")
        helper.assertTrue(helper.getBlockState(source).isAir, "Collection must remove the gas source")
        repeat(100) { machine.collect() }
        helper.assertTrue(machine.fluidTank.fluidAmount == 1000, "An empty scan volume must not generate atmospheric gas")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun collectorScansPastLiquidsAndTakesOnlyWholeSources(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.GAS_COLLECTOR.get())
        val machine = helper.getBlockEntity(POS, GasCollectorBlockEntity::class.java)
        val gas = POS.offset(-1, 0, -2)
        helper.setBlock(POS.offset(-2, 0, -2), Blocks.WATER)
        helper.setBlock(gas, requireNotNull(SpaceFluids.NATURAL_GAS.block).get())
        machine.fluidTank.fluid = FluidStack(SpaceFluids.NATURAL_GAS.source, 4500)
        repeat(2) { machine.collect() }
        helper.assertTrue(machine.fluidTank.fluidAmount == 4500 && !helper.getBlockState(gas).isAir,
            "A source that does not fit whole must stay in the world")
        machine.fluidTank.fluid = FluidStack.EMPTY
        repeat(75) { machine.collect() }
        helper.assertTrue(machine.fluidTank.fluidAmount == 1000 && helper.getBlockState(gas).isAir,
            "The scan must move past a water source and come back to the gas")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun collectorNeedsPowerValveAndClearIntake(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.GAS_COLLECTOR.get())
        val machine = helper.getBlockEntity(POS, GasCollectorBlockEntity::class.java)
        val source = POS.offset(-2, 0, -2)
        helper.setBlock(source, requireNotNull(SpaceFluids.NATURAL_GAS.block).get())
        machine.energy.stored = machine.energy.capacity
        repeat(60) { machine.serverTick() }
        helper.assertTrue(machine.fluidTank.isEmpty, "A collector without an atmospheric valve cannot collect")
        machine.inventory[2] = ItemStack(item("atmospheric_valve"))
        helper.setBlock(POS.above(), Blocks.STONE)
        repeat(60) { machine.serverTick() }
        helper.assertTrue(machine.fluidTank.isEmpty, "A solid block above must obstruct the intake")
        helper.setBlock(POS.above(), Blocks.AIR)
        repeat(60) { machine.serverTick() }
        helper.assertTrue(machine.fluidTank.fluidAmount == 1000 && helper.getBlockState(source).isAir,
            "The powered machine must collect a gas source in its scan volume")
        machine.energy.stored = 0
        val stored = machine.fluidTank.fluidAmount
        repeat(60) { machine.serverTick() }
        helper.assertTrue(machine.fluidTank.fluidAmount == stored, "Collection must stop without power")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun extractorScansBelowAndFillsABucket(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.LIQUID_EXTRACTOR.get())
        val machine = helper.getBlockEntity(POS, LiquidExtractorBlockEntity::class.java)
        val source = POS.below()
        helper.setBlock(source, Blocks.WATER)
        helper.setBlock(POS.relative(machine.facing), Blocks.WATER)
        machine.energy.stored = machine.energy.capacity
        repeat(160) { machine.serverTick() }
        helper.assertTrue(machine.fluidTank.fluidAmount == 1000, "The source block must become one bucket of stored water")
        helper.assertTrue(helper.getBlockState(source).isAir, "Pumping must remove the source")
        helper.assertTrue(helper.getBlockState(POS.relative(machine.facing)).`is`(Blocks.WATER), "The extractor must leave sources beside it alone")
        machine.inventory[1] = ItemStack(Items.BUCKET)
        machine.serverTick()
        helper.assertTrue(machine.inventory[1].`is`(Items.WATER_BUCKET) && machine.fluidTank.isEmpty, "The container slot must drain the tank into a bucket")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun extractorUsesRenewableBlockRecipesAndFillsRemainingSpace(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.LIQUID_EXTRACTOR.get())
        val machine = helper.getBlockEntity(POS, LiquidExtractorBlockEntity::class.java)
        helper.setBlock(POS.offset(-1, -1, -1), Blocks.ICE)
        machine.energy.stored = machine.energy.capacity
        repeat(60) { machine.serverTick() }
        helper.assertTrue(machine.fluidTank.fluidAmount >= 100, "An ice recipe must extract water")
        helper.assertTrue(helper.getBlockState(POS.offset(-1, -1, -1)).`is`(Blocks.ICE), "Recipe source blocks remain renewable")
        machine.fluidTank.fluid = FluidStack(Fluids.WATER, 2999)
        repeat(300) { machine.serverTick() }
        helper.assertTrue(machine.fluidTank.fluidAmount == 3000, "A recipe must fill the remaining tank space")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun separatorSplitsAndRecombinesOnTheCorrectSides(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.LIQUID_SEPARATOR.get())
        val machine = helper.getBlockEntity(POS, LiquidSeparatorBlockEntity::class.java)
        val input = checkNotNull(helper.level.getCapability(Capabilities.Fluid.BLOCK, machine.blockPos, Direction.UP))
        input.fill(FluidStack(Fluids.WATER, 50))
        machine.energy.stored = machine.energy.capacity
        repeat(30) { machine.serverTick() }
        helper.assertTrue(machine.fluidTank.isEmpty, "Separation must consume the input")
        helper.assertTrue(machine.firstTank.fluidAmount == 100 && machine.firstTank.fluid.fluid === SpaceFluids.HYDROGEN.source.get(),
            "Water produces 100 mB hydrogen")
        helper.assertTrue(machine.secondTank.fluidAmount == 50 && machine.secondTank.fluid.fluid === SpaceFluids.OXYGEN.source.get(),
            "Water produces 50 mB oxygen")
        val first = checkNotNull(helper.level.getCapability(Capabilities.Fluid.BLOCK, machine.blockPos, Face.RIGHT.of(machine.facing)))
        helper.assertTrue(first.fill(FluidStack(SpaceFluids.HYDROGEN.source, 1)) == 0, "Output sides must not accept fluid")
        helper.assertTrue(first.drain(1, simulate = true) == 1, "The right output must expose the first tank")
        machine.toggleReverse()
        val reversed = checkNotNull(helper.level.getCapability(Capabilities.Fluid.BLOCK, machine.blockPos, Direction.UP))
        helper.assertTrue(reversed.fill(FluidStack(Fluids.WATER, 1)) == 0, "Reverse mode makes the top an output")
        repeat(30) { machine.serverTick() }
        helper.assertTrue(machine.fluidTank.fluidAmount == 50 && machine.firstTank.isEmpty && machine.secondTank.isEmpty,
            "Reverse mode must recombine both outputs")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun separatorPreservesAllTanksAndWaitsForBothOutputs(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.LIQUID_SEPARATOR.get())
        val machine = helper.getBlockEntity(POS, LiquidSeparatorBlockEntity::class.java)
        machine.fluidTank.fill(FluidStack(Fluids.WATER, 50))
        machine.firstTank.fill(FluidStack(SpaceFluids.HYDROGEN.source, 2999))
        machine.secondTank.fill(FluidStack(SpaceFluids.OXYGEN.source, 1))
        machine.energy.stored = machine.energy.capacity
        repeat(30) { machine.serverTick() }
        helper.assertTrue(machine.fluidTank.fluidAmount == 50 && machine.secondTank.fluidAmount == 1, "One blocked output must stop the whole recipe")
        val registries = helper.level.registryAccess()
        val tag = machine.saveWithoutMetadata(registries)
        machine.firstTank.fluid = FluidStack.EMPTY
        machine.secondTank.fluid = FluidStack.EMPTY
        machine.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag))
        helper.assertTrue(machine.firstTank.fluidAmount == 2999 && machine.secondTank.fluidAmount == 1, "Both extra tanks must survive saving and loading")
        helper.assertTrue(machine.fluidPorts.map { it.tank } == listOf(machine.fluidTank, machine.firstTank, machine.secondTank),
            "Every tank must be a port, so menus sync all three")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun recyclerStoresItsFluidResultAndWaitsForTankSpace(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.UNIVERSAL_RECYCLER.get())
        val machine = helper.getBlockEntity(POS, RecyclerBlockEntity::class.java)
        machine.inventory[1] = ItemStack(Items.PACKED_ICE, 2)
        machine.energy.stored = machine.energy.capacity
        repeat(130) { machine.serverTick() }
        helper.assertTrue(machine.fluidTank.fluidAmount == 500 && machine.inventory[1].count == 1, "Packed ice must produce its recipe's 500 mB water")
        machine.fluidTank.fluid = FluidStack(Fluids.WATER, 2999)
        repeat(140) { machine.serverTick() }
        helper.assertTrue(machine.fluidTank.fluidAmount == 2999 && machine.inventory[1].count == 1, "A full tank must retain the input and fluid")
        val output = checkNotNull(helper.level.getCapability(Capabilities.Fluid.BLOCK, machine.blockPos, Face.RIGHT.of(machine.facing)))
        helper.assertTrue(output.drain(1000) == 1000 && output.fill(FluidStack(Fluids.WATER, 1)) == 0,
            "The fluid side must only extract")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun recyclerPacksOxygenIntoItsLegacyCanister(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.UNIVERSAL_RECYCLER.get())
        val machine = helper.getBlockEntity(POS, RecyclerBlockEntity::class.java)
        machine.inventory[1] = ItemStack(item("oxygen_ice_crystal"))
        machine.energy.stored = machine.energy.capacity
        repeat(130) { machine.serverTick() }
        helper.assertTrue(machine.fluidTank.fluidAmount == 25, "An oxygen ice crystal produces 25 mB oxygen gas")
        machine.inventory[2] = CanisterItem.emptyCanister()
        machine.serverTick()
        val canister = FluidUtil.getStack(checkNotNull(machine.inventory[2].fluidHandler), 0)
        helper.assertTrue(canister.fluid === SpaceFluids.LIQUID_OXYGEN.source.get() && canister.amount == 25,
            "The legacy output slot must pack oxygen gas into a LOX canister one unit per mB")
        helper.assertTrue(machine.fluidTank.isEmpty, "Packing must consume the oxygen gas")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun hydroponicsConsumesWaterAndStopsWithoutIt(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.HYDROPONIC_BASE.get())
        helper.setBlock(POS.above(), GsMachines.HYDROPONIC_FARM.get())
        val machine = helper.getBlockEntity(POS, HydroponicBaseBlockEntity::class.java)
        machine.inventory[2] = ItemStack(Items.WHEAT_SEEDS)
        machine.energy.stored = machine.energy.capacity
        repeat(20) { machine.serverTick() }
        helper.assertTrue(machine.progress0 == 0, "Growth must stop without water")
        val input = checkNotNull(helper.level.getCapability(Capabilities.Fluid.BLOCK, machine.blockPos, Face.BACK.of(machine.facing)))
        helper.assertTrue(input.fill(FluidStack(Fluids.LAVA, 1000)) == 0, "Hydroponics only accepts water")
        input.fill(FluidStack(Fluids.WATER, 1000))
        repeat(20) { machine.serverTick() }
        helper.assertTrue(machine.progress0 > 0 && machine.water < 1000, "Growing must consume water")
        machine.water = 0
        repeat(20) { machine.serverTick() }
        helper.assertTrue(machine.progress0 == 0 && machine.inventory[3].isEmpty, "Running dry must stop growing without harvesting")
        helper.assertTrue(helper.getBlockEntity(POS.above(), HydroponicFarmBlockEntity::class.java).fluidTank == null, "The legacy farm has no fluid tank")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun burnerConsumesGasAndPowerToIgniteAbove(helper: GameTestHelper) {
        helper.setBlock(POS, GsMachines.GAS_BURNER.get())
        val machine = helper.getBlockEntity(POS, GasBurnerBlockEntity::class.java)
        val input = checkNotNull(helper.level.getCapability(Capabilities.Fluid.BLOCK, machine.blockPos, Face.RIGHT.of(machine.facing)))
        helper.assertTrue(input.fill(FluidStack(Fluids.WATER, 1000)) == 0, "A burner must reject liquids")
        input.fill(FluidStack(SpaceFluids.METHANE.source, 1000))
        machine.energy.stored = machine.energy.capacity
        repeat(25) { machine.serverTick() }
        helper.assertTrue(machine.fluidTank.fluidAmount < 1000 && machine.energy.stored < machine.energy.capacity, "Burning must consume gas and energy")
        helper.assertTrue(helper.getBlockState(POS.above()).`is`(Blocks.FIRE), "A burner in breathable air must ignite the air above it")
        helper.succeed()
    }
}
