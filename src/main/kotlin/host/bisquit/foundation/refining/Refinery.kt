package host.bisquit.foundation.refining

import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.machine.Face
import host.bisquit.foundation.machine.MachineFluidPort
import host.bisquit.foundation.machine.MachineTank
import net.minecraft.core.BlockPos
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.storage.ValueInput
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.transfer.fluid.FluidResource
import net.neoforged.neoforge.transfer.transaction.TransactionContext

class Refinery(pos: BlockPos, state: BlockState) : FluidMachine(RefiningMachines.REFINERY.get(), pos, state, if (AdminConfig.hardMode.get()) 90 else 60) {
    override val energyInput = Face.TOP
    /** Both oil aliases arrive as one oil, so they share the tank. */
    override val fluidTank: MachineTank = object : MachineTank(24000, ::isOil, ::setChanged) {
        override fun insert(index: Int, resource: FluidResource, amount: Int, transaction: TransactionContext) = super.insert(index,
            if (resource.test(::isOil)) FluidResource.of(SpaceFluids.OIL.source, resource.componentsPatch) else resource, amount, transaction)
    }
    val oilTank get() = fluidTank
    val fuelTank = tank(24000, ::isFuel)
    override val fluidPorts = listOf(
        MachineFluidPort(oilTank, inputs = setOf(Face.LEFT)),
        MachineFluidPort(fuelTank, outputs = setOf(Face.RIGHT)),
    )
    override val inventory = slots(processingBatterySlot(full = true), fluidContainer(::isOil), fluidContainer(::isFuel, output = true))
    override val menuType = RefiningMachines.REFINERY_MENU

    override fun loadAdditional(input: ValueInput) {
        super.loadAdditional(input)
        if (isOil(oilTank.fluid)) oilTank.fluid = FluidStack(SpaceFluids.OIL.source, oilTank.fluidAmount, oilTank.fluid.componentsPatch)
        if (isFuel(fuelTank.fluid)) fuelTank.fluid = FluidStack(SpaceFluids.FUEL.source, fuelTank.fluidAmount, fuelTank.fluid.componentsPatch)
    }

    override fun canProcess() = !disabled && !oilTank.isEmpty && fuelTank.space > 0

    override fun tick() {
        emptyContainer(1, oilTank)
        fillContainer(2, fuelTank)
        process(cycleTicks(energy.poweredByTier)) {
            oilTank.drain(OIL_INPUT)
            fuelTank.fill(FluidStack(SpaceFluids.FUEL.source, FUEL_OUTPUT))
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
