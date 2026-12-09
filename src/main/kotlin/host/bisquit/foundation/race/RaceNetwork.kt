package host.bisquit.foundation.race

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.gadget.FlagDesign
import host.bisquit.foundation.race.client.RaceClient
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.server.level.ServerPlayer
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent
import java.util.UUID
import kotlin.jvm.optionals.getOrNull

/** Keeps malformed dimensions representable until server validation, without allocating from untrusted dimensions. */
internal data class RaceAppearance(val name: String, val color: RaceColor, val width: Int, val height: Int, val pixels: List<Int>) {
    constructor(name: String, color: RaceColor, flag: FlagDesign) : this(name, color, flag.width, flag.height, flag.colors)

    fun flag(): FlagDesign? = if (width == RaceTeam.FLAG_WIDTH && height == RaceTeam.FLAG_HEIGHT &&
        pixels.size == RaceTeam.FLAG_WIDTH * RaceTeam.FLAG_HEIGHT && pixels.all { it in 0..0xffffff }
    ) FlagDesign(width, height, pixels.toList()) else null

    companion object {
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, RaceAppearance> = StreamCodec.of(
            { buf, value ->
                buf.writeUtf(value.name, RaceTeam.MAX_NAME_LENGTH)
                buf.writeDouble(value.color.red)
                buf.writeDouble(value.color.green)
                buf.writeDouble(value.color.blue)
                buf.writeVarInt(value.width)
                buf.writeVarInt(value.height)
                buf.writeVarIntArray(value.pixels.toIntArray())
            },
            { buf -> RaceAppearance(buf.readUtf(RaceTeam.MAX_NAME_LENGTH), RaceColor(buf.readDouble(), buf.readDouble(), buf.readDouble()),
                buf.readVarInt(), buf.readVarInt(), buf.readVarIntArray(RaceTeam.FLAG_WIDTH * RaceTeam.FLAG_HEIGHT).toList()) },
        )
    }
}

internal data class CreateRacePayload(val appearance: RaceAppearance) : CustomPacketPayload {
    override fun type() = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<CreateRacePayload>(Foundation.id("create_race"))
        val CODEC = RaceAppearance.CODEC.map(::CreateRacePayload, CreateRacePayload::appearance)
    }
}

internal data class EditRacePayload(val team: Int, val appearance: RaceAppearance) : CustomPacketPayload {
    override fun type() = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<EditRacePayload>(Foundation.id("edit_race"))
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, EditRacePayload> = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, EditRacePayload::team, RaceAppearance.CODEC, EditRacePayload::appearance, ::EditRacePayload,
        )
    }
}

internal data class InviteRacePayload(val team: Int, val player: UUID) : CustomPacketPayload {
    override fun type() = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<InviteRacePayload>(Foundation.id("invite_race"))
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, InviteRacePayload> = StreamCodec.of(
            { buf, value -> buf.writeVarInt(value.team); buf.writeUUID(value.player) },
            { buf -> InviteRacePayload(buf.readVarInt(), buf.readUUID()) },
        )
    }
}

internal data class RemoveRacePayload(val team: Int, val member: UUID) : CustomPacketPayload {
    override fun type() = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<RemoveRacePayload>(Foundation.id("remove_race_member"))
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, RemoveRacePayload> = StreamCodec.of(
            { buf, value -> buf.writeVarInt(value.team); buf.writeUUID(value.member) },
            { buf -> RemoveRacePayload(buf.readVarInt(), buf.readUUID()) },
        )
    }
}

internal data class AcceptRacePayload(val team: Int) : CustomPacketPayload {
    override fun type() = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<AcceptRacePayload>(Foundation.id("accept_race"))
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, AcceptRacePayload> = ByteBufCodecs.VAR_INT.map(::AcceptRacePayload, AcceptRacePayload::team).cast()
    }
}

internal data object LeaveRacePayload : CustomPacketPayload {
    override fun type() = TYPE
    val TYPE = CustomPacketPayload.Type<LeaveRacePayload>(Foundation.id("leave_race"))
    val CODEC: StreamCodec<RegistryFriendlyByteBuf, LeaveRacePayload> = StreamCodec.unit(this)
}

internal data class RequestRacePayload(val open: Int) : CustomPacketPayload {
    override fun type() = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<RequestRacePayload>(Foundation.id("request_races"))
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, RequestRacePayload> = ByteBufCodecs.VAR_INT.map(::RequestRacePayload, RequestRacePayload::open).cast()
    }
}

internal data class RaceTeamPayload(val team: RaceTeam) : CustomPacketPayload {
    override fun type() = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<RaceTeamPayload>(Foundation.id("race_team"))
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, RaceTeamPayload> = ByteBufCodecs.fromCodecWithRegistries(RaceTeam.CODEC).map(::RaceTeamPayload, RaceTeamPayload::team)
    }
}

