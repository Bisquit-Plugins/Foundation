package host.bisquit.foundation.map

import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.rocket.RocketEntity
import host.bisquit.foundation.space.CelestialBodies
import host.bisquit.foundation.space.CelestialBody
import host.bisquit.foundation.space.CelestialBody.Kind
import host.bisquit.foundation.space.celestialBodies
import host.bisquit.foundation.space.celestialBody
import net.minecraft.core.Holder
import net.minecraft.core.Registry
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerPlayer
import net.neoforged.bus.api.Event
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.transfer.ResourceHandlerUtil
import net.neoforged.neoforge.network.PacketDistributor
import java.util.UUID
import java.util.WeakHashMap
import kotlin.jvm.optionals.getOrNull

/**
 * The server side of travelling with the celestial map. Rocket code calls [open] when a rocket reaches space. The
 * player's pick is checked against what they were offered, and a valid one posts [DestinationChosenEvent].
 */
object CelestialMap {
    /** Where the map gets space stations from. The station feature replaces the default, which has none. */
    var stations: SpaceStations = SpaceStations.None

    internal val offers = HashMap<UUID, TravelOffer>()
    private val sent = WeakHashMap<ServerPlayer, Pair<UUID?, OpenMapPayload>>()

    /** Opens the map for [player] in travel mode, offering every body a rocket of [tier] can reach. */
    fun open(player: ServerPlayer, tier: Int, canCreateStations: Boolean = true) {
        send(player, offer(player, tier, canCreateStations))
    }

    /** Bodies other than stations that a rocket of [tier] can land on. */
    fun destinationsForTier(registry: Registry<CelestialBody>, tier: Int): Set<ResourceKey<CelestialBody>> =
        registry.entrySet().filter { (key, body) -> body.kind != Kind.STATION && body.reachableWith(tier) &&
            (key != CelestialBodies.OVERWORLD || !AdminConfig.disableRocketsToOverworld.get()) }.mapTo(HashSet()) { it.key }

    /** Records what [player] may pick: [destinationsForTier], plus station bodies around which they can see a station. */
    internal fun offer(player: ServerPlayer, tier: Int, canCreateStations: Boolean): TravelOffer {
        val registry = player.registryAccess().celestialBodies
        val rocket = player.vehicle as? RocketEntity
        val map = MapBodies(registry)
        val source = map[player.level().celestialBody?.key() ?: CelestialBodies.OVERWORLD]
        fun reachable(key: ResourceKey<CelestialBody>, body: CelestialBody) = if (rocket == null || source == null) body.reachableWith(tier)
            else map[key]?.let { target -> MapRoute.between(map, source, target, tier, rocket.engine, rocket.fuel, player.abilities.instabuild) }
                ?.let { body.reachable && providerAllows(map, source, map[key], tier) && it.tier <= tier && it.allowed } == true
        val stationBodies = registry.entrySet()
            .filter { (key, body) -> body.kind == Kind.STATION && reachable(key, body) && body.parent?.let { stations.visible(player,
                it).isNotEmpty() } == true }
            .map { it.key }
        val planets = registry.entrySet().filter { (key, body) -> body.kind != Kind.STATION && reachable(key, body) &&
            (key != CelestialBodies.OVERWORLD || !AdminConfig.disableRocketsToOverworld.get()) }.map { it.key }
        return TravelOffer(tier, (planets + stationBodies).toSet(), canCreateStations).also { offers[player.uuid] = it }
    }

