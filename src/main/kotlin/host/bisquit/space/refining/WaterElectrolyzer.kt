package host.bisquit.space.refining

import host.bisquit.space.fluid.SpaceFluids
import host.bisquit.space.machine.Face
import host.bisquit.space.machine.MachineFluidPort
import host.bisquit.space.machine.MachineSlot
import host.bisquit.space.machine.batterySlot
import net.minecraft.core.BlockPos
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.material.Fluids
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction

class WaterElectrolyzer(pos: BlockPos, state: BlockState) : FluidMachine(RefiningMachines.ELECTROLYZER.get(), pos, state, if (host.bisquit.space.admin.AdminConfig.hardMode.get()) 150 else 120) {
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
        batterySlot(), fluidContainer({ waterTank.isFluidValid(it) }),
        MachineSlot(::isValve, extract = true, limit = 1), MachineSlot(::isValve, extract = true, limit = 1),
    )
    override val menuType = RefiningMachines.ELECTROLYZER_MENU

    override fun canProcess() = !disabled && !waterTank.isEmpty && (oxygenTank.space > 0 || hydrogenTank.space > 0)

    override fun tick() {
        emptyContainer(1, waterTank)
        if (isValve(inventory[2])) oxygenTank.drain(4, FluidAction.EXECUTE)
        if (isValve(inventory[3])) hydrogenTank.drain(4, FluidAction.EXECUTE)
        process((4 - energy.poweredByTier).coerceAtLeast(1)) {
            oxygenTank.fill(FluidStack(SpaceFluids.OXYGEN.source, 2), FluidAction.EXECUTE)
            hydrogenTank.fill(FluidStack(SpaceFluids.HYDROGEN.source, 4), FluidAction.EXECUTE)
            waterTank.drain(1, FluidAction.EXECUTE)
        }
    }

    fun electrolyzingStatus() = fluidStatus("no_water_to_process", "running")
}
