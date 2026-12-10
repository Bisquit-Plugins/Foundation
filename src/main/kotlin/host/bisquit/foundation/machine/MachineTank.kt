package host.bisquit.foundation.machine

import host.bisquit.foundation.Foundation
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent
import net.neoforged.neoforge.transfer.DelegatingResourceHandler
import net.neoforged.neoforge.transfer.ResourceHandler
import net.neoforged.neoforge.transfer.StacksResourceHandler
import net.neoforged.neoforge.transfer.fluid.FluidResource
import net.neoforged.neoforge.transfer.transaction.TransactionContext

/** One saved tank and the sides through which it can be filled, drained, or pushed. */
data class MachineFluidPort(val tank: MachineTank, val inputs: Set<Face> = emptySet(), val outputs: Set<Face> = emptySet(), val outputRate: Int = 0)

/**
 * A machine's single tank. It is a one-index fluid [ResourceHandler]: other blocks fill and drain it through [insert]
 * and [extract] in a transaction, usually through a side [view]. The machine itself reads [fluid] and changes the
 * contents at once with [fill], [drain] and by assigning [fluid]; [room] says how much a [fill] would take.
 */
open class MachineTank(val capacity: Int, private val accepts: (FluidStack) -> Boolean, private val changed: () -> Unit) :
    StacksResourceHandler<FluidStack, FluidResource>(1, FluidStack.EMPTY, FluidStack.OPTIONAL_CODEC) {
    override fun getResourceFrom(stack: FluidStack): FluidResource = FluidResource.of(stack)
    override fun getAmountFrom(stack: FluidStack) = stack.amount
    override fun getStackFrom(resource: FluidResource, amount: Int): FluidStack = resource.toStack(amount)
    override fun copyOf(stack: FluidStack): FluidStack = stack.copy()
    override fun matches(stack: FluidStack, resource: FluidResource) = resource.matches(stack)
    override fun getCapacity(index: Int, resource: FluidResource) = capacity

    /** The contents. Assigning clamps to the capacity and empties the tank for a fluid it does not accept. */
    var fluid: FluidStack
        get() = stacks[0]
        set(stack) {
            val next = if (stack.isEmpty || !accepts(stack)) FluidStack.EMPTY else stack.copyWithAmount(minOf(stack.amount, capacity))
            if (!FluidStack.matches(stacks[0], next)) set(0, FluidResource.of(next), next.amount)
        }

    /** Sets the contents read from a save or update packet, without reporting a change. */
    internal fun load(stack: FluidStack) {
        stacks[0] = stack.copyWithAmount(minOf(stack.amount, capacity))
    }

    val fluidAmount get() = fluid.amount
    val space get() = capacity - fluidAmount
    val isEmpty get() = fluid.isEmpty

    override fun isValid(index: Int, resource: FluidResource) = resource.test(accepts)

    override fun onContentsChanged(index: Int, previousContents: FluidStack) = changed()

    /** How much of [stack] a [fill] would take now. */
    fun room(stack: FluidStack): Int = when {
        stack.isEmpty || !accepts(stack) -> 0
        isEmpty || FluidStack.isSameFluidSameComponents(fluid, stack) -> minOf(stack.amount, space)
        else -> 0
    }

    /** Adds as much of [stack] as fits and returns the amount added. */
    fun fill(stack: FluidStack): Int {
        val added = room(stack)
        if (added > 0) fluid = stack.copyWithAmount(fluidAmount + added)
        return added
    }

    /** Removes up to [amount] of whatever the tank holds and returns it. */
    fun drain(amount: Int): FluidStack {
        val stored = fluid
        val drained = minOf(amount, stored.amount)
        if (drained <= 0) return FluidStack.EMPTY
        fluid = stored.copyWithAmount(stored.amount - drained)
        return stored.copyWithAmount(drained)
    }

    /** Removes up to [stack]'s amount of its fluid and returns it; nothing if the tank holds another fluid. */
    fun drain(stack: FluidStack): FluidStack =
        if (FluidStack.isSameFluidSameComponents(fluid, stack)) drain(stack.amount) else FluidStack.EMPTY

    /** This tank as other blocks see it from a side: fillable if [input], drainable if [output]. */
    fun view(input: Boolean, output: Boolean): ResourceHandler<FluidResource> = object : DelegatingResourceHandler<FluidResource>(this) {
        override fun isValid(index: Int, resource: FluidResource) = input && super.isValid(index, resource)

        override fun insert(index: Int, resource: FluidResource, amount: Int, transaction: TransactionContext) =
            if (input) super.insert(index, resource, amount, transaction) else 0

        override fun insert(resource: FluidResource, amount: Int, transaction: TransactionContext) =
            if (input) super.insert(resource, amount, transaction) else 0

        override fun extract(index: Int, resource: FluidResource, amount: Int, transaction: TransactionContext) =
            if (output) super.extract(index, resource, amount, transaction) else 0

        override fun extract(resource: FluidResource, amount: Int, transaction: TransactionContext) =
            if (output) super.extract(resource, amount, transaction) else 0
    }

    companion object {
        /** Register once alongside machine families; all [MachineBlock]s receive their tank capability. */
        fun register(bus: IEventBus) {
            bus.addListener { event: RegisterCapabilitiesEvent ->
                event.registerBlock(Capabilities.Fluid.BLOCK, { _, _, _, entity, side ->
                    (entity as? MachineBlockEntity)?.fluidsFor(side)
                }, *BuiltInRegistries.BLOCK.filterIsInstance<MachineBlock>().toTypedArray())
            }
            bus.addListener { event: RegisterPayloadHandlersEvent ->
                event.registrar("1").playToClient(MachineTankPayload.TYPE, MachineTankPayload.CODEC) { payload, context ->
                    val menu = context.player().containerMenu as? MachineMenu<*>
                    if (menu?.containerId == payload.menu) menu.machine.fluidPorts.getOrNull(payload.tank)?.tank?.fluid = payload.fluid
                }
            }
        }
    }
}

/** Full fluid stacks preserve fluid data components when a menu syncs its tank. */
internal data class MachineTankPayload(val menu: Int, val tank: Int, val fluid: FluidStack) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<MachineTankPayload>(Foundation.id("machine_tank"))
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, MachineTankPayload> = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MachineTankPayload::menu,
            ByteBufCodecs.VAR_INT, MachineTankPayload::tank,
            FluidStack.OPTIONAL_STREAM_CODEC, MachineTankPayload::fluid,
            ::MachineTankPayload,
        )
    }
}
