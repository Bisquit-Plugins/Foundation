package host.bisquit.foundation.world.structure.dungeon

import host.bisquit.foundation.dungeon.DungeonSpawnerBlockEntity
import net.minecraft.core.Direction
import net.minecraft.util.RandomSource
import net.minecraft.world.level.WorldGenLevel
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.levelgen.structure.BoundingBox
import net.minecraft.world.phys.AABB
import kotlin.math.pow
import kotlin.math.sqrt

class BossRoomPiece(configuration: DungeonConfiguration, room: DungeonRoom) : DungeonPiece(configuration, room) {
    val spawnerPosition get() = room.center(if (configuration.boss.spawnerHalfHeight) sy / 2 else 1)

    val interiorBounds: AABB
        get() {
            if (configuration.boss.style != BossStyle.WEB_DOME) return AABB(
                room.x + 1.0, room.y + 1.0, room.z + 1.0, room.x + sx.toDouble(), room.y + sy.toDouble(), room.z + sz.toDouble(),
            )
            val interior = buildList {
                for (x in 0..sx) for (z in 0..sz) for (y in 1..sy) if (y < domeHeight(x, z)) add(position(x, y, z))
            }
            return AABB(interior.minOf { it.x }.toDouble(), interior.minOf { it.y }.toDouble(), interior.minOf { it.z }.toDouble(),
                interior.maxOf { it.x } + 1.0, interior.maxOf { it.y } + 1.0, interior.maxOf { it.z } + 1.0)
        }

    override fun generate(level: WorldGenLevel, random: RandomSource, clip: BoundingBox) {
        if (configuration.boss.style == BossStyle.WEB_DOME) dome(level, random, clip)
        else rectangular(level, random, clip)
        val pos = spawnerPosition
        put(level, clip, configuration.contents.spawner, pos.x - room.x, pos.y - room.y, pos.z - room.z)
        if (clip.isInside(pos)) (level.getBlockEntity(pos) as? DungeonSpawnerBlockEntity)?.let { spawner ->
            spawner.setRoom(interiorBounds)
            room.chest?.let(spawner::linkChest)
        }
    }

    private fun rectangular(level: WorldGenLevel, random: RandomSource, clip: BoundingBox) {
        val style = configuration.boss.style
        for (x in 0..sx) for (y in 0..sy) for (z in 0..sz) {
            val side = x == 0 || x == sx || z == 0 || z == sz
            val edge = x <= 2 || z <= 2 || x >= sx - 2 || z >= sz - 2
            val boundary = side || y == 0 || y == sy
            val state = when {
                boundary && doorway(x, y, z, if (style == BossStyle.LAVA_GLASS) 4 else 3) -> air
                style == BossStyle.LAVA_CAGE -> when {
                    boundary -> palette.wall
                    (x == 1 || x == sx - 1) && (z == 1 || z == sz - 1) -> Blocks.LAVA.defaultBlockState()
                    y % 3 == 0 && y >= 2 && (x == 1 || x == sx - 1 || z == 1 || z == sz - 1 ||
                        (x == 2 || x == sx - 2) && (z == 2 || z == sz - 2)) -> Blocks.IRON_BARS.defaultBlockState()
                    (x == 1 || x == sx - 1) && (z == 2 || z == sz - 2) ||
                        (x == 2 || x == sx - 2) && (z == 1 || z == sz - 1) -> Blocks.IRON_BARS.defaultBlockState()
                    else -> air
                }
                style == BossStyle.EGGS -> when {
                    side || y == 0 -> palette.wall
                    y == sy -> if (edge && random.nextInt(4) == 0) Blocks.GLOWSTONE.defaultBlockState() else palette.wall
                    y == 1 && edge && random.nextInt(6) == 0 -> palette.accent
                    else -> air
                }
                style == BossStyle.ICE -> when {
                    y == 0 -> when {
                        x == sx / 2 && z > 1 && z < sz - 1 || z == sz / 2 && x > 1 && x < sx - 1 -> {
                            put(level, clip, Blocks.PACKED_ICE.defaultBlockState(), x, -1, z)
                            palette.glass
                        }
                        (x == 3 || x == sx - 3) && (z == 3 || z == sz - 3) -> Blocks.GLOWSTONE.defaultBlockState()
                        else -> palette.floor
                    }
                    side -> palette.wall
                    y == sy -> if (edge && random.nextInt(4) == 0) Blocks.GLOWSTONE.defaultBlockState() else palette.ceiling
                    (x == 2 || x == 4 || x == sx - 2 || x == sx - 4) &&
                        (z == 2 || z == 4 && x != 4 && x != sx - 4 || z == sz - 2 || z == sz - 4 && x != 4 &&
                            x != sx - 4) -> Blocks.PACKED_ICE.defaultBlockState()
                    else -> air
                }
                style == BossStyle.LAVA_GLASS -> when {
                    y == 0 -> if (x > 2 && x < sx - 2 && z > 2 && z < sz - 2) {
                        put(level, clip, Blocks.LAVA.defaultBlockState(), x, -1, z)
                        palette.glass
                    } else palette.floor
                    y == sy -> if (edge && random.nextInt(4) == 0) Blocks.GLOWSTONE.defaultBlockState() else palette.ceiling
                    side -> palette.wall
                    (x == 2 || x == sx - 2 || z == 2 || z == sz - 2) && x % 2 == 0 && z % 2 == 0 -> palette.accent
                    else -> air
                }
                else -> air
            }
            put(level, clip, state, x, y, z)
        }
    }

    private fun domeHeight(x: Int, z: Int): Double {
        val dx = x - sx / 2
        val dz = z - sz / 2
        return -(sqrt((dx * dx + dz * dz).toDouble()) * 1.5 / (sx / 2 - 1)).pow(6) + sy - 1
    }

    private fun domeDoorway(x: Int, y: Int, z: Int, direction: Direction): Boolean {
        if (y <= 2 || y >= 5) return false
        return when (direction) {
            Direction.SOUTH -> x > sx / 2 - 1 && x <= sx / 2 + 1 && z < 7
            Direction.NORTH -> x > sx / 2 - 1 && x <= sx / 2 + 1 && z > sz - 7
            Direction.EAST -> z > sz / 2 - 1 && z <= sz / 2 + 1 && x < 7
            Direction.WEST -> z > sz / 2 - 1 && z <= sz / 2 + 1 && x > sx - 7
            else -> false
        }
    }

    private fun dome(level: WorldGenLevel, random: RandomSource, clip: BoundingBox) {
        for (x in 0..sx) for (y in 0..sy) for (z in 0..sz) {
            val height = domeHeight(x, z)
            val state = when {
                y == 0 -> palette.floor
                y < height -> air
                domeDoorway(x, y, z, room.direction) || room.exit?.let { domeDoorway(x, y, z, it) } == true -> air
                else -> palette.wall
            }
            put(level, clip, state, x, y, z)
            val dx = x - sx / 2
            val dz = z - sz / 2
            if (y > 0 && y < height && y + 1 >= height && sqrt((dx * dx + dz * dz).toDouble()) > 5 && random.nextInt(12) == 0) {
                val distance = random.nextInt(5) + 2
                for (webY in y downTo distance + 1) put(level, clip, if (webY == distance + 1) palette.webTip else palette.web, x, webY, z)
            }
        }
    }
}
