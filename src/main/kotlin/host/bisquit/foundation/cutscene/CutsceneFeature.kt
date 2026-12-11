package host.bisquit.foundation.cutscene

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.cutscene.client.CutsceneClient
import host.bisquit.foundation.cutscene.test.CutsceneGameTests
import io.netty.buffer.ByteBuf
import net.minecraft.commands.CommandPermissionLevels
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.commands.Commands.argument
import net.minecraft.commands.Commands.literal
import net.minecraft.commands.arguments.EntityArgument
import net.minecraft.network.chat.Component
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Entity
import net.minecraft.world.phys.Vec3
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.RegisterCommandsEvent
import net.neoforged.neoforge.event.entity.player.PlayerEvent
import net.neoforged.neoforge.event.tick.ServerTickEvent
import net.neoforged.neoforge.network.PacketDistributor
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent
import java.util.UUID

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

/** Sent by a client when its cutscene ends or is skipped. */
data object CutsceneFinishedPayload : CustomPacketPayload {
    val TYPE = CustomPacketPayload.Type<CutsceneFinishedPayload>(Foundation.id("cutscene_finished"))
    val CODEC: StreamCodec<ByteBuf, CutsceneFinishedPayload> = StreamCodec.unit(CutsceneFinishedPayload)

    override fun type() = TYPE
}

/**
 * Films rendered live by the client instead of shipped as video: `/cutscene <name> [targets]` plays one. While a
 * player watches, they float where they are, and an arrival vehicle carrying them holds in the sky.
 */
object CutsceneFeature : Feature {
    /** How long a viewer floats at most, should their client never report the end. */
    private const val MAX_TICKS = 60 * 20

    private class Viewing(val until: Int, val floated: Boolean)

    private val viewers = mutableMapOf<UUID, Viewing>()

    override val gameTests = listOf(CutsceneGameTests::class.java)

    override fun register(modBus: IEventBus) {
        if (FMLEnvironment.getDist().isClient) CutsceneClient.register(modBus)
        modBus.addListener { event: RegisterPayloadHandlersEvent ->
            val registrar = event.registrar("1")
            registrar.playToClient(PlayCutscenePayload.TYPE, PlayCutscenePayload.CODEC) { payload, _ ->
                if (FMLEnvironment.getDist().isClient) CutsceneClient.play(payload.cutscene)
            }
            registrar.playToServer(CutsceneFinishedPayload.TYPE, CutsceneFinishedPayload.CODEC) { _, context ->
                (context.player() as? ServerPlayer)?.let(::finish)
            }
        }
        NeoForge.EVENT_BUS.addListener(::commands)
        NeoForge.EVENT_BUS.addListener { event: PlayerEvent.PlayerLoggedOutEvent -> (event.entity as? ServerPlayer)?.let(::finish) }
        NeoForge.EVENT_BUS.addListener { event: ServerTickEvent.Post ->
            val server = event.server
            viewers.filterValues { it.until < server.tickCount }.keys
                .forEach { id -> server.playerList.getPlayer(id)?.let(::finish) ?: viewers.remove(id) }
        }
    }

    /** Plays [cutscene] for [player] and keeps them floating until it ends. */
    fun play(player: ServerPlayer, cutscene: Cutscene) {
        val floated = viewers[player.uuid]?.floated ?: player.isNoGravity
        viewers[player.uuid] = Viewing(player.level().server.tickCount + MAX_TICKS, floated)
        player.isNoGravity = true
        player.deltaMovement = Vec3.ZERO
        player.needsSync = true
        PacketDistributor.sendToPlayer(player, PlayCutscenePayload(cutscene))
    }

    fun watching(entity: Entity) = entity.uuid in viewers

    /** Ends [player]'s cutscene: they fall again unless they floated before it. */
    fun finish(player: ServerPlayer) {
        val viewing = viewers.remove(player.uuid) ?: return
        player.isNoGravity = viewing.floated
    }

    private fun commands(event: RegisterCommandsEvent) {
        val root = literal("cutscene").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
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
        players.forEach { play(it, cutscene) }
        source.sendSuccess({ Component.translatable("commands.foundation.cutscene.success", cutscene.id, players.size) }, true)
        return players.size
    }
}
