package host.bisquit.space.refining

import host.bisquit.space.fluid.SpaceFluids
import host.bisquit.space.machine.Face
import host.bisquit.space.machine.MachineFluidPort
import host.bisquit.space.machine.MachineSlot
import host.bisquit.space.machine.batterySlot
import host.bisquit.space.machine.inputSlot
import host.bisquit.space.oxygen.OxygenBubbles
import host.bisquit.space.space.Atmosphere
import host.bisquit.space.space.celestialBody
import net.minecraft.core.BlockPos
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction

class MethaneSynthesizer(pos: BlockPos, state: BlockState) : FluidMachine(RefiningMachines.SYNTHESIZER.get(), pos, state, if (host.bisquit.space.admin.AdminConfig.hardMode.get()) 90 else 45) {
    override val tier = 2
    override val energyInput = Face.BOTTOM
    override val fluidTank = tank(4000) { it.fluid.isSame(SpaceFluids.HYDROGEN.source.get()) }
    val hydrogenTank get() = fluidTank
    val carbonDioxideTank = tank(2000) { it.fluid.isSame(SpaceFluids.CARBON_DIOXIDE.source.get()) }
    val methaneTank = tank(2000) { it.fluid.isSame(SpaceFluids.METHANE.source.get()) }
    override val fluidPorts = listOf(
        MachineFluidPort(hydrogenTank, inputs = setOf(Face.LEFT)),
        MachineFluidPort(carbonDioxideTank),
        MachineFluidPort(methaneTank, outputs = setOf(Face.RIGHT), outputRate = 500),
    )
    override val inventory = slots(
        batterySlot(), fluidContainer({ hydrogenTank.isFluidValid(it) }), MachineSlot(::isValve, extract = true, limit = 1),
        inputSlot { it.`is`(refiningItem("carbon_fragments")) }, fluidContainer({ true }, output = true, valve = true),
    )
    override val menuType = RefiningMachines.SYNTHESIZER_MENU
    var carbonPartial by saved(0)

    internal fun hasCarbonDioxide() = level?.celestialBody?.value()?.environment?.atmosphere?.gases?.contains(Atmosphere.Gas.CARBON_DIOXIDE) == true
    private fun hasCarbon() = carbonPartial > 0 || !inventory[3].isEmpty || !carbonDioxideTank.isEmpty
    override fun canProcess() = !disabled && !hydrogenTank.isEmpty && methaneTank.space > 0 && hasCarbon()

    override fun tick() {
        emptyContainer(1, hydrogenTank)
        val world = level ?: return
        if (!hasCarbonDioxide()) carbonDioxideTank.fluid = FluidStack.EMPTY
        else if (isValve(inventory[2]) && world.getBlockState(worldPosition.above()).isAir && !OxygenBubbles.contains(world, worldPosition.above().center)) {
            carbonDioxideTank.fill(FluidStack(SpaceFluids.CARBON_DIOXIDE.source, 4), FluidAction.EXECUTE)
        }
        fillContainer(4, methaneTank)
        process((4 - energy.poweredByTier).coerceAtLeast(1), -8) {
            if (carbonPartial > 0 || !inventory[3].isEmpty) {
                if (carbonPartial == 0) inventory.extractItem(3, 1, false)
                carbonPartial = (carbonPartial + 1) % 40
            } else carbonDioxideTank.drain(1, FluidAction.EXECUTE)
            val made = methaneTank.fill(FluidStack(SpaceFluids.METHANE.source, 2), FluidAction.EXECUTE)
            hydrogenTank.drain(made * 8, FluidAction.EXECUTE)
        }
    }

    fun synthesizingStatus() = fluidStatus(missing = if (!hasCarbon()) "needs_carbon" else null)
}
