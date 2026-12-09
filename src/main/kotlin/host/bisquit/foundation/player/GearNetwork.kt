package host.bisquit.foundation.player

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.player.client.ClientGear
import net.minecraft.core.UUIDUtil
import net.minecraft.core.component.DataComponents
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.ItemStack
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent
import java.util.UUID

internal object OpenGearPayload : CustomPacketPayload {
    val TYPE = CustomPacketPayload.Type<OpenGearPayload>(Foundation.id("open_player_gear"))
    val CODEC: StreamCodec<RegistryFriendlyByteBuf, OpenGearPayload> = StreamCodec.unit(this)
    override fun type() = TYPE
}

internal data class GearPayload(val player: UUID, val stacks: List<ItemStack>) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<GearPayload>(Foundation.id("player_gear"))
        val CODEC = object : StreamCodec<RegistryFriendlyByteBuf, GearPayload> {
            override fun decode(buffer: RegistryFriendlyByteBuf) = GearPayload(
                UUIDUtil.STREAM_CODEC.decode(buffer),
                GearSlot.entries.map { ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer) },
            )

            override fun encode(buffer: RegistryFriendlyByteBuf, value: GearPayload) {
                UUIDUtil.STREAM_CODEC.encode(buffer, value.player)
                GearSlot.entries.forEach {
                    val visible = value.stacks[it.ordinal].copy()
                    visible.remove(DataComponents.CUSTOM_DATA)
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, visible)
                }
            }
        }

        fun of(player: ServerPlayer) = GearPayload(player.uuid, GearSlot.entries.map { PlayerGear.inventory(player)[it].copy() })
    }
}

internal object GearNetwork {
    fun register(event: RegisterPayloadHandlersEvent) {
        val registrar = event.registrar("1")
        registrar.playToServer(OpenGearPayload.TYPE, OpenGearPayload.CODEC) { _, context ->
            val player = context.player()
            if (player is ServerPlayer && player.isAlive && !player.isSpectator && player.containerMenu !is GearMenu) PlayerGear.open(player)
        }
        registrar.playToClient(GearPayload.TYPE, GearPayload.CODEC) { payload, _ ->
            if (FMLEnvironment.getDist().isClient) ClientGear.update(payload)
        }
    }
}
