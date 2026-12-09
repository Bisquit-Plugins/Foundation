package host.bisquit.foundation.world.station

import host.bisquit.foundation.map.SpaceStations
import host.bisquit.foundation.progress.ProgressTriggers
import host.bisquit.foundation.space.CelestialBody
import host.bisquit.foundation.space.celestialBodies
import host.bisquit.foundation.world.travel.Landing
import host.bisquit.foundation.world.travel.StationArrivals
import net.minecraft.core.Holder
import net.minecraft.resources.ResourceKey
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.phys.Vec3

/** Stations as the celestial map and travel see them, backed by the server's [StationBook]. */
internal object ServerStations : SpaceStations, StationArrivals {
    fun book(server: MinecraftServer): StationBook = server.dataStorage.computeIfAbsent(StationBook.TYPE)

    override fun visible(player: ServerPlayer, planet: ResourceKey<CelestialBody>) =
        StationOrbit.around(planet)?.let { orbit -> book(player.level().server).visible(player, orbit).map { it.shown } }.orEmpty()

    override fun cost(player: ServerPlayer, planet: ResourceKey<CelestialBody>) =
        StationOrbit.around(planet)?.let { book(player.level().server).cost(player, it) }

    override fun create(player: ServerPlayer, planet: ResourceKey<CelestialBody>): Boolean {
        val orbit = StationOrbit.around(planet) ?: return false
        val level = player.level().server.getLevel(orbit.dimension) ?: return false
        val station = book(player.level().server).build(player, orbit) ?: return false
        StationPlatform.place(level, station.center, orbit)
        ProgressTriggers.spaceStationCreated(player)
        return true
    }

    override fun rename(player: ServerPlayer, station: Int, name: String) = book(player.level().server).rename(player.uuid, station, name)

    /** Where `/dimensiontp` puts [player] in [orbit]: on their own station there, else the first one that admits them */
    fun landing(player: ServerPlayer, orbit: StationOrbit): Landing? {
        val book = book(player.level().server)
        val station = book.ownedBy(player.uuid, orbit) ?: book.visible(player, orbit).firstOrNull() ?: return null
        return landing(player, player.level().server.registryAccess().celestialBodies.getOrThrow(orbit.body), station.id)
    }

    /**
     * Where [player], dying in [orbit], respawns: at [spot] or where they died if the station there admits them, else on
     * their own station or the first one that admits them; null if none does.
     */
    fun respawn(player: ServerPlayer, orbit: StationOrbit, spot: Vec3?): Vec3? {
        val book = book(player.level().server)
        fun admitting(at: Vec3) = StationGrid.indexAt(at.x, at.z)?.let { book.at(orbit, it) }?.takeIf { it.admits(player) }
        if (spot != null && admitting(spot) != null) return spot
        val station = admitting(player.position()) ?: book.ownedBy(player.uuid, orbit) ?: book.visible(player, orbit).firstOrNull() ?: return null
        return Vec3.atBottomCenterOf(station.center).add(0.0, 1.0, 0.0)
    }

    /** Standing on the arrival block, no parachute, with rocket cargo in a parachest nearby. */
    override fun landing(player: ServerPlayer, body: Holder.Reference<CelestialBody>, station: Int): Landing? {
        val record = book(player.level().server)[station]?.takeIf { it.orbit.body == body.key() && it.admits(player) } ?: return null
        val level = player.level().server.getLevel(record.orbit.dimension) ?: return null
        val base = Vec3.atBottomCenterOf(record.center)
        return Landing(level, base.add(0.0, 1.0, 0.0), chest = base.add(-9.0, 26.0, -2.0))
    }
}
