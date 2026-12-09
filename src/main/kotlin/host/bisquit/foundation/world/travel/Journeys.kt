package host.bisquit.foundation.world.travel

import host.bisquit.foundation.cutscene.Cutscene
import host.bisquit.foundation.cutscene.CutsceneFeature
import host.bisquit.foundation.map.CelestialMap
import host.bisquit.foundation.map.DestinationChosenEvent
import host.bisquit.foundation.player.GearSlot
import host.bisquit.foundation.player.PlayerGear
import host.bisquit.foundation.progress.ProgressTriggers
import host.bisquit.foundation.rocket.RocketEntity
import host.bisquit.foundation.rocket.RocketLeftAtmosphereEvent
import host.bisquit.foundation.space.CelestialBodies
import host.bisquit.foundation.space.CelestialBody
import net.minecraft.core.BlockPos
import net.minecraft.core.Holder
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.ItemStack
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.level.portal.TeleportTransition
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.event.entity.EntityMountEvent
import net.neoforged.neoforge.event.tick.PlayerTickEvent

/**
 * How space stations receive travellers, installed in [Journeys.stations] by the station feature. Returns where the
 * [player] who picked [station] around the planet of [body] arrives, or null to refuse; a refused player stays in
 * their rocket and the map opens again.
 */
fun interface StationArrivals {
    fun landing(player: ServerPlayer, body: Holder.Reference<CelestialBody>, station: Int): Landing?

    companion object {
        /** No stations yet: every station is refused. */
        val NONE = StationArrivals { _, _, _ -> null }
    }
}

/**
 * The journey, server side. A rocket leaving the atmosphere opens the celestial map for everyone aboard and keeps
 * them while they choose; the choice captures the rocket and [travel]s its pilot to the body by [Arrivals], playing
 * the body's cutscene on the way down.
 */
object Journeys {
    var stations = StationArrivals.NONE

    private val cutscenes = mapOf(CelestialBodies.MOON to Cutscene.MOON_FLIGHT, CelestialBodies.OVERWORLD to Cutscene.EARTH_RETURN)

    internal fun onLeftAtmosphere(event: RocketLeftAtmosphereEvent) {
        val rocket = event.rocket
        if (rocket.isRemoved || event.waitingForChunk) return
        val players = event.passengers.filterIsInstance<ServerPlayer>()
        if (players.isEmpty()) rocket.discard() else players.forEach { CelestialMap.open(it, event.tier) }
    }

    /** A choice is honoured once: it takes the rocket away, so a repeat finds nothing to carry. */
    internal fun onDestinationChosen(event: DestinationChosenEvent) {
        val player = event.player
        val rocket = (player.vehicle as? RocketEntity)?.takeIf { it.isAlive && it.phase == RocketEntity.Phase.EXITED } ?: return
        val landing = when (val station = event.station) {
            null -> event.body.value().destination?.let { destination ->
                player.level().server.getLevel(destination.dimension)?.let { Arrivals.of(event.body.key()).landing(it, rocket.position(), player.random) }
            }
            else -> stations.landing(player, event.body, station)
        }
        if (landing == null) {
            player.sendSystemMessage(Component.translatable("gui.foundation.travel.refused"))
            CelestialMap.open(player, rocket.tier.tier)
            return
        }
        val cargo = RocketCargo.of(rocket)
        rocket.discard()
        travel(player, cargo, landing)
        if (event.station == null) cutscenes[event.body.key()]?.let { CutsceneFeature.play(player, it) }
    }

    /**
     * Moves [player] to [landing] with what their rocket carried: into the arrival vehicle with [cargo] in its hold, or
     * under their parachute with a parachest of [cargo] dropping nearby.
     */
    fun travel(player: ServerPlayer, cargo: RocketCargo, landing: Landing) {
        player.stopRiding()
        val level = landing.level
        level.getChunkAt(BlockPos.containing(landing.position))
        player.abilities.flying = false
        val transition = TeleportTransition(level, landing.position, Vec3.ZERO, player.yRot, player.xRot, TeleportTransition.DO_NOTHING)
        if (player.teleport(transition) == null) {
            dropChest(player.level(), player.position(), cargo, player)
            return
        }
        player.onUpdateAbilities()
        val vehicle = landing.vehicle?.create(level, cargo, landing.position)
        if (vehicle != null && level.addFreshEntity(vehicle)) player.startRiding(vehicle, true, true)
        else dropChest(level, landing.chest ?: landing.position, cargo, player)
        player.setData(Travel.parachute, vehicle == null && landing.parachute && GearSlot.PARACHUTE.accepts(parachuteOf(player)))
    }

    private fun dropChest(level: ServerLevel, at: Vec3, cargo: RocketCargo, player: ServerPlayer) {
        if (cargo.fuel <= 0 && cargo.items.all { it.isEmpty }) return
        level.getChunkAt(BlockPos.containing(at))
        val chest = Travel.parachest.get().create(level, EntitySpawnReason.EVENT) ?: return
        chest.hold.load(cargo)
        chest.color = parachuteColor(parachuteOf(player))
        chest.snapTo(at, 0f, 0f)
        level.addFreshEntity(chest)
    }

    private fun parachuteOf(player: ServerPlayer) = PlayerGear.inventory(player)[GearSlot.PARACHUTE]

    /** The dye of a parachute item: `red_parachute` is red, the plain `parachute` white. */
    private fun parachuteColor(stack: ItemStack): DyeColor {
        if (!GearSlot.PARACHUTE.accepts(stack)) return DyeColor.WHITE
        return DyeColor.byName(BuiltInRegistries.ITEM.getKey(stack.item).path.removeSuffix("_parachute"), DyeColor.WHITE) ?: DyeColor.WHITE
    }

    /** The launch advancement while riding a launched rocket, and the map kept open while it waits in space. */
    internal fun onPlayerTick(event: PlayerTickEvent.Post) {
        val player = event.entity as? ServerPlayer ?: return
        val rocket = player.vehicle as? RocketEntity ?: return
        if (rocket.launched && rocket.firstPassenger === player) ProgressTriggers.rocketLaunched(player)
        if (rocket.phase == RocketEntity.Phase.EXITED && player.tickCount % 100 == 0) CelestialMap.open(player, rocket.tier.tier)
    }

    /** No sneaking out in the air; a dismounted traveller records their spawn once they reach the ground. */
    internal fun onMount(event: EntityMountEvent) {
        val vehicle = event.entityBeingMounted as? ArrivalVehicle ?: return
        if (!event.isDismounting) return
        if (vehicle.isAlive && !vehicle.canDismount && event.entityMounting.isShiftKeyDown) event.isCanceled = true
        else (event.entityMounting as? ServerPlayer)?.let(Respawns::landed)
    }
}
