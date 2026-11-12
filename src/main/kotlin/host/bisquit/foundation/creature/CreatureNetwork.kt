package host.bisquit.foundation.creature

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.creature.client.CreatureClient
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.chat.Component
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.server.level.ServerPlayer
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.network.PacketDistributor
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent

enum class SlimelingAction { SIT, NAME, GROW, BREED, STRENGTHEN, HEAL, INVENTORY }

internal data class SlimelingActionPayload(val entity: Int, val action: SlimelingAction, val name: String = "") : CustomPacketPayload {
    override fun type() = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<SlimelingActionPayload>(Foundation.id("slimeling_action"))
        val CODEC = object : StreamCodec<RegistryFriendlyByteBuf, SlimelingActionPayload> {
            override fun decode(buffer: RegistryFriendlyByteBuf) = SlimelingActionPayload(buffer.readVarInt(),
                buffer.readEnum(SlimelingAction::class.java), buffer.readUtf(30))
            override fun encode(buffer: RegistryFriendlyByteBuf, value: SlimelingActionPayload) {
                buffer.writeVarInt(value.entity)
                buffer.writeEnum(value.action)
                buffer.writeUtf(value.name, 30)
            }
        }
    }
}

internal data class SlimelingScreenPayload(val entity: Int, val feeding: Boolean) : CustomPacketPayload {
    override fun type() = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<SlimelingScreenPayload>(Foundation.id("slimeling_screen"))
        val CODEC = object : StreamCodec<RegistryFriendlyByteBuf, SlimelingScreenPayload> {
            override fun decode(buffer: RegistryFriendlyByteBuf) = SlimelingScreenPayload(buffer.readVarInt(), buffer.readBoolean())
            override fun encode(buffer: RegistryFriendlyByteBuf, value: SlimelingScreenPayload) {
                buffer.writeVarInt(value.entity)
                buffer.writeBoolean(value.feeding)
            }
        }
    }
}

internal object CreatureNetwork {
    fun openStats(player: ServerPlayer, slimeling: Slimeling, feeding: Boolean) =
        PacketDistributor.sendToPlayer(player, SlimelingScreenPayload(slimeling.id, feeding))

    fun register(event: RegisterPayloadHandlersEvent) {
        val registrar = event.registrar("1")
        registrar.playToServer(SlimelingActionPayload.TYPE, SlimelingActionPayload.CODEC) { payload, context ->
            val player = context.player() as? ServerPlayer
            val slimeling = player?.level()?.getEntity(payload.entity) as? Slimeling
            if (player != null && player.isAlive && !player.isSpectator && slimeling != null && slimeling.isAlive &&
                player.level().isLoaded(slimeling.blockPosition()) && slimeling.isOwnedBy(player) && slimeling.distanceToSqr(player) <= 64.0 &&
                payload.name.length <= 30) {
                when (payload.action) {
                    SlimelingAction.SIT -> slimeling.toggleSitting()
                    SlimelingAction.NAME -> slimeling.customName = payload.name.filter { it >= ' ' && it != '§' }.take(30)
                        .takeIf(String::isNotBlank)?.let(Component::literal)
                    SlimelingAction.INVENTORY -> if ((player.containerMenu as? CreatureMenu)?.creature !== slimeling) CreatureMenu.open(player, slimeling)
                    else -> slimeling.feed(payload.action, player)
                }
            }
        }
        registrar.playToClient(SlimelingScreenPayload.TYPE, SlimelingScreenPayload.CODEC) { payload, _ ->
            if (FMLEnvironment.dist.isClient) CreatureClient.openStats(payload)
        }
    }
}
