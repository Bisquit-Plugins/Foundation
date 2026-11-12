package host.bisquit.foundation.machine

import host.bisquit.foundation.Foundation
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction
import net.neoforged.neoforge.fluids.capability.templates.FluidTank
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent

/** One saved tank and the sides through which it can be filled, drained, or pushed. */
data class MachineFluidPort(val tank: MachineTank, val inputs: Set<Face> = emptySet(), val outputs: Set<Face> = emptySet(), val outputRate: Int = 0)

/** Combines single-tank views without mixing fluids when a caller drains by amount. */
internal class MachineFluidHandler(private val handlers: List<IFluidHandler>) : IFluidHandler {
    override fun getTanks() = handlers.size
    override fun getFluidInTank(tank: Int) = handlers[tank].getFluidInTank(0)
    override fun getTankCapacity(tank: Int) = handlers[tank].getTankCapacity(0)
    override fun isFluidValid(tank: Int, stack: FluidStack) = handlers[tank].isFluidValid(0, stack)
    override fun fill(resource: FluidStack, action: FluidAction): Int {
        var remaining = resource.amount
        for (handler in handlers) {
            if (remaining <= 0) break
            remaining -= handler.fill(resource.copyWithAmount(remaining), action)
        }
        return resource.amount - remaining
    }
    override fun drain(resource: FluidStack, action: FluidAction): FluidStack {
        var remaining = resource.amount
        for (handler in handlers) {
            if (remaining <= 0) break
            remaining -= handler.drain(resource.copyWithAmount(remaining), action).amount
        }
        return resource.copyWithAmount(resource.amount - remaining)
    }
    override fun drain(maxDrain: Int, action: FluidAction): FluidStack {
        val fluid = handlers.firstNotNullOfOrNull { it.drain(maxDrain, FluidAction.SIMULATE).takeUnless(FluidStack::isEmpty) } ?: return FluidStack.EMPTY
        return drain(fluid.copyWithAmount(maxDrain), action)
    }
}

/** A machine's tank, with read-only, input-only and output-only capability views over the same contents. */
open class MachineTank(capacity: Int, accepts: (FluidStack) -> Boolean, private val changed: () -> Unit) : FluidTank(capacity, accepts) {
    override fun onContentsChanged() = changed()

    override fun setFluid(stack: FluidStack) {
        val next = if (stack.isEmpty || !isFluidValid(stack)) FluidStack.EMPTY else stack.copyWithAmount(minOf(stack.amount, capacity))
        if (FluidStack.matches(fluid, next)) return
        super.setFluid(next)
        onContentsChanged()
    }

    fun view(input: Boolean, output: Boolean): IFluidHandler = object : IFluidHandler {
        override fun getTanks() = 1
        override fun getFluidInTank(tank: Int) = this@MachineTank.getFluidInTank(tank)
        override fun getTankCapacity(tank: Int) = capacity
        override fun isFluidValid(tank: Int, stack: FluidStack) = input && this@MachineTank.isFluidValid(tank, stack)
        override fun fill(resource: FluidStack, action: FluidAction) = if (input) this@MachineTank.fill(resource, action) else 0
        override fun drain(resource: FluidStack, action: FluidAction) = if (output) this@MachineTank.drain(resource, action) else FluidStack.EMPTY
        override fun drain(maxDrain: Int, action: FluidAction) = if (output) this@MachineTank.drain(maxDrain, action) else FluidStack.EMPTY
    }

    companion object {
        /** Register once alongside machine families; all [MachineBlock]s receive their tank capability. */
        fun register(bus: IEventBus) {
            bus.addListener { event: RegisterCapabilitiesEvent ->
                event.registerBlock(Capabilities.FluidHandler.BLOCK, { _, _, _, entity, side ->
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
        val CODEC = object : StreamCodec<RegistryFriendlyByteBuf, MachineTankPayload> {
            override fun encode(buffer: RegistryFriendlyByteBuf, value: MachineTankPayload) {
                buffer.writeVarInt(value.menu)
                buffer.writeVarInt(value.tank)
                FluidStack.OPTIONAL_STREAM_CODEC.encode(buffer, value.fluid)
            }

            override fun decode(buffer: RegistryFriendlyByteBuf) = MachineTankPayload(buffer.readVarInt(), buffer.readVarInt(),
                FluidStack.OPTIONAL_STREAM_CODEC.decode(buffer))
        }
    }
}
