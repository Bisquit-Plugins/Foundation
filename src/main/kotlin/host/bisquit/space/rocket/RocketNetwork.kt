package host.bisquit.space.rocket

import host.bisquit.space.BisquitSpace
import io.netty.buffer.ByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.server.level.ServerPlayer
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent
import net.neoforged.neoforge.network.handling.IPayloadContext

/** The rider pressed the launch key (jump). */
data object IgniteRocketPayload : CustomPacketPayload {
    val TYPE = CustomPacketPayload.Type<IgniteRocketPayload>(BisquitSpace.id("ignite_rocket"))
    val CODEC: StreamCodec<ByteBuf, IgniteRocketPayload> = StreamCodec.unit(this)
    override fun type() = TYPE
}

/** The rider pressed the rocket inventory key. */
data object OpenRocketInventoryPayload : CustomPacketPayload {
    val TYPE = CustomPacketPayload.Type<OpenRocketInventoryPayload>(BisquitSpace.id("open_rocket_inventory"))
    val CODEC: StreamCodec<ByteBuf, OpenRocketInventoryPayload> = StreamCodec.unit(this)
    override fun type() = TYPE
}

/** The rider turned the rocket. */
data class SteerRocketPayload(val yaw: Float, val pitch: Float) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<SteerRocketPayload>(BisquitSpace.id("steer_rocket"))
        val CODEC: StreamCodec<ByteBuf, SteerRocketPayload> =
            StreamCodec.composite(ByteBufCodecs.FLOAT, SteerRocketPayload::yaw, ByteBufCodecs.FLOAT, SteerRocketPayload::pitch, ::SteerRocketPayload)
    }
}

internal object RocketNetwork {
    fun register(event: RegisterPayloadHandlersEvent) {
        val registrar = event.registrar("1")
        registrar.playToServer(IgniteRocketPayload.TYPE, IgniteRocketPayload.CODEC) { _, context ->
            ridden(context)?.let { (player, rocket) -> if (!player.isSpectator && rocket.firstPassenger === player) rocket.ignite(player) }
        }
        registrar.playToServer(OpenRocketInventoryPayload.TYPE, OpenRocketInventoryPayload.CODEC) { _, context ->
            ridden(context)?.let { (player, rocket) ->
                if (!player.isSpectator && player.containerMenu !is RocketMenu) RocketMenu.open(player, rocket)
            }
        }
        registrar.playToServer(SteerRocketPayload.TYPE, SteerRocketPayload.CODEC) { payload, context ->
            val (player, rocket) = ridden(context) ?: return@playToServer
            if (!player.isSpectator && rocket.firstPassenger === player && payload.yaw.isFinite() &&
                payload.pitch.isFinite() && payload.pitch in -90f..90f) rocket.steer(payload.yaw, payload.pitch)
        }
    }

    private fun ridden(context: IPayloadContext): Pair<ServerPlayer, RocketEntity>? {
        val player = context.player() as? ServerPlayer ?: return null
        val rocket = player.vehicle as? RocketEntity ?: return null
        return if (player.isAlive && rocket.isAlive) player to rocket else null
    }
}
