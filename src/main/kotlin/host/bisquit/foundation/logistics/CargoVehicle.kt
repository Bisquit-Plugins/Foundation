package host.bisquit.foundation.logistics

import host.bisquit.foundation.rocket.LandingPadBlockEntity
import host.bisquit.foundation.rocket.PadKind
import host.bisquit.foundation.vehicle.BuggyFuelingPad
import host.bisquit.foundation.vehicle.BuggyFuelingPadEntity
import host.bisquit.foundation.vehicle.VehicleFuelDock
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.Container
import net.minecraft.world.level.Level
import net.neoforged.neoforge.items.wrapper.InvWrapper
import kotlin.math.abs

/** A docked vehicle's cargo bay, shared by rockets and adapters for ground vehicles. */
interface CargoVehicle {
    val cargo: Container
}

internal fun adjacentPad(level: Level, pos: BlockPos, controller: Boolean = false): LandingPadBlockEntity? =
    Direction.entries.firstNotNullOfOrNull { side ->
        val next = pos.relative(side)
        if (!level.hasChunkAt(next)) null
        else PadKind.entries.firstNotNullOfOrNull { kind ->
            kind.area(next).firstOrNull { center -> level.hasChunkAt(center) && level.getBlockState(center).`is`(kind.full) &&
                (!controller || center.y == pos.y &&
                    (abs(center.x - pos.x) == kind.radius + 1 && abs(center.z - pos.z) <= kind.radius ||
                        abs(center.z - pos.z) == kind.radius + 1 && abs(center.x - pos.x) <= kind.radius)) }
                ?.let { level.getBlockEntity(it) as? LandingPadBlockEntity }
        }
    }

internal fun adjacentCargo(level: Level, pos: BlockPos): CargoVehicle? {
    val pad = adjacentPad(level, pos)
    pad?.dockedRocket?.let { return it }
    val vehicle = pad?.dockedVehicle ?: Direction.entries.firstNotNullOfOrNull { side ->
        val next = pos.relative(side)
        if (!level.hasChunkAt(next)) return@firstNotNullOfOrNull null
        val state = level.getBlockState(next)
        val center = if (state.block is BuggyFuelingPad && state.getValue(BuggyFuelingPad.PART) != 0)
            BuggyFuelingPad.center(next, state.getValue(BuggyFuelingPad.PART)) else next
        if (!level.hasChunkAt(center)) return@firstNotNullOfOrNull null
        val dock = level.getBlockEntity(center) as? VehicleFuelDock
        if (dock is BuggyFuelingPadEntity && !dock.complete()) null else dock?.dockedVehicle
    } ?: return null
    if (!vehicle.isAlive) return null
    return object : CargoVehicle { override val cargo get() = vehicle.cargo }
}

internal val CargoVehicle.handler get() = InvWrapper(cargo)
internal val CargoVehicle.cargoFull get() = (0 until cargo.containerSize).all {
    val stack = cargo.getItem(it)
    !stack.isEmpty && stack.count >= minOf(stack.maxStackSize, cargo.maxStackSize)
}
