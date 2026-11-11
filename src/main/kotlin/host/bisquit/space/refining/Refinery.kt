package host.bisquit.space.refining

import host.bisquit.space.fluid.SpaceFluids
import host.bisquit.space.machine.Face
import host.bisquit.space.machine.MachineFluidPort
import host.bisquit.space.machine.batterySlot
import net.minecraft.core.BlockPos
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction

class Refinery(pos: BlockPos, state: BlockState) : FluidMachine(RefiningMachines.REFINERY.get(), pos, state, if (host.bisquit.space.admin.AdminConfig.hardMode.get()) 90 else 60) {
    override val energyInput = Face.TOP
    override val fluidTank = tank(24000, ::isOil)
    val oilTank get() = fluidTank
    val fuelTank = tank(24000, ::isFuel)
    override val fluidPorts = listOf(
        MachineFluidPort(oilTank, inputs = setOf(Face.LEFT)),
        MachineFluidPort(fuelTank, outputs = setOf(Face.RIGHT)),
    )
    override val inventory = slots(batterySlot(), fluidContainer(::isOil), fluidContainer(::isFuel, output = true))
    override val menuType = RefiningMachines.REFINERY_MENU

    override fun canProcess() = !disabled && !oilTank.isEmpty && fuelTank.space > 0

    override fun tick() {
        emptyContainer(1, oilTank)
        fillContainer(2, fuelTank)
        process(cycleTicks(energy.poweredByTier)) {
            oilTank.drain(OIL_INPUT, FluidAction.EXECUTE)
            fuelTank.fill(FluidStack(SpaceFluids.FUEL.source, FUEL_OUTPUT), FluidAction.EXECUTE)
        }
    }

    fun refiningStatus() = fluidStatus("no_oil", "refining")

    companion object {
        const val OIL_INPUT = 1
        const val FUEL_OUTPUT = 1
        const val BASIC_CYCLE_TICKS = 2
        const val ADVANCED_CYCLE_TICKS = 1

        fun cycleTicks(powerTier: Int) = if (powerTier > 1) ADVANCED_CYCLE_TICKS else BASIC_CYCLE_TICKS
    }
}

internal fun isOil(stack: FluidStack) = stack.fluid.isSame(SpaceFluids.OIL.source.get()) || stack.fluid.isSame(SpaceFluids.OIL_GC.source.get())
internal fun isFuel(stack: FluidStack) = stack.fluid.isSame(SpaceFluids.FUEL.source.get()) || stack.fluid.isSame(SpaceFluids.FUEL_GC.source.get())
