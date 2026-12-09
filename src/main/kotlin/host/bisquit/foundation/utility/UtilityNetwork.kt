package host.bisquit.foundation.utility

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.machine.MachineMenu
import io.netty.buffer.ByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent

data class PainterButtonPayload(val button: Int) : CustomPacketPayload {
    override fun type() = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<PainterButtonPayload>(Foundation.id("painter_button"))
        val CODEC: StreamCodec<ByteBuf, PainterButtonPayload> = ByteBufCodecs.VAR_INT.map(::PainterButtonPayload, PainterButtonPayload::button)
    }
}

data class PlatformMovePayload(val direction: Int) : CustomPacketPayload {
    override fun type() = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<PlatformMovePayload>(Foundation.id("platform_move"))
        val CODEC: StreamCodec<ByteBuf, PlatformMovePayload> = ByteBufCodecs.VAR_INT.map(::PlatformMovePayload, PlatformMovePayload::direction)
    }
}

internal object UtilityNetwork {
    private const val PLATFORM_REQUEST = "foundation:platform_request"

    fun register(event: RegisterPayloadHandlersEvent) {
        val registrar = event.registrar("1")
        registrar.playToServer(PainterButtonPayload.TYPE, PainterButtonPayload.CODEC) { payload, context ->
            val player = context.player()
            if (!player.isAlive || player.isSpectator) return@playToServer
            val menu = player.containerMenu as? MachineMenu<*>
            val painter = menu?.machine as? PainterBlockEntity
            if (painter != null && menu.stillValid(player) && payload.button in 0..2) painter.button(payload.button, player)
        }
        registrar.playToServer(PlatformMovePayload.TYPE, PlatformMovePayload.CODEC) { payload, context ->
            val player = context.player()
            if (!player.isAlive || player.isSpectator) return@playToServer
            val now = player.level().gameTime
            val last = player.persistentData.getLong(PLATFORM_REQUEST)
            if (last.isPresent && now - last.get() < 10) return@playToServer
            player.persistentData.putLong(PLATFORM_REQUEST, now)
            if (payload.direction == -1 || payload.direction == 1) PlatformBlockEntity.under(player)?.start(player, payload.direction)
        }
    }
}
