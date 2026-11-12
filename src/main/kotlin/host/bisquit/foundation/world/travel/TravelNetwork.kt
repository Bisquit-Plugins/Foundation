package host.bisquit.foundation.world.travel

import host.bisquit.foundation.Foundation
import io.netty.buffer.ByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.server.level.ServerPlayer
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent

/** The [LanderKey] bits a lander's rider holds, sent whenever they change. */
data class LanderKeysPayload(val keys: Int) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<LanderKeysPayload>(Foundation.id("lander_keys"))
        val CODEC: StreamCodec<ByteBuf, LanderKeysPayload> = ByteBufCodecs.VAR_INT.map(::LanderKeysPayload, LanderKeysPayload::keys)
    }
}

internal object TravelNetwork {
    fun register(event: RegisterPayloadHandlersEvent) {
        event.registrar("1").playToServer(LanderKeysPayload.TYPE, LanderKeysPayload.CODEC) { payload, context ->
            val player = context.player() as? ServerPlayer ?: return@playToServer
            val lander = player.vehicle as? Lander ?: return@playToServer
            if (player.isAlive && !player.isSpectator && lander.isAlive && lander.firstPassenger === player &&
                payload.keys in 0 until (1 shl LanderKey.entries.size)) lander.keys = payload.keys
        }
    }
}
