package host.bisquit.foundation.refining

import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.machine.Face
import host.bisquit.foundation.machine.MachineFluidPort
import host.bisquit.foundation.machine.MachineSlot
import host.bisquit.foundation.machine.inputSlot
import host.bisquit.foundation.oxygen.OxygenAirBlock
import host.bisquit.foundation.oxygen.OxygenBubbles
import host.bisquit.foundation.space.Atmosphere
import host.bisquit.foundation.space.celestialBody
import net.minecraft.core.BlockPos
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction

class MethaneSynthesizer(pos: BlockPos, state: BlockState) : FluidMachine(RefiningMachines.SYNTHESIZER.get(), pos, state,
    if (AdminConfig.hardMode.get()) 90 else 45) {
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
        processingBatterySlot(full = true), MachineSlot({ false }, insert = null), MachineSlot(::isValve, insert = null, limit = 1),
        inputSlot { it.`is`(refiningItem("carbon_fragments")) }, fluidContainer({ true }, output = true, valve = true),
    )
    override val menuType = RefiningMachines.SYNTHESIZER_MENU

    override fun insertionOrder(stack: ItemStack) = if (isValve(stack)) listOf(2) else super.insertionOrder(stack)
    var carbonPartial by saved(0)

    internal fun hasCarbonDioxide() = level?.celestialBody?.value()?.environment?.atmosphere?.gases?.contains(Atmosphere.Gas.CARBON_DIOXIDE) == true
    private fun hasCarbon() = carbonPartial > 0 || !inventory[3].isEmpty || !carbonDioxideTank.isEmpty
    private fun methaneOutput() = minOf(METHANE_OUTPUT, hydrogenTank.fluidAmount / HYDROGEN_PER_METHANE, methaneTank.space)
    override fun canProcess() = !disabled && methaneOutput() > 0 && hasCarbon()

    override fun tick() {
        val world = level ?: return
        if (!hasCarbonDioxide()) carbonDioxideTank.fluid = FluidStack.EMPTY
        else if (carbonDioxideTank.space > 0 && isValve(inventory[2]) && openAir(world)) {
            carbonDioxideTank.fill(FluidStack(SpaceFluids.CARBON_DIOXIDE.source, ATMOSPHERIC_INPUT), FluidAction.EXECUTE)
        }
        fillContainer(4, methaneTank)
        process(cycleTicks(energy.poweredByTier), -8) {
            val output = methaneOutput()
            if (carbonPartial > 0 || !inventory[3].isEmpty) {
                if (carbonPartial == 0) inventory.extractItem(3, CARBON_FRAGMENT_INPUT, false)
                carbonPartial = (carbonPartial + 1) % CARBON_FRAGMENT_CYCLES
            } else carbonDioxideTank.drain(CARBON_DIOXIDE_INPUT, FluidAction.EXECUTE)
            val made = methaneTank.fill(FluidStack(SpaceFluids.METHANE.source, output), FluidAction.EXECUTE)
            hydrogenTank.drain(made * HYDROGEN_PER_METHANE, FluidAction.EXECUTE)
        }
    }

    private fun openAir(world: Level): Boolean {
        val above = world.getBlockState(worldPosition.above())
        return above.isAir && above.block !is OxygenAirBlock && !OxygenBubbles.contains(world, worldPosition.center.add(0.0, .5, 0.0))
    }

    fun synthesizingStatus() = fluidStatus(missing = if (!hasCarbon()) "needs_carbon" else null)

    companion object {
        const val HYDROGEN_PER_METHANE = 8
        const val METHANE_OUTPUT = 2
        const val CARBON_DIOXIDE_INPUT = 1
        const val ATMOSPHERIC_INPUT = 4
        const val CARBON_FRAGMENT_INPUT = 1
        const val CARBON_FRAGMENT_CYCLES = 40
        const val CYCLE_TIER_BASE = 4
        const val MIN_CYCLE_TICKS = 1

        fun cycleTicks(powerTier: Int) = (CYCLE_TIER_BASE - powerTier).coerceAtLeast(MIN_CYCLE_TICKS)
    }
}
