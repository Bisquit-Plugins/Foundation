package host.bisquit.foundation.map

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.map.client.MapClient
import host.bisquit.foundation.rocket.RocketEntity
import host.bisquit.foundation.space.CelestialBodies
import host.bisquit.foundation.space.CelestialBody
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerPlayer
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.common.crafting.SizedIngredient
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent
import net.neoforged.neoforge.network.handling.IPayloadContext
import java.util.Optional
import kotlin.jvm.optionals.getOrNull

private val KEY = ResourceKey.streamCodec(CelestialBodies.REGISTRY)

internal data object MapScreenClosed : CustomPacketPayload {
    override fun type() = TYPE
    val TYPE = CustomPacketPayload.Type<MapScreenClosed>(Foundation.id("map_screen_closed"))
    val CODEC: StreamCodec<RegistryFriendlyByteBuf, MapScreenClosed> = StreamCodec.unit(this)
}

/**
 * Opens (or updates) the travel map. [stations] and [costs] are keyed by the planet a station orbits: the stations
 * the player can go to, and what building one costs where they may build.
 */
internal data class OpenMapPayload(
    val tier: Int,
    val bodies: List<ResourceKey<CelestialBody>>,
    val canCreateStations: Boolean,
    val stations: Map<ResourceKey<CelestialBody>, List<Station>>,
    val costs: Map<ResourceKey<CelestialBody>, List<SizedIngredient>>,
) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<OpenMapPayload>(Foundation.id("open_celestial_map"))
        private val STATIONS = ByteBufCodecs.map(::HashMap, KEY, Station.STREAM_CODEC.apply(ByteBufCodecs.list()))
        private val COSTS = ByteBufCodecs.map(::HashMap, KEY, SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list()))
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, OpenMapPayload> = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, OpenMapPayload::tier,
            KEY.apply(ByteBufCodecs.list()), OpenMapPayload::bodies,
            ByteBufCodecs.BOOL, OpenMapPayload::canCreateStations,
            STATIONS, { HashMap(it.stations) },
            COSTS, { HashMap(it.costs) },
            ::OpenMapPayload,
        )
    }
}

internal data class ChooseDestinationPayload(val body: ResourceKey<CelestialBody>, val station: Int?) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<ChooseDestinationPayload>(Foundation.id("choose_destination"))
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, ChooseDestinationPayload> = StreamCodec.composite(
            KEY, ChooseDestinationPayload::body,
            ByteBufCodecs.optional(ByteBufCodecs.VAR_INT), { Optional.ofNullable(it.station) },
        ) { body, station -> ChooseDestinationPayload(body, station.getOrNull()) }
    }
}

internal data class CreateStationPayload(val planet: ResourceKey<CelestialBody>) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<CreateStationPayload>(Foundation.id("create_station"))
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, CreateStationPayload> = KEY.map(::CreateStationPayload, CreateStationPayload::planet).cast()
    }
}

internal data class RenameStationPayload(val station: Int, val name: String) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<RenameStationPayload>(Foundation.id("rename_station"))
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, RenameStationPayload> = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RenameStationPayload::station,
            ByteBufCodecs.stringUtf8(Station.MAX_NAME_LENGTH), RenameStationPayload::name,
            ::RenameStationPayload,
        )
    }
}

internal object MapNetwork {
    fun register(event: RegisterPayloadHandlersEvent) {
        val registrar = event.registrar("1")
        registrar.playToServer(MapScreenClosed.TYPE, MapScreenClosed.CODEC) { _, context ->
            context.serverPlayer(CelestialMap::screenClosed)
        }
        registrar.playToClient(OpenMapPayload.TYPE, OpenMapPayload.CODEC) { payload, _ ->
            if (FMLEnvironment.getDist().isClient) MapClient.openTravel(payload)
        }
        registrar.playToServer(ChooseDestinationPayload.TYPE, ChooseDestinationPayload.CODEC) { payload, context ->
            context.serverPlayer { CelestialMap.choose(it, payload.body, payload.station) }
        }
        registrar.playToServer(CreateStationPayload.TYPE, CreateStationPayload.CODEC) { payload, context ->
            context.serverPlayer { player ->
                val key = "foundation:station_create"
                val now = player.server.overworld().gameTime
                if (!player.persistentData.contains(key) || now - player.persistentData.getLong(key) >= 20) {
                    player.persistentData.putLong(key, now)
                    CelestialMap.createStation(player, payload.planet)
                }
            }
        }
        registrar.playToServer(RenameStationPayload.TYPE, RenameStationPayload.CODEC) { payload, context ->
            context.serverPlayer { player ->
                if (payload.station > 0 && payload.name.length <= Station.MAX_NAME_LENGTH &&
                    payload.name.none { it.isISOControl() || it == '§' }) CelestialMap.renameStation(player, payload.station, payload.name)
            }
        }
    }

    private fun IPayloadContext.serverPlayer(action: (ServerPlayer) -> Unit) {
        val player = player() as? ServerPlayer ?: return
        if (!player.isAlive || player.isSpectator) return
        val rocket = player.vehicle as? RocketEntity ?: return
        if (!rocket.isAlive || rocket.phase != RocketEntity.Phase.EXITED ||
            CelestialMap.offers[player.uuid]?.tier != rocket.tier.tier) return
        action(player)
    }
}
