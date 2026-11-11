package host.bisquit.space.refining

import host.bisquit.space.BisquitSpace
import host.bisquit.space.energy.EnergyBuffer
import host.bisquit.space.energy.gj
import host.bisquit.space.machine.MachineBlockEntity
import host.bisquit.space.machine.MachineSlot
import host.bisquit.space.machine.MachineTank
import host.bisquit.space.machine.gui
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.FluidUtil
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction

abstract class FluidMachine(type: BlockEntityType<*>, pos: BlockPos, state: BlockState, draw: Int) : MachineBlockEntity(type, pos, state) {
    final override val energy = EnergyBuffer(gj(16000), gj(draw))
    final override val energyUsage get() = energy.maxExtract
    override val batterySlot = 0
    var processTicks by saved(0)
    var active by saved(false)

    protected abstract fun canProcess(): Boolean
    final override fun shouldUseEnergy() = canProcess()

    protected fun process(time: Int, idle: Int = 0, work: () -> Unit) {
        active = canProcess() && hasEnoughEnergyToRun
        if (active) {
            if (processTicks <= 0) processTicks = time
            else if (--processTicks <= 0) {
                work()
                processTicks = if (canProcess()) time else 0
            }
        } else processTicks = if (processTicks > 0) 0 else (processTicks - 1).coerceAtLeast(idle)
        if (blockState.hasProperty(ProcessingBlock.ACTIVE) && blockState.getValue(ProcessingBlock.ACTIVE) != active) {
            level?.setBlock(worldPosition, blockState.setValue(ProcessingBlock.ACTIVE, active), 2)
        }
    }

    protected fun emptyContainer(slot: Int, tank: MachineTank) {
        val inventory = inventory ?: return
        val result = FluidUtil.tryEmptyContainer(inventory[slot], tank, tank.space, null, true)
        if (result.isSuccess) inventory[slot] = result.result
    }

    protected fun fillContainer(slot: Int, tank: MachineTank) {
        val inventory = inventory ?: return
        if (isValve(inventory[slot])) {
            tank.drain(4, FluidAction.EXECUTE)
            return
        }
        val result = FluidUtil.tryFillContainer(inventory[slot], tank, tank.fluidAmount, null, true)
        if (result.isSuccess) inventory[slot] = result.result
    }

    protected fun fluidStatus(input: String = "no_gas", working: String = "processing", missing: String? = null) =
        status(gui("refining.$working"), when {
            fluidTank?.isEmpty != false -> gui("refining.$input")
            missing != null -> gui("refining.$missing")
            !disabled && !canProcess() -> gui("refining.tanks_full")
            else -> null
        })
}

internal fun fluidContainer(accepts: (FluidStack) -> Boolean, output: Boolean = false, valve: Boolean = false) = MachineSlot(
    mayPlace = { stack ->
        if (valve && isValve(stack)) true else {
            val handler = stack.getCapability(Capabilities.FluidHandler.ITEM)
            handler != null && (output || accepts(handler.getFluidInTank(0)))
        }
    },
    extract = true, limit = 1,
)

internal fun isValve(stack: ItemStack) = stack.`is`(refiningItem("atmospheric_valve"))
internal fun refiningItem(id: String) = BuiltInRegistries.ITEM.get(BisquitSpace.id(id))