    /** Posts [DestinationChosenEvent] if [player] was offered [key] (and, for a station body, can see [station]). */
    internal fun choose(player: ServerPlayer, key: ResourceKey<CelestialBody>, station: Int?): Boolean {
        val offer = offers[player.uuid] ?: return false
        val holder = player.registryAccess().celestialBodies.get(key).getOrNull() ?: return false
        val body = holder.value()
        val rocket = player.vehicle as? RocketEntity
        val map = MapBodies(player.registryAccess().celestialBodies)
        val route = rocket?.let { ship -> map[player.level().celestialBody?.key() ?: CelestialBodies.OVERWORLD]?.let { source ->
            map[key]?.let { target -> MapRoute.between(map, source, target, offer.tier, ship.engine, ship.fuel, player.abilities.instabuild) }
        } }
        val source = map[player.level().celestialBody?.key() ?: CelestialBodies.OVERWORLD]
        val valid = key in offer.bodies && body.reachable && (route?.let { providerAllows(map, source, map[key],
            offer.tier) && it.tier <= offer.tier && it.allowed } ?: body.reachableWith(offer.tier)) &&
            (key != CelestialBodies.OVERWORLD || !AdminConfig.disableRocketsToOverworld.get()) && when (body.kind) {
            Kind.STATION -> station != null && body.parent?.let { planet -> stations.visible(player, planet).any { it.id == station } } == true
            else -> station == null
        }
        if (!valid) return false
        if (rocket != null && route != null) ResourceHandlerUtil.extractFirst(rocket.fuelTank, { true }, (rocket.fuel - route.fuel).coerceAtLeast(0), null)
        forget(player.uuid)
        NeoForge.EVENT_BUS.post(DestinationChosenEvent(player, holder, station))
        return true
    }

    internal fun createStation(player: ServerPlayer, planet: ResourceKey<CelestialBody>) {
        val offer = offers[player.uuid] ?: return
        if (offer.canCreateStations && planet in offer.bodies && stations.cost(player, planet) != null && stations.create(player, planet)) reopen(player)
    }

    internal fun renameStation(player: ServerPlayer, station: Int, name: String) {
        if (player.uuid in offers && stations.rename(player, station, name)) reopen(player)
    }

    /** Sends [player] their offer again, recomputed, so the open map shows new stations or recovers from a refused pick. */
    internal fun reopen(player: ServerPlayer) {
        val offer = offers[player.uuid] ?: return
        send(player, offer(player, offer.tier, offer.canCreateStations))
    }

    internal fun forget(player: UUID) {
        offers.remove(player)
        sent.keys.removeIf { it.uuid == player }
    }

    internal fun screenClosed(player: ServerPlayer) { sent.remove(player) }

    private fun send(player: ServerPlayer, offer: TravelOffer) {
        val registry = player.registryAccess().celestialBodies
        val hosts = registry.mapNotNullTo(HashSet()) { body -> body.parent.takeIf { body.kind == Kind.STATION } }
        val visible = hosts.associateWith { stations.visible(player, it) }.filterValues { it.isNotEmpty() }
        val costs = hosts.filter { offer.canCreateStations && it in offer.bodies }
            .mapNotNull { planet -> stations.cost(player, planet)?.let { planet to it } }.toMap()
        deliver(player, OpenMapPayload(offer.tier, offer.bodies.toList(), offer.canCreateStations, visible, costs))
    }

    internal fun deliver(player: ServerPlayer, payload: OpenMapPayload): Boolean {
        val next = player.vehicle?.uuid to payload
        if (sent[player] == next) return false
        PacketDistributor.sendToPlayer(player, payload)
        sent[player] = next
        return true
    }

    private fun CelestialBody.reachableWith(tier: Int) = this.tier?.let { it <= tier } == true

    private fun providerAllows(bodies: MapBodies, source: MapBody?, target: MapBody?, tier: Int): Boolean {
        target ?: return false
        if (target.body.kind != Kind.STATION) return target.body.reachable
        val planet = bodies.parentOf(target) ?: return false
        return source?.key == planet.key || source?.body?.kind == Kind.STATION && bodies.parentOf(source)?.key == planet.key || planet.body.reachableWith(tier)
    }
}

/** What one player may pick on a map opened for travel. */
internal data class TravelOffer(val tier: Int, val bodies: Set<ResourceKey<CelestialBody>>, val canCreateStations: Boolean)

/**
 * Posted on the NeoForge bus when a player picks a destination on the travel map and the server accepts it. [station]
 * is the id of the chosen station when [body] is a station body, otherwise null.
 */
class DestinationChosenEvent(val player: ServerPlayer, val body: Holder.Reference<CelestialBody>, val station: Int?) : Event()