internal data class RemoveRaceSyncPayload(val team: Int) : CustomPacketPayload {
    override fun type() = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<RemoveRaceSyncPayload>(Foundation.id("race_deleted"))
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, RemoveRaceSyncPayload> = ByteBufCodecs.VAR_INT.map(::RemoveRaceSyncPayload,
            RemoveRaceSyncPayload::team).cast()
    }
}

internal data class RaceStatusPayload(val own: Int, val invited: Int, val open: Int) : CustomPacketPayload {
    override fun type() = TYPE
    companion object {
        const val NONE = 0
        const val EDITOR = 1
        const val JOIN = 2
        val TYPE = CustomPacketPayload.Type<RaceStatusPayload>(Foundation.id("race_status"))
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, RaceStatusPayload> = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RaceStatusPayload::own, ByteBufCodecs.VAR_INT, RaceStatusPayload::invited,
            ByteBufCodecs.VAR_INT, RaceStatusPayload::open, ::RaceStatusPayload,
        )
    }
}

internal object RaceNetwork {
    fun register(event: RegisterPayloadHandlersEvent) {
        val registrar = event.registrar("1")
        registrar.playToServer(CreateRacePayload.TYPE, CreateRacePayload.CODEC) { payload, context ->
            (context.player() as? ServerPlayer)?.let { player -> mutate(player) {
                val appearance = payload.appearance
                appearance.flag()?.let { data -> SpaceRaces.data(player.level()).create(player.uuid, player.gameProfile.name, appearance.name,
                    appearance.color, data) } != null
            } }
        }
        registrar.playToServer(EditRacePayload.TYPE, EditRacePayload.CODEC) { payload, context ->
            (context.player() as? ServerPlayer)?.let { player -> mutate(player) {
                val appearance = payload.appearance
                appearance.flag()?.let { SpaceRaces.data(player.level()).edit(player.uuid, payload.team, appearance.name, appearance.color, it) } == true
            } }
        }
        registrar.playToServer(InviteRacePayload.TYPE, InviteRacePayload.CODEC) { payload, context ->
            (context.player() as? ServerPlayer)?.let { player -> mutate(player) { SpaceRaces.invite(player, payload) } }
        }
        registrar.playToServer(AcceptRacePayload.TYPE, AcceptRacePayload.CODEC) { payload, context ->
            (context.player() as? ServerPlayer)?.let { player -> mutate(player) { SpaceRaces.accept(player, payload.team) } }
        }
        registrar.playToServer(RemoveRacePayload.TYPE, RemoveRacePayload.CODEC) { payload, context ->
            (context.player() as? ServerPlayer)?.let { player -> mutate(player) { SpaceRaces.remove(player, payload) } }
        }
        registrar.playToServer(LeaveRacePayload.TYPE, LeaveRacePayload.CODEC) { _, context ->
            (context.player() as? ServerPlayer)?.let { player -> mutate(player) { SpaceRaces.data(player.level()).leave(player.uuid) } }
        }
        registrar.playToServer(RequestRacePayload.TYPE, RequestRacePayload.CODEC) { payload, context ->
            (context.player() as? ServerPlayer)?.let { player ->
                if (player.isAlive && !player.isSpectator && payload.open in RaceStatusPayload.NONE..RaceStatusPayload.JOIN) {
                    val key = "foundation:race_request"
                    val now = player.level().server.overworld().gameTime
                    if (player.persistentData.getLong(key).getOrNull()?.let { now - it < 20 } == true) return@playToServer
                    player.persistentData.putLong(key, now)
                    if (payload.open == RaceStatusPayload.NONE) SpaceRaces.refresh(player)
                    else {
                        SpaceRaces.sync(player)
                        SpaceRaces.status(player, payload.open)
                    }
                }
            }
        }
        registrar.playToClient(RaceTeamPayload.TYPE, RaceTeamPayload.CODEC) { payload, _ ->
            if (FMLEnvironment.getDist().isClient) RaceClient.receive(payload)
        }
        registrar.playToClient(RemoveRaceSyncPayload.TYPE, RemoveRaceSyncPayload.CODEC) { payload, _ ->
            if (FMLEnvironment.getDist().isClient) RaceClient.remove(payload.team)
        }
        registrar.playToClient(RaceStatusPayload.TYPE, RaceStatusPayload.CODEC) { payload, _ ->
            if (FMLEnvironment.getDist().isClient) RaceClient.receive(payload)
        }
    }

    private fun mutate(player: ServerPlayer, action: () -> Boolean) {
        if (!player.isAlive || player.isSpectator) return
        val key = "foundation:race_mutation"
        val now = player.level().server.overworld().gameTime
        if (player.persistentData.getLong(key).getOrNull()?.let { now - it < 20 } == true) return
        player.persistentData.putLong(key, now)
        val change = SpaceRaces.Change(player.level().server)
        if (action()) {
            SpaceRaces.arrival(player)
            change.publish()
        }
    }
}
