package host.bisquit.foundation.logistics

import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.rocket.LandingPadBlockEntity
import host.bisquit.foundation.rocket.LandingPadFullBlock
import host.bisquit.foundation.rocket.RocketEntity
import host.bisquit.foundation.rocket.RocketItem
import host.bisquit.foundation.rocket.RocketLeftAtmosphereEvent
import host.bisquit.foundation.space.celestialBody
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.Level
import net.minecraft.world.level.portal.DimensionTransition
import net.minecraft.world.phys.Vec3

/** Takes addressed rockets before travel's LOWEST listener removes uncrewed rockets or opens the map. */
internal object AutomatedFlight {
    fun leaveAtmosphere(event: RocketLeftAtmosphereEvent) {
        val rocket = event.rocket
        if (rocket.isRemoved) return
        val destination = rocket.destination ?: return
        val source = rocket.level() as? ServerLevel ?: return
        val target = source.server.getLevel(destination.dimension)
        if (target == null && !rocket.tier.unmanned) return
        if (!rocket.tier.unmanned && target != null && target !== source &&
            (target.dimension() == Level.OVERWORLD && AdminConfig.disableRocketsToOverworld.get() ||
                target.dimension() != Level.OVERWORLD && target.celestialBody?.value()?.tier?.let { it <= rocket.tier.tier } != true)) return
        if (target != null && !target.hasChunkAt(destination.pad) &&
            ControllerDirectory.of(target).address(destination.frequency)?.pad == destination.pad) {
            event.waitingForChunk = true
            return
        }
        val pad = target?.takeIf { it.hasChunkAt(destination.pad) }?.getBlockEntity(destination.pad) as? LandingPadBlockEntity
        val block = pad?.blockState?.block as? LandingPadFullBlock
        if (target != null && block != null && block.kind.area(destination.pad).any { !target.hasChunkAt(it) }) {
            event.waitingForChunk = true
            return
        }
        if (target == null || pad == null || block == null || !rocket.tier.accepts(block.kind) ||
            ControllerDirectory.of(target).address(destination.frequency)?.pad != destination.pad ||
            block.kind.area(destination.pad).any { !target.hasChunkAt(it) || it != destination.pad && !block.kind.isPart(target.getBlockState(it)) }) {
            if (rocket.tier.unmanned) rocket.discard()
            else replace(rocket, source, rocket.position()) { it.fallFromFailedDestination() }
            return
        }
        val position = Vec3(destination.pad.x + 0.5, destination.pad.y + 800.0, destination.pad.z + 0.5)
        replace(rocket, target, position) { it.beginLanding(destination, rocket.launchPad) }
    }

    private fun replace(rocket: RocketEntity, target: ServerLevel, position: Vec3, prepare: (RocketEntity) -> Unit) {
        val arrival = RocketItem.create(target, rocket.toItemStack()) ?: return rocket.discard()
        arrival.moveTo(position.x, position.y, position.z, rocket.yRot, 0f)
        prepare(arrival)
        if (!target.addFreshEntity(arrival)) return rocket.discard()
        val passengers = rocket.passengers.toList()
        rocket.ejectPassengers()
        passengers.forEach { passenger ->
            passenger.changeDimension(DimensionTransition(target, arrival.position(), Vec3.ZERO, passenger.yRot, passenger.xRot,
                DimensionTransition.DO_NOTHING))?.startRiding(arrival, true)
        }
        rocket.discard()
    }
}
