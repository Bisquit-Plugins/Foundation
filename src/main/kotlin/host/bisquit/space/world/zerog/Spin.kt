package host.bisquit.space.world.zerog

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import io.netty.buffer.ByteBuf
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.world.level.levelgen.structure.BoundingBox
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import java.util.Optional
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Gravity in metres per tick squared, which a station's natural spin rate is worked out from. */
private const val G_FORCE = 9.81 / 400

/** How fast a station with balanced thrusters slows down, in radians per tick per tick. */
const val SPIN_DOWN = 0.000004

/** The spin rate each thruster allows, up to four of them, in radians per tick. */
const val SPIN_CAP_PER_THRUSTER = 0.00125

enum class Thrust { FORWARD, REVERSE }

/** One block of a station as spin sees it: its mass, and which way it pushes when it is a running thruster. */
data class SpinPart(val mass: Double, val thrust: Thrust? = null)

/**
 * A station's shape as 1.12's `SpinManager.refresh` measured it: the blocks joined to [start], their centre of mass
 * (the spin axis), the moment of inertia about it, the [bounds] of the blocks and the running thrusters.
 */
data class SpinStructure(
    val start: BlockPos,
    val centreX: Double,
    val centreZ: Double,
    val moment: Double,
    val bounds: BoundingBox,
    val forward: List<BlockPos>,
    val reverse: List<BlockPos>,
) {
    /** The outer faces of [bounds]. */
    val box get() = AABB(bounds.minX().toDouble(), bounds.minY().toDouble(), bounds.minZ().toDouble(),
        bounds.maxX() + 1.0, bounds.maxY() + 1.0, bounds.maxZ() + 1.0)

    val thrusters get() = forward.size + reverse.size

    fun without(thruster: BlockPos) = copy(forward = forward - thruster, reverse = reverse - thruster)

    /**
     * The spin rate the thrusters aim for and how fast they change it, as 1.12's `updateSpinSpeed`: balanced thrusters
     * stop the station; otherwise it heads for the rate that gives one g at its rim, capped by the thruster count, and
     * gets there faster the more torque the thrusters have against the moment. Null leaves the drive as it was.
     */
    fun drive(): SpinDrive? {
        if (moment <= 0) return null
        if (forward.size == reverse.size) return SpinDrive(0.0, SPIN_DOWN)
        fun arm(thruster: BlockPos) = sqrt((thruster.x - centreX).let { it * it } + (thruster.z - centreZ).let { it * it })
        val torque = forward.sumOf(::arm) - reverse.sumOf(::arm)
        val box = box
        val radius = max(max(box.maxX - centreX, centreX - box.minX), max(box.maxZ - centreZ, centreZ - box.minZ))
        val target = min(sqrt(G_FORCE / radius) / 2, SPIN_CAP_PER_THRUSTER * min(thrusters, 4))
        val accel = torque / moment / 20
        return if (accel < 0) SpinDrive(-target, -accel) else SpinDrive(target, accel)
    }

    companion object {
        val CODEC: Codec<SpinStructure> = RecordCodecBuilder.create { i ->
            i.group(
                BlockPos.CODEC.fieldOf("start").forGetter(SpinStructure::start),
                Codec.DOUBLE.fieldOf("centre_x").forGetter(SpinStructure::centreX),
                Codec.DOUBLE.fieldOf("centre_z").forGetter(SpinStructure::centreZ),
                Codec.DOUBLE.fieldOf("moment").forGetter(SpinStructure::moment),
                BoundingBox.CODEC.fieldOf("bounds").forGetter(SpinStructure::bounds),
                BlockPos.CODEC.listOf().fieldOf("forward").forGetter(SpinStructure::forward),
                BlockPos.CODEC.listOf().fieldOf("reverse").forGetter(SpinStructure::reverse),
            ).apply(i, ::SpinStructure)
        }
    }
}

data class SpinDrive(val target: Double, val accel: Double)

/** A finished scan: the structure, and every position looked at, joined or not. */
class SpinScan(val structure: SpinStructure, val visited: Set<BlockPos>)

/**
 * Walks every block joined face to face with [start] (which itself weighs as a thruster, 0.1) and measures the
 * structure. Coordinates are taken relative to [origin], the station's centre, so the numbers match 1.12 where every
 * station sat at the dimension's origin. [part] is null for air and anything else that is not part of a station.
 */
fun scanStructure(start: BlockPos, origin: BlockPos, part: (BlockPos) -> SpinPart?): SpinScan {
    val visited = hashSetOf(start)
    val forward = mutableListOf<BlockPos>()
    val reverse = mutableListOf<BlockPos>()
    fun add(pos: BlockPos, thrust: Thrust?) = when (thrust) {
        Thrust.FORWARD -> forward.add(pos)
        Thrust.REVERSE -> reverse.add(pos)
        null -> false
    }
    add(start, part(start)?.thrust)
    var mass = 0.1
    var massX = 0.1 * (start.x - origin.x)
    var massZ = 0.1 * (start.z - origin.z)
    var moment = 0.0
    val joined = mutableListOf(start)
    var layer = listOf(start)
    while (layer.isNotEmpty()) {
        val next = mutableListOf<BlockPos>()
        for (pos in layer) {
            for (side in Direction.entries) {
                val neighbour = pos.relative(side)
                if (!visited.add(neighbour)) continue
                val found = part(neighbour) ?: continue
                next += neighbour
                val x = (neighbour.x - origin.x).toDouble()
                val z = (neighbour.z - origin.z).toDouble()
                mass += found.mass
                massX += found.mass * x
                massZ += found.mass * z
                moment += found.mass * (x * x + z * z)
                add(neighbour, found.thrust)
            }
        }
        joined += next
        layer = next
    }
    val bounds = BoundingBox.encapsulatingPositions(joined).orElseThrow()
    val centreX = massX / mass + 0.5
    val centreZ = massZ / mass + 0.5
    moment -= mass * (centreX * centreX + centreZ * centreZ)
    return SpinScan(SpinStructure(start, origin.x + centreX, origin.z + centreZ, moment, bounds, forward, reverse), visited)
}

