package host.bisquit.foundation.rocket

import host.bisquit.foundation.fluid.SpaceFluids
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.transfer.StacksResourceHandler
import net.neoforged.neoforge.transfer.fluid.FluidResource
import net.neoforged.neoforge.transfer.transaction.TransactionContext

/**
 * The tank of a rocket or ground vehicle. Loaders and pads fill it through [insert] with rocket fuel of either kind, and
 * it always stores [SpaceFluids.FUEL], up to a [capacity] that may change with its owner. The owner reads and sets
 * [fluidAmount] directly; [changed] runs after every change.
 */
class FuelTank(private val capacityOf: () -> Int, private val changed: () -> Unit) :
    StacksResourceHandler<FluidStack, FluidResource>(1, FluidStack.EMPTY, FluidStack.OPTIONAL_CODEC) {
    val capacity get() = capacityOf()

    /** The fuel held. Assigning clamps to the capacity. */
    var fluidAmount: Int
        get() = stacks[0].amount
        set(value) {
            val amount = value.coerceIn(0, capacity)
            if (amount != fluidAmount) set(0, if (amount > 0) fuel() else FluidResource.EMPTY, amount)
        }

    val isEmpty get() = fluidAmount == 0

    override fun getResourceFrom(stack: FluidStack): FluidResource = FluidResource.of(stack)
    override fun getAmountFrom(stack: FluidStack) = stack.amount
    override fun getStackFrom(resource: FluidResource, amount: Int): FluidStack = resource.toStack(amount)
    override fun copyOf(stack: FluidStack): FluidStack = stack.copy()
    override fun matches(stack: FluidStack, resource: FluidResource) = resource.matches(stack)
    override fun getCapacity(index: Int, resource: FluidResource) = capacity
    override fun isValid(index: Int, resource: FluidResource) = isFuel(resource)

    override fun insert(index: Int, resource: FluidResource, amount: Int, transaction: TransactionContext) =
        if (isFuel(resource)) super.insert(index, fuel(), amount, transaction) else 0

    override fun onContentsChanged(index: Int, previousContents: FluidStack) = changed()

    companion object {
        private fun fuel() = FluidResource.of(SpaceFluids.FUEL.source.get())

        fun isFuel(resource: FluidResource) =
            resource.fluid.isSame(SpaceFluids.FUEL.source.get()) || resource.fluid.isSame(SpaceFluids.FUEL_GC.source.get())
    }
}
