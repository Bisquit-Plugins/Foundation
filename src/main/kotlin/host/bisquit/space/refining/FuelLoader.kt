package host.bisquit.space.refining

import host.bisquit.space.machine.Face
import host.bisquit.space.machine.batterySlot
import host.bisquit.space.machine.gui
import host.bisquit.space.rocket.PadKind
import host.bisquit.space.vehicle.BuggyFuelingPad
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.fluids.capability.IFluidHandler
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction

class FuelLoader(pos: BlockPos, state: BlockState) : FluidMachine(RefiningMachines.FUEL_LOADER.get(), pos, state, 30) {
    override val energyInput = Face.LEFT
    override val fluidTank = tank(12000, ::isFuel)
    override val fluidInputs = setOf(Face.RIGHT)
    override val inventory = slots(batterySlot(1), fluidContainer(::isFuel))
    override val menuType = RefiningMachines.LOADER_MENU
    var loadedFuel by saved(false)

    private fun receiver(): IFluidHandler? {
        val world = level ?: return null
        for (side in Direction.entries) {
            val pos = worldPosition.relative(side)
            if (!world.hasChunkAt(pos)) continue
            val pad = PadKind.padAt(world, pos)?.second ?: pos.takeIf { world.getBlockState(it).block is BuggyFuelingPad } ?: continue
            val handler = world.getCapability(Capabilities.FluidHandler.BLOCK, pad, side.opposite) ?: continue
            if (handler.fill(fluidTank.drain(2, FluidAction.SIMULATE), FluidAction.SIMULATE) > 0) return handler
        }
        return null
    }

    override fun canProcess() = !disabled && !fluidTank.isEmpty && receiver() != null

    override fun tick() {
        emptyContainer(1, fluidTank)
        loadedFuel = false
        if (disabled || !hasEnoughEnergyToRun) return
        val handler = receiver() ?: return
        val filled = handler.fill(fluidTank.drain(2, FluidAction.SIMULATE), FluidAction.EXECUTE)
        fluidTank.drain(filled, FluidAction.EXECUTE)
        loadedFuel = filled > 0
    }

    fun loadingStatus() = status(gui("status.active"), if (fluidTank.isEmpty) gui("refining.no_fuel") else null)
}
