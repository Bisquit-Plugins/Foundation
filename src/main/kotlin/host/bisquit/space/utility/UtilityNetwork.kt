package host.bisquit.space.utility

import host.bisquit.space.BisquitSpace
import host.bisquit.space.machine.MachineMenu
import io.netty.buffer.ByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.player.Player
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.network.PacketDistributor
import host.bisquit.space.utility.client.PainterColors

data class PainterButtonPayload(val button: Int) : CustomPacketPayload {
    override fun type() = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<PainterButtonPayload>(BisquitSpace.id("painter_button"))
        val CODEC: StreamCodec<ByteBuf, PainterButtonPayload> = ByteBufCodecs.VAR_INT.map(::PainterButtonPayload, PainterButtonPayload::button)
    }
}

data class PlatformMovePayload(val direction: Int) : CustomPacketPayload {
    override fun type() = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<PlatformMovePayload>(BisquitSpace.id("platform_move"))
        val CODEC: StreamCodec<ByteBuf, PlatformMovePayload> = ByteBufCodecs.VAR_INT.map(::PlatformMovePayload, PlatformMovePayload::direction)
    }
}

internal object UtilityNetwork {
    fun syncPaint(player: Player) {
        if (player is ServerPlayer) PacketDistributor.sendToPlayer(player, PanelColorPayload(player.getData(UtilityFeature.panelColor)))
    }

    fun register(event: RegisterPayloadHandlersEvent) {
        val registrar = event.registrar("1")
        registrar.playToServer(PainterButtonPayload.TYPE, PainterButtonPayload.CODEC) { payload, context ->
            val player = context.player()
            if (!player.isAlive || player.isSpectator) return@playToServer
            val menu = player.containerMenu as? MachineMenu<*>
            val painter = menu?.machine as? PainterBlockEntity
            if (painter != null && player.isAlive && menu.stillValid(player) && payload.button in 0..2) painter.button(payload.button, player)
        }
        registrar.playToServer(PlatformMovePayload.TYPE, PlatformMovePayload.CODEC) { payload, context ->
            val player = context.player()
            if (!player.isAlive || player.isSpectator) return@playToServer
            val now = player.level().gameTime
            val key = "bisquitspace:platform_request"
            if (player.persistentData.contains(key) && now - player.persistentData.getLong(key) < 10) return@playToServer
            player.persistentData.putLong(key, now)
            if (payload.direction == -1 || payload.direction == 1) PlatformBlockEntity.under(player)?.start(player, payload.direction)
        }
        registrar.playToClient(PanelColorPayload.TYPE, PanelColorPayload.CODEC) { payload, _ ->
            if (FMLEnvironment.dist.isClient) PainterColors.setPanelColor(payload.color)
        }
    }
}

data class PanelColorPayload(val color: Int) : CustomPacketPayload {
    override fun type() = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<PanelColorPayload>(BisquitSpace.id("lighting_panel_color"))
        val CODEC: StreamCodec<ByteBuf, PanelColorPayload> = ByteBufCodecs.INT.map(::PanelColorPayload, PanelColorPayload::color)
    }
}
