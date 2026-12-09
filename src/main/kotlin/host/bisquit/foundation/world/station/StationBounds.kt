package host.bisquit.foundation.world.station

import host.bisquit.foundation.space.celestialBodies
import host.bisquit.foundation.world.travel.Arrivals
import host.bisquit.foundation.world.travel.Journeys
import host.bisquit.foundation.world.travel.RocketCargo
import net.minecraft.network.protocol.game.ClientboundInitializeBorderPacket
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.border.WorldBorder
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.portal.TeleportTransition
import net.neoforged.neoforge.event.entity.player.PlayerEvent
import net.neoforged.neoforge.event.tick.EntityTickEvent
import net.neoforged.neoforge.event.tick.PlayerTickEvent
import java.util.UUID

/**
 * The rule that keeps stations apart. A player in a station dimension belongs to the station square they are in
 * ([StationGrid]): they see its edge as a world border, which their client cannot cross, and the server puts back
 * anyone who gets past it anyway. Only the station's owner, invited players and operators may be there; anyone else,
 * and anything that drops below the orbit's fall height, falls to the planet below .
 */
internal object StationBounds {
    /** The station square each player was last sent, so the border goes out once per square. */
    private val sent = HashMap<UUID, Pair<StationOrbit, Int?>>()

    fun onPlayerTick(event: PlayerTickEvent.Post) {
        val player = event.entity as? ServerPlayer ?: return
        val orbit = StationOrbit.forDimension(player.level().dimension()) ?: return
        if (player.y < orbit.fallHeight) return dropToPlanet(player, orbit)
        val index = StationGrid.indexAt(player.x, player.z)
        val square = orbit to index
        if (sent.put(player.uuid, square) != square || player.tickCount % 200 == 0) sendBorder(player, index)
        if (player.isSpectator) return
        if (index != null) keepInside(player, index)
        if (player.tickCount % 20 == 0 && !mayStay(player, orbit, index)) dropToPlanet(player, orbit)
    }

    /** Things other than players that fall below the station drop to the planet, checked once a second. */
    fun onEntityTick(event: EntityTickEvent.Post) {
        val entity = event.entity
        if (entity.tickCount % 20 != 0 || entity is Player || entity.isRemoved || entity.level().isClientSide) return
        val orbit = StationOrbit.forDimension(entity.level().dimension()) ?: return
        if (entity.y < orbit.fallHeight) dropToPlanet(entity, orbit)
    }

    /** Vanilla resends the level's own border on these, so the station border must go out again. */
    fun forget(event: PlayerEvent) {
        sent.remove(event.entity.uuid)
    }

    fun border(index: Int) = WorldBorder().apply {
        val center = StationGrid.center(index)
        setCenter(center.x.toDouble(), center.z.toDouble())
        size = StationGrid.SIZE.toDouble()
    }

    private fun sendBorder(player: ServerPlayer, index: Int?) {
        player.connection.send(ClientboundInitializeBorderPacket(index?.let(::border) ?: player.level().worldBorder))
    }

    private fun mayStay(player: ServerPlayer, orbit: StationOrbit, index: Int?) =
        index?.let { ServerStations.book(player.level().server).at(orbit, it) }?.admits(player) ?: player.level().server.playerList.isOp(player.nameAndId())

    private fun keepInside(player: ServerPlayer, index: Int) {
        val center = StationGrid.center(index)
        val limit = StationGrid.SIZE / 2.0
        val x = (player.x - center.x).coerceIn(-limit + 1, limit - 1) + center.x
        val z = (player.z - center.z).coerceIn(-limit + 1, limit - 1) + center.z
        val outside = player.x !in center.x - limit..center.x + limit || player.z !in center.z - limit..center.z + limit
        if (outside) player.teleportTo(x, player.y, z)
    }

    private fun dropToPlanet(entity: Entity, orbit: StationOrbit) {
        val server = (entity.level() as? ServerLevel)?.server ?: return
        val dimension = server.registryAccess().celestialBodies.getValue(orbit.planet)?.destination?.dimension ?: return
        val level = server.getLevel(dimension) ?: return
        val landing = Arrivals.of(orbit.planet).landing(level, entity.position(), entity.random)
        if (entity is ServerPlayer) Journeys.travel(entity, RocketCargo(listOf(), 0), landing)
        else entity.teleport(TeleportTransition(level, landing.position, entity.deltaMovement, entity.yRot, entity.xRot,
            TeleportTransition.DO_NOTHING))
    }
}
