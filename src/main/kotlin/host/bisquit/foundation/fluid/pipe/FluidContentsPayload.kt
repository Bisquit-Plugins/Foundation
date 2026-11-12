package host.bisquit.foundation.fluid.pipe

import host.bisquit.foundation.Foundation
import net.minecraft.core.BlockPos
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent

data class FluidContentsPayload(val pos: BlockPos, val fluid: FluidStack, val fraction: Float) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<FluidContentsPayload>(Foundation.id("fluid_contents"))
        val CODEC = object : StreamCodec<RegistryFriendlyByteBuf, FluidContentsPayload> {
            override fun encode(buffer: RegistryFriendlyByteBuf, value: FluidContentsPayload) {
                buffer.writeBlockPos(value.pos)
                FluidStack.OPTIONAL_STREAM_CODEC.encode(buffer, value.fluid)
                buffer.writeFloat(value.fraction)
            }

            override fun decode(buffer: RegistryFriendlyByteBuf) = FluidContentsPayload(
                buffer.readBlockPos(), FluidStack.OPTIONAL_STREAM_CODEC.decode(buffer), buffer.readFloat(),
            )
        }

        fun register(event: RegisterPayloadHandlersEvent) {
            event.registrar("1").playToClient(TYPE, CODEC) { payload, context ->
                val pipe = context.player().level().getBlockEntity(payload.pos) as? FluidPipeBlockEntity
                pipe?.apply {
                    renderFluid = payload.fluid
                    renderFraction = payload.fraction.coerceIn(0f, 1f)
                }
            }
        }
    }
}
