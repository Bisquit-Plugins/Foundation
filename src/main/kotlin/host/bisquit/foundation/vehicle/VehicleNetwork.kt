package host.bisquit.foundation.vehicle

import host.bisquit.foundation.Foundation
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.server.level.ServerPlayer
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent

internal data class VehicleInputPayload(val input: VehicleInput, val openInventory: Boolean = false) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<VehicleInputPayload>(Foundation.id("vehicle_input"))
        val CODEC = object : StreamCodec<RegistryFriendlyByteBuf, VehicleInputPayload> {
            override fun decode(buffer: RegistryFriendlyByteBuf) = VehicleInputPayload(
                VehicleInput(buffer.readBoolean(), buffer.readBoolean(), buffer.readBoolean(), buffer.readBoolean(), buffer.readBoolean()),
                buffer.readBoolean(),
            )
            override fun encode(buffer: RegistryFriendlyByteBuf, value: VehicleInputPayload) {
                buffer.writeBoolean(value.input.forward)
                buffer.writeBoolean(value.input.back)
                buffer.writeBoolean(value.input.left)
                buffer.writeBoolean(value.input.right)
                buffer.writeBoolean(value.input.brake)
                buffer.writeBoolean(value.openInventory)
            }
        }
    }
}

internal object VehicleNetwork {
    fun register(event: RegisterPayloadHandlersEvent) {
        event.registrar("1").playToServer(VehicleInputPayload.TYPE, VehicleInputPayload.CODEC) { payload, context ->
            val player = context.player() as? ServerPlayer
            val vehicle = player?.vehicle as? GroundVehicle
            if (player != null && player.isAlive && !player.isSpectator && vehicle != null && vehicle.isAlive && vehicle.firstPassenger === player) {
                vehicle.setInput(payload.input)
                if (payload.openInventory && player.containerMenu !is VehicleMenu) VehicleMenu.open(player, vehicle)
            }
        }
    }
}
