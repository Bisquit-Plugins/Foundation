package host.bisquit.foundation.cutscene

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.cutscene.client.CutsceneClient
import io.netty.buffer.ByteBuf
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands.argument
import net.minecraft.commands.Commands.literal
import net.minecraft.commands.arguments.EntityArgument
import net.minecraft.network.chat.Component
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.server.level.ServerPlayer
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.RegisterCommandsEvent
import net.neoforged.neoforge.network.PacketDistributor
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent

/** The cutscenes the client draws itself, by the name `/cutscene` takes. */
enum class Cutscene(val id: String) {
    MOON_FLIGHT("moon_flight"),
    EARTH_RETURN("earth_return"),
}

data class PlayCutscenePayload(val cutscene: Cutscene) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<PlayCutscenePayload>(Foundation.id("play_cutscene"))
        val CODEC: StreamCodec<ByteBuf, PlayCutscenePayload> = ByteBufCodecs.idMapper({ Cutscene.entries[it] }, Cutscene::ordinal)
            .map(::PlayCutscenePayload, PlayCutscenePayload::cutscene)
    }
}

/** Films rendered live by the client instead of shipped as video: `/cutscene <name> [targets]` plays one. */
object CutsceneFeature : Feature {
    override fun register(modBus: IEventBus) {
        modBus.addListener { event: RegisterPayloadHandlersEvent ->
            event.registrar("1").playToClient(PlayCutscenePayload.TYPE, PlayCutscenePayload.CODEC) { payload, _ ->
                if (FMLEnvironment.dist.isClient) CutsceneClient.play(payload.cutscene)
            }
        }
        NeoForge.EVENT_BUS.addListener(::commands)
    }

    private fun commands(event: RegisterCommandsEvent) {
        val root = literal("cutscene").requires { it.hasPermission(2) }
        Cutscene.entries.forEach { cutscene ->
            root.then(literal(cutscene.id)
                .executes { play(it.source, listOf(it.source.playerOrException), cutscene) }
                .then(argument("targets", EntityArgument.players()).executes {
                    play(it.source, EntityArgument.getPlayers(it, "targets"), cutscene)
                }))
        }
        event.dispatcher.register(root)
    }

    private fun play(source: CommandSourceStack, players: Collection<ServerPlayer>, cutscene: Cutscene): Int {
        players.forEach { PacketDistributor.sendToPlayer(it, PlayCutscenePayload(cutscene)) }
        source.sendSuccess({ Component.translatable("commands.foundation.cutscene.success", cutscene.id, players.size) }, true)
        return players.size
    }
}
