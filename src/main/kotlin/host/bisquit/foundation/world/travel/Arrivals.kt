package host.bisquit.foundation.world.travel

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.space.CelestialBodies
import host.bisquit.foundation.space.CelestialBody
import host.bisquit.foundation.world.asteroids.AsteroidField
import host.bisquit.foundation.world.asteroids.AsteroidFieldGenerator
import host.bisquit.foundation.world.asteroids.AsteroidTerrain
import net.minecraft.core.BlockPos
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.RandomSource
import net.minecraft.world.level.Level
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.phys.Vec3
import kotlin.math.abs

/**
 * Where and how a player arrives in [level]: at [position], inside [vehicle] or, without one, falling on their own with
 * their parachute open if [parachute] and their rocket's contents in a parachest dropped at [chest].
 */
data class Landing(
    val level: ServerLevel,
    val position: Vec3,
    val vehicle: Vehicle? = null,
    val parachute: Boolean = false,
    val chest: Vec3? = null,
)

/**
 * How a body receives travellers: in [vehicle] from [height] above the point they left
 * from, or with no vehicle under a parachute from [height] while a parachest drops from [chestHeight] up to 5 blocks
 * away. In an asteroid field the point moves onto the nearest asteroid with a clear way down.
 */
data class Arrival(val vehicle: Vehicle?, val height: Double, val chestHeight: Double? = null, val chestRange: Double = 5.0) {
    fun landing(level: ServerLevel, from: Vec3, random: RandomSource): Landing {
        val (x, z) = column(level, from)
        val chest = chestHeight?.takeIf { vehicle == null }?.let {
            Vec3(x + (random.nextDouble() * 2 - 1) * chestRange, it, z + (random.nextDouble() * 2 - 1) * chestRange)
        }
        return Landing(level, Vec3(x, height, z), vehicle, parachute = vehicle == null, chest = chest)
    }

    /** Standing on the ground of the column this arrival would come down in, with no vehicle */
    fun surface(level: ServerLevel, from: Vec3): Landing {
        val (x, z) = column(level, from)
        val pos = BlockPos.containing(x, 0.0, z)
        val y = level.getChunk(pos).getHeight(Heightmap.Types.MOTION_BLOCKING, pos.x, pos.z) + 1
        return Landing(level, Vec3(pos.x + 0.5, y.toDouble(), pos.z + 0.5))
    }

    private fun column(level: ServerLevel, from: Vec3): Pair<Double, Double> {
        val border = level.worldBorder
        var x = from.x.coerceIn(border.minX + 1, border.maxX - 1)
        var z = from.z.coerceIn(border.minZ + 1, border.maxZ - 1)
        if (level.dimension() != Level.OVERWORLD) {
            val limited = constrainLanding(x, z)
            x = limited.first
            z = limited.second
        }
        (level.chunkSource.generator as? AsteroidFieldGenerator)?.let {
            val column = AsteroidLanding(level, it.field.value()).find(BlockPos.containing(x, 0.0, z))
            x = column.x.toDouble()
            z = column.z.toDouble()
        }
        return x to z
    }
}

/** Scales distant landings into the arrival square while preserving their direction from the origin. */
internal fun constrainLanding(fromX: Double, fromZ: Double): Pair<Double, Double> {
    val limit = AdminConfig.otherPlanetWorldBorders.get() - 2
    var x = fromX
    var z = fromZ
    if (limit > 20) {
        if (abs(x) > limit) { z *= limit / abs(x); x = x.coerceIn(-limit.toDouble(), limit.toDouble()) }
        if (abs(z) > limit) { x *= limit / abs(z); z = z.coerceIn(-limit.toDouble(), limit.toDouble()) }
    }
    return x to z
}

/** The arrival of every reachable body. */
object Arrivals {
    private val LANDER = Arrival(Vehicle.LANDER, 900.0)
    private val BALLOONS = Arrival(Vehicle.BALLOONS, 900.0)
    private val ENTRY_POD = Arrival(Vehicle.ENTRY_POD, 310.0)