/** One station's spin: its last measured [structure], current rate [omega] in radians per tick, and where it is heading. */
data class StationSpin(
    val structure: SpinStructure? = null,
    val omega: Double = 0.0,
    val target: Double = 0.0,
    val accel: Double = 0.0,
    val firing: Boolean = false,
) {
    fun drivenBy(structure: SpinStructure) =
        structure.drive()?.let { copy(structure = structure, target = it.target, accel = it.accel) } ?: copy(structure = structure)

    /** One tick of 1.12's `updateSpin`: the rate moves toward the target with the thrusters firing, or null if nothing changed. */
    fun tick(): StationSpin? = when {
        target < omega -> copy(omega = max(omega - accel, target), firing = true)
        target > omega -> copy(omega = min(omega + accel, target), firing = true)
        firing -> copy(firing = false)
        else -> null
    }

    val view get() = SpinView(omega, firing, structure?.centreX ?: 0.0, structure?.centreZ ?: 0.0, structure?.box)

    companion object {
        val CODEC: Codec<StationSpin> = RecordCodecBuilder.create { i ->
            i.group(
                SpinStructure.CODEC.optionalFieldOf("structure").forGetter { Optional.ofNullable(it.structure) },
                Codec.DOUBLE.fieldOf("omega").forGetter(StationSpin::omega),
                Codec.DOUBLE.fieldOf("target").forGetter(StationSpin::target),
                Codec.DOUBLE.fieldOf("accel").forGetter(StationSpin::accel),
                Codec.BOOL.fieldOf("firing").forGetter(StationSpin::firing),
            ).apply(i) { structure, omega, target, accel, firing -> StationSpin(structure.orElse(null), omega, target, accel, firing) }
        }
    }
}

/** What a client needs of a station's spin: its rate, whether thrusters fire, the axis, and the station's extent if known. */
data class SpinView(val omega: Double, val firing: Boolean, val centreX: Double, val centreZ: Double, val box: AABB?) {
    /** The rate in degrees per tick, by which the sky and spinning players turn. */
    val degrees get() = Math.toDegrees(omega)

    /** The artificial gravity at [x], [z] (1.12's `applyCentrifugalForce`). */
    fun pull(x: Double, z: Double) = centrifugal(x - centreX, z - centreZ, omega)

    /** How far a weightless thing at [x], [z] is carried this tick. */
    fun carry(x: Double, z: Double) = spinOffset(x - centreX, z - centreZ, omega)

    fun outside(box: AABB) = this.box?.intersects(box) == false

    companion object {
        private val BOX: StreamCodec<ByteBuf, AABB> = StreamCodec.of(
            { buffer, box -> listOf(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ).forEach(buffer::writeDouble) },
            { buffer -> AABB(buffer.readDouble(), buffer.readDouble(), buffer.readDouble(), buffer.readDouble(), buffer.readDouble(), buffer.readDouble()) },
        )

        val STREAM_CODEC: StreamCodec<ByteBuf, SpinView> = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, SpinView::omega,
            ByteBufCodecs.BOOL, SpinView::firing,
            ByteBufCodecs.DOUBLE, SpinView::centreX,
            ByteBufCodecs.DOUBLE, SpinView::centreZ,
            ByteBufCodecs.optional(BOX), { Optional.ofNullable(it.box) },
        ) { omega, firing, x, z, box -> SpinView(omega, firing, x, z, box.orElse(null)) }
    }
}

/**
 * The outward push at [dx], [dz] from the axis, `r * omega^2 * 4` along whichever horizontal axis points most directly
 * away from it, so the station's outer walls become its floors.
 */
fun centrifugal(dx: Double, dz: Double, omega: Double): Vec3 {
    val accel = sqrt(dx * dx + dz * dz) * omega * omega * 4
    return when {
        dx < 0 && dx < -abs(dz) -> Vec3(-accel, 0.0, 0.0)
        dx >= 0 && dx > abs(dz) -> Vec3(accel, 0.0, 0.0)
        dz < 0 -> Vec3(0.0, 0.0, -accel)
        else -> Vec3(0.0, 0.0, accel)
    }
}

/** How far something at [dx], [dz] from the axis is carried round it in a tick of [delta] radians, as 1.12 moved it. */
fun spinOffset(dx: Double, dz: Double, delta: Double): Vec3 {
    val angle = atan2(dz, dx) + delta / 3
    val arc = sqrt(dx * dx + dz * dz) * delta
    return Vec3(-arc * sin(angle), 0.0, arc * cos(angle))
}
