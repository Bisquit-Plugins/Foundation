package host.bisquit.foundation.refining

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.energy.EnergyBuffer
import host.bisquit.foundation.energy.energyHandler
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.fluid.fluidHandler
import host.bisquit.foundation.machine.MachineBlockEntity
import host.bisquit.foundation.machine.MachineSlot
import host.bisquit.foundation.machine.MachineTank
import host.bisquit.foundation.machine.gui
import host.bisquit.foundation.machine.holdsEnergy
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.material.Fluids
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.transfer.ResourceHandler
import net.neoforged.neoforge.transfer.ResourceHandlerUtil
import net.neoforged.neoforge.transfer.fluid.FluidResource
import net.neoforged.neoforge.transfer.fluid.FluidUtil

abstract class FluidMachine(type: BlockEntityType<*>, pos: BlockPos, state: BlockState, draw: Int) : MachineBlockEntity(type, pos, state) {
    final override val energy = EnergyBuffer(gj(16000), gj(draw))
    final override val energyUsage get() = energy.maxExtract
    override val batterySlot = 0
    var processTicks by saved(0)
    var active by saved(false)

    protected abstract fun canProcess(): Boolean
    override fun shouldUseEnergy() = canProcess()

    override fun insertionOrder(stack: ItemStack): List<Int> {
        if (holdsEnergy(stack)) return listOf(batterySlot)
        val rules = inventory?.rules ?: return emptyList()
        return rules.indices.filter { rules[it].insert?.invoke(stack) == true }
    }

    protected fun processingBatterySlot(full: Boolean = false) = MachineSlot(::holdsEnergy,
        insert = { (it.energyHandler?.amountAsInt ?: 0) > 0 }, extract = true,
        canExtract = { it.energyHandler?.amountAsInt == 0 || full && energy.space == 0 })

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

    /** A container that could not be emptied or filled, skipped until it or its tank changes. */
    private class Blocked(val slot: Int, val stack: ItemStack, val tank: MachineTank, val fluid: FluidStack)

    private var blocked: Blocked? = null

    private fun isBlocked(slot: Int, tank: MachineTank, stack: ItemStack) = blocked?.let {
        it.slot == slot && it.tank === tank && FluidStack.matches(it.fluid, tank.fluid) && ItemStack.matches(it.stack, stack)
    } == true

    protected fun emptyContainer(slot: Int, tank: MachineTank) {
        val inventory = inventory ?: return
        val stack = inventory[slot]
        if (stack.isEmpty || tank.space <= 0 || isBlocked(slot, tank, stack)) return
        if (ResourceHandlerUtil.move(inventory.fluidAt(slot), tank, { true }, tank.space, null) == 0) blocked = Blocked(slot, stack.copy(), tank, tank.fluid.copy())
    }

    protected fun fillContainer(slot: Int, tank: MachineTank) {
        val inventory = inventory ?: return
        val stack = inventory[slot]
        if (isValve(stack)) {
            tank.drain(4)
            return
        }
        if (stack.isEmpty || tank.isEmpty || isBlocked(slot, tank, stack)) return
        if (ResourceHandlerUtil.move(tank, inventory.fluidAt(slot), { true }, tank.fluidAmount, null) == 0) blocked = Blocked(slot, stack.copy(), tank, tank.fluid.copy())
    }

    protected fun fluidStatus(input: String = "no_gas", working: String = "processing", missing: String? = null) =
        status(gui("refining.$working"), when {
            fluidTank?.isEmpty != false -> gui("refining.$input")
            missing != null -> gui("refining.$missing")
            !disabled && !canProcess() -> gui("refining.tanks_full")
            else -> null
        })
}

internal fun fluidContainer(accepts: (FluidStack) -> Boolean, output: Boolean = false, valve: Boolean = false,
    automationAccepts: (FluidStack) -> Boolean = accepts) = MachineSlot(
    mayPlace = { stack ->
        valve && isValve(stack) || stack.fluidHandler?.let { output || FluidUtil.getStack(it, 0).let { fluid -> fluid.isEmpty || accepts(fluid) } } == true
    },
    insert = { stack -> stack.fluidHandler?.let { handler ->
        val fluid = FluidUtil.getStack(handler, 0)
        if (output) !handler.full && (fluid.isEmpty || accepts(fluid)) else !fluid.isEmpty && automationAccepts(fluid)
    } == true },
    extract = true, limit = 1,
    canExtract = { stack -> stack.fluidHandler?.let { if (output) it.full else it.getResource(0).isEmpty } == true },
)

/** Whether a container's first tank holds as much as it can. */
internal val ResourceHandler<FluidResource>.full get() = getAmountAsInt(0) >= getCapacityAsInt(0, getResource(0))

private val VALVE by lazy { refiningItem("atmospheric_valve") }

internal fun isValve(stack: ItemStack) = stack.`is`(VALVE)
internal fun refiningItem(id: String) = BuiltInRegistries.ITEM.getValue(Foundation.id(id))
internal fun isWater(stack: FluidStack) = stack.fluid.isSame(Fluids.WATER)
