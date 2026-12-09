package host.bisquit.foundation.vehicle

import host.bisquit.foundation.Foundation
import io.netty.buffer.ByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.server.level.ServerPlayer
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent

/** The driver pressed the vehicle inventory key. */
internal data object OpenVehicleInventoryPayload : CustomPacketPayload {
    val TYPE = CustomPacketPayload.Type<OpenVehicleInventoryPayload>(Foundation.id("open_vehicle_inventory"))
    val CODEC: StreamCodec<ByteBuf, OpenVehicleInventoryPayload> = StreamCodec.unit(this)
    override fun type() = TYPE
}

internal object VehicleNetwork {
    fun register(event: RegisterPayloadHandlersEvent) {
        event.registrar("1").playToServer(OpenVehicleInventoryPayload.TYPE, OpenVehicleInventoryPayload.CODEC) { _, context ->
            val player = context.player() as? ServerPlayer ?: return@playToServer
            val vehicle = player.vehicle as? GroundVehicle ?: return@playToServer
            if (player.isAlive && !player.isSpectator && vehicle.isAlive && player.containerMenu !is VehicleMenu) VehicleMenu.open(player, vehicle)
        }
    }
}
