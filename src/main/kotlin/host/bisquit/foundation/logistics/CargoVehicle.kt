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
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper
import kotlin.math.abs

/** A docked vehicle's cargo bay, shared by rockets and adapters for ground vehicles. */
interface CargoVehicle {
    val cargo: Container
}

/** Any pad touching [pos] has its center or one of its parts on a side of [pos], so only those kinds are searched. */
internal fun adjacentPad(level: Level, pos: BlockPos, controller: Boolean = false): LandingPadBlockEntity? =
    Direction.entries.firstNotNullOfOrNull { side ->
        val next = pos.relative(side)
        val state = if (level.hasChunkAt(next)) level.getBlockState(next) else null
        if (state == null) null
        else PadKind.entries.firstNotNullOfOrNull { kind ->
            if (!state.`is`(kind.full) && !kind.isPart(state)) return@firstNotNullOfOrNull null
            kind.area(next).firstOrNull { center -> level.hasChunkAt(center) && level.getBlockState(center).`is`(kind.full) &&
                (!controller || center.y == pos.y &&
                    (abs(center.x - pos.x) == kind.radius + 1 && abs(center.z - pos.z) <= kind.radius ||
                        abs(center.z - pos.z) == kind.radius + 1 && abs(center.x - pos.x) <= kind.radius)) }
                ?.let { level.getBlockEntity(it) as? LandingPadBlockEntity }
        }
    }

/** A machine's [adjacentPad], kept until that pad's block entity is removed (broken or unloaded). */
internal class AdjacentPad(private val controller: Boolean = false) {
    private var pad: LandingPadBlockEntity? = null

    fun find(level: Level, pos: BlockPos) = pad?.takeUnless { it.isRemoved } ?: adjacentPad(level, pos, controller).also { pad = it }
}

internal fun adjacentCargo(level: Level, pos: BlockPos, pads: AdjacentPad): CargoVehicle? {
    val pad = pads.find(level, pos)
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

internal val CargoVehicle.handler get() = VanillaContainerWrapper.of(cargo)
internal val CargoVehicle.cargoFull get() = (0 until cargo.containerSize).all {
    val stack = cargo.getItem(it)
    !stack.isEmpty && stack.count >= minOf(stack.maxStackSize, cargo.maxStackSize)
}
