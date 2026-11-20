package host.bisquit.foundation.world.travel

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.space.CelestialBodies
import host.bisquit.foundation.space.CelestialBody
import host.bisquit.foundation.world.asteroids.AsteroidField
import host.bisquit.foundation.world.asteroids.AsteroidFieldGenerator
import host.bisquit.foundation.world.asteroids.AsteroidTerrain
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.RandomSource
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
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
        CelestialBodies.MARS to BALLOONS,
        body("mercury") to BALLOONS,
        body("barnarda_c1") to BALLOONS,
        CelestialBodies.VENUS to Arrival(Vehicle.VENUS_ENTRY_POD, 900.0),
        CelestialBodies.ASTEROIDS to ENTRY_POD,
        body("kuiper_belt") to ENTRY_POD,
    )

    /** Every other body, all of GalaxySpace's moons and planets among them, lands its travellers in a lander. */
    fun of(body: ResourceKey<CelestialBody>): Arrival {
        val arrival = byBody[body] ?: LANDER
        return configured(body, arrival, AdminConfig.disableLander.get())
    }

    internal fun configured(body: ResourceKey<CelestialBody>, arrival: Arrival, disableLander: Boolean): Arrival = when {
        !disableLander -> arrival
        body == CelestialBodies.MOON -> Arrival(null, 250.0, 220.0, 4.0)
        arrival.vehicle in setOf(Vehicle.LANDER, Vehicle.BALLOONS) -> arrival.copy(height = 250.0)
        else -> arrival
    }

    private fun body(name: String): ResourceKey<CelestialBody> = ResourceKey.create(CelestialBodies.REGISTRY, Foundation.id(name))
}

/**
 * Asteroid arrival: the nearest of up to five asteroids within 160 blocks that a pod can drop
 * onto, clearing the field's asteroid blocks out of its way; failing that, a small platform of the field's rock under
 * the arrival point.
 */
internal class AsteroidLanding(private val level: ServerLevel, private val field: AsteroidField) {
    private val geometry = field.geometry
    private val solid = (listOf(field.rock, field.fill, field.hollowShell.block, field.debris.block) +
        field.cores.map { it.block } + field.shells.map { it.block } + field.debris.ores.map { it.block })
        .mapTo(HashSet()) { it.block } + listOf("steel_decoration_block", "titanium_block").map { BuiltInRegistries.BLOCK.get(Foundation.id(it)) }

    fun find(at: BlockPos): BlockPos {
        val target = BlockPos(at.x, 128, at.z)
        val terrain = AsteroidTerrain(field, level.seed)
        val reach = SEARCH_RADIUS shr 4
        val candidates = (-reach..reach).flatMap { dx -> (-reach..reach).flatMap { dz -> terrain.centers((at.x shr 4) + dx, (at.z shr 4) + dz) } }
            .filter { it.position.distSqr(target) <= SEARCH_RADIUS * SEARCH_RADIUS }
            .sortedBy { it.position.distSqr(target) }
            .take(5)
        for (asteroid in candidates) {
            for ((dx, dz) in OFFSETS) {
                val column = asteroid.position.offset(dx, 0, dz)
                if (clearWayDown(column, asteroid.position.y)) return column.atY(0)
            }
        }
        return smallPlatform(at)
    }

    /** Finds the surface near [centerY] in [column] and clears the 2x2 shaft above it. */
    private fun clearWayDown(column: BlockPos, centerY: Int): Boolean {
        val surface = (geometry.maxY downTo geometry.minY + 1).firstOrNull { y ->
            !level.getBlockState(column.atY(y)).isAir && abs(y - centerY) <= 20
        } ?: return false
        for (y in surface + 2 until level.maxBuildHeight) {
            for (pos in listOf(column.atY(y), column.offset(-1, 0, 0).atY(y), column.offset(0, 0, -1).atY(y), column.offset(-1, 0, -1).atY(y))) {
                if (level.getBlockState(pos).block in solid) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2)
            }
        }
        return true
    }

    private fun smallPlatform(at: BlockPos): BlockPos {
        val columns = listOf(at, at.offset(-1, 0, 0), at.offset(-1, 0, -1), at.offset(0, 0, -1))
        val top = (level.maxBuildHeight - 1 downTo geometry.minY + 1).firstNotNullOfOrNull { y ->
            columns.firstOrNull { !level.getBlockState(it.atY(y)).isAir }?.atY(y - 1)
        } ?: at.atY(geometry.minY + level.random.nextInt(128))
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