    private val byBody: Map<ResourceKey<CelestialBody>, Arrival> = mapOf(
        CelestialBodies.OVERWORLD to Arrival(null, 250.0, chestHeight = 230.0),
        CelestialBodies.MOON to LANDER,
        body("mercury") to BALLOONS,
        body("barnarda_c1") to BALLOONS,
        CelestialBodies.VENUS to Arrival(Vehicle.VENUS_ENTRY_POD, 900.0),
        CelestialBodies.ASTEROIDS to ENTRY_POD,
        body("kuiper_belt") to ENTRY_POD,
    )

    /** Every other body, all of GalaxySpace's moons and planets among them, lands its travellers in a lander. */
    fun of(body: ResourceKey<CelestialBody>) = byBody[body] ?: LANDER

    private fun body(name: String): ResourceKey<CelestialBody> = ResourceKey.create(CelestialBodies.REGISTRY, Foundation.id(name))
}

/**
 * Asteroid arrival: the nearest of up to five asteroids within 160 blocks that a pod can drop onto, with nothing between
 * the sky and the asteroid's surface in the pod's 2x2 footprint. Columns are shortlisted from the field's terrain, so
 * no chunk is generated for them, and only the shortlisted column is checked in the world for anything built since.
 * Failing that, the pod comes down on whatever is under the arrival point, or onto a small platform of the field's
 * rock there if the column is empty.
 */
internal class AsteroidLanding(private val level: ServerLevel, private val field: AsteroidField) {
    private val geometry = field.geometry

    fun find(at: BlockPos): BlockPos {
        val target = BlockPos(at.x, 128, at.z)
        val terrain = AsteroidTerrain(field, level.seed)
        val reach = SEARCH_RADIUS shr 4
        return (-reach..reach).flatMap { dx -> (-reach..reach).flatMap { dz -> terrain.centers((at.x shr 4) + dx, (at.z shr 4) + dz) } }
            .filter { it.position.distSqr(target) <= SEARCH_RADIUS * SEARCH_RADIUS }
            .sortedBy { it.position.distSqr(target) }
            .take(5)
            .asSequence()
            .flatMap { asteroid ->
                val center = asteroid.position
                val volume = terrain.generateRegion(center.x - 3, center.z - 3, 6, 6)
                OFFSETS.map { (dx, dz) -> center.offset(dx, 0, dz) }
                    .filter { clearWayDown(it, center.y) { pos -> !volume[pos.x, pos.y, pos.z].isAir } }
                    .map { it to center.y }
            }
            .firstOrNull { (column, centerY) -> clearWayDown(column, centerY) { pos -> blocks(pos) } }
            ?.first?.atY(0)
            ?: smallPlatform(at)
    }

    /** Whether the highest block in the pod's footprint at [column] is the surface of the asteroid centered at [centerY]. */
    private fun clearWayDown(column: BlockPos, centerY: Int, solid: (BlockPos) -> Boolean): Boolean {
        val top = topOf(column, solid) ?: return false
        return abs(top - centerY) <= 20
    }

    private fun topOf(column: BlockPos, solid: (BlockPos) -> Boolean) = (level.maxBuildHeight - 1 downTo geometry.minY + 1).firstOrNull { y ->
        footprint(column).any { solid(it.atY(y)) }
    }

    /** The pod is centered on the corner of [column], so it comes down over these four columns. */
    private fun footprint(column: BlockPos) = listOf(column, column.offset(-1, 0, 0), column.offset(0, 0, -1), column.offset(-1, 0, -1))

    private fun blocks(pos: BlockPos) = !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty

    private fun smallPlatform(at: BlockPos): BlockPos {
        if (topOf(at, ::blocks) != null) return at
        val top = at.atY(geometry.minY + level.random.nextInt(128))
        for (dx in -3..2) for (dz in -3..2) if ((dx != -3 && dx != 2) || (dz != -3 && dz != 2)) place(top.offset(dx, 0, dz))
        for (dx in -2..1) for (dz in -2..1) place(top.offset(dx, -1, dz))
        for (dx in -1..0) for (dz in -1..0) place(top.offset(dx, -2, dz))
        return at
    }

    private fun place(pos: BlockPos) {
        if (level.getBlockState(pos).isAir) level.setBlock(pos, if (level.random.nextFloat() * 1.5f < 1f) field.rock else field.fill, 2)
    }

    private companion object {
        const val SEARCH_RADIUS = 160
        val OFFSETS = listOf(0 to 0, 2 to 2, 2 to -2, -2 to -2, -2 to 2)
    }
}
