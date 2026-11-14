package host.bisquit.foundation.refining

import host.bisquit.foundation.machine.Face
import host.bisquit.foundation.machine.batterySlot
import host.bisquit.foundation.machine.gui
import host.bisquit.foundation.rocket.PadKind
import host.bisquit.foundation.vehicle.BuggyFuelingPad
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.neoforge.capabilities.BlockCapabilityCache
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.fluids.capability.IFluidHandler
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction

class FuelLoader(pos: BlockPos, state: BlockState) : FluidMachine(RefiningMachines.FUEL_LOADER.get(), pos, state, 30) {
    private var sideConfiguration by saved(0)
    override val energyInput get() = Face.HORIZONTAL_PAIRS[sideConfiguration].first
    override val fluidTank = tank(12000, ::isFuel)
    override val fluidInputs get() = setOf(Face.HORIZONTAL_PAIRS[sideConfiguration].second)
    override val inventory = slots(batterySlot(1), fluidContainer(::isFuel))
    override val menuType = RefiningMachines.LOADER_MENU
    var loadedFuel by saved(false)
    private var attached: BlockPos? = null
    private var receiverCache: BlockCapabilityCache<IFluidHandler, Direction?>? = null

    override fun setRemoved() {
        receiverCache = null
        super.setRemoved()
    }

    override fun cyclePowerSides() {
        sideConfiguration = (sideConfiguration + 1) % Face.HORIZONTAL_PAIRS.size
        level?.invalidateCapabilities(blockPos)
        level?.sendBlockUpdated(blockPos, blockState, blockState, 2)
    }

    private fun receiver(): IFluidHandler? {
        val world = level as? ServerLevel ?: return null
        val target = attached ?: return null
        val cache = receiverCache?.takeIf { it.pos() == target }
            ?: BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, world, target, null).also { receiverCache = it }
        return cache.capability
    }

    private fun findReceiver(): BlockPos? {
        val world = level ?: return null
        for (side in Direction.entries) {
            val pos = worldPosition.relative(side)
            if (!world.hasChunkAt(pos)) continue
            val pad = PadKind.padAt(world, pos)?.second ?: pos.takeIf { world.getBlockState(it).block is BuggyFuelingPad } ?: continue
            if (world.getCapability(Capabilities.FluidHandler.BLOCK, pad, side.opposite) == null) continue
            return pad
        }
        return null
    }

    override fun canProcess() = !disabled && !fluidTank.isEmpty && receiver() != null
    override fun shouldUseEnergy() = !disabled && !fluidTank.isEmpty && loadedFuel

    override fun tick() {
        emptyContainer(1, fluidTank)
        if (ticks % 100 == 0L) attached = findReceiver()
        loadedFuel = false
        if (disabled || !hasEnoughEnergyToRun || fluidTank.isEmpty) return
        val handler = receiver() ?: return
        val filled = handler.fill(fluidTank.drain(2, FluidAction.SIMULATE), FluidAction.EXECUTE)
        fluidTank.drain(filled, FluidAction.EXECUTE)
        loadedFuel = filled > 0
    }

    fun loadingStatus() = status(gui("status.active"), if (fluidTank.isEmpty) gui("refining.no_fuel") else null)
}
