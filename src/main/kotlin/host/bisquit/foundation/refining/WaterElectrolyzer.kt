package host.bisquit.foundation.refining

import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.machine.Face
import host.bisquit.foundation.machine.MachineFluidPort
import host.bisquit.foundation.machine.MachineSlot
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.material.Fluids
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction

class WaterElectrolyzer(pos: BlockPos, state: BlockState) : FluidMachine(RefiningMachines.ELECTROLYZER.get(), pos, state,
    if (AdminConfig.hardMode.get()) 150 else 120) {
    override val tier = 2
    override val energyInput = Face.BOTTOM
    override val fluidTank = tank(4000) { it.fluid.isSame(Fluids.WATER) }
    val waterTank get() = fluidTank
    val oxygenTank = tank(4000) { it.fluid.isSame(SpaceFluids.OXYGEN.source.get()) }
    val hydrogenTank = tank(4000) { it.fluid.isSame(SpaceFluids.HYDROGEN.source.get()) }
    override val fluidPorts = listOf(
        MachineFluidPort(waterTank, inputs = setOf(Face.LEFT)),
        MachineFluidPort(oxygenTank, outputs = setOf(Face.BACK), outputRate = 500),
        MachineFluidPort(hydrogenTank, outputs = setOf(Face.RIGHT), outputRate = 500),
    )
    override val inventory = slots(
        processingBatterySlot(), fluidContainer({ waterTank.isFluidValid(it) }),
        MachineSlot(::isValve, insert = null, limit = 1), MachineSlot(::isValve, insert = null, limit = 1),
    )
    override val menuType = RefiningMachines.ELECTROLYZER_MENU

    override fun automationSlots(side: Direction?) = listOf(0, 1)

    override fun insertionOrder(stack: ItemStack) = if (isValve(stack)) listOf(2, 3) else super.insertionOrder(stack)

    override fun canProcess() = !disabled && !waterTank.isEmpty && (oxygenTank.space > 0 || hydrogenTank.space > 0)

    override fun tick() {
        emptyContainer(1, waterTank)
        if (isValve(inventory[2])) oxygenTank.drain(VENT_AMOUNT, FluidAction.EXECUTE)
        if (isValve(inventory[3])) hydrogenTank.drain(VENT_AMOUNT, FluidAction.EXECUTE)
        process(cycleTicks(energy.poweredByTier)) {
            oxygenTank.fill(FluidStack(SpaceFluids.OXYGEN.source, OXYGEN_OUTPUT), FluidAction.EXECUTE)
            hydrogenTank.fill(FluidStack(SpaceFluids.HYDROGEN.source, HYDROGEN_OUTPUT), FluidAction.EXECUTE)
            waterTank.drain(WATER_INPUT, FluidAction.EXECUTE)
        }
    }

    fun electrolyzingStatus() = fluidStatus("no_water_to_process", "running")

    companion object {
        const val WATER_INPUT = 1
        const val OXYGEN_OUTPUT = 2
        const val HYDROGEN_OUTPUT = 4
        const val VENT_AMOUNT = 4
        const val CYCLE_TIER_BASE = 4
        const val MIN_CYCLE_TICKS = 1

        fun cycleTicks(powerTier: Int) = (CYCLE_TIER_BASE - powerTier).coerceAtLeast(MIN_CYCLE_TICKS)
    }
}
