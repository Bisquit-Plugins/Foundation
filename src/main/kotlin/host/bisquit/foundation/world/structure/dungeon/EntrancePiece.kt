package host.bisquit.foundation.world.structure.dungeon

import net.minecraft.core.Direction
import net.minecraft.util.RandomSource
import net.minecraft.world.level.WorldGenLevel
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.levelgen.structure.BoundingBox
import kotlin.math.abs

class EntrancePiece(configuration: DungeonConfiguration, room: DungeonRoom) : DungeonPiece(configuration, room) {
    override fun generate(level: WorldGenLevel, random: RandomSource, clip: BoundingBox) {
        when {
            room.crater -> crater(level, clip)
            configuration.layout.entrance == EntranceStyle.CRATER -> {
                for (x in 0..sx) for (y in 0..sy) for (z in 0..sz) {
                    put(level, clip, if (x == 0 || x == sx || y == 0 || z == 0 || z == sz) palette.wall else air, x, y, z)
                }
            }
            configuration.layout.entrance == EntranceStyle.SHAFT -> {
                for (x in 0..sx) for (y in 0..sy) for (z in 0..sz) {
                    val state = when {
                        y == sy -> palette.ceiling
                        y == 0 -> palette.floor
                        x == 0 || x == sx || z == 0 || z == sz -> palette.wall
                        else -> air
                    }
                    put(level, clip, state, x, y, z)
                }
                crater(level, clip)
            }
            else -> {
                lavaChamber(level, random, clip)
                crater(level, clip)
            }
        }
    }

    private fun crater(level: WorldGenLevel, clip: BoundingBox) {
        val rules = configuration.entrance
        for (dx in -rules.radius until rules.radius) for (dz in -rules.radius until rules.radius) {
            val distance = dx / rules.craterScale * (dx / rules.craterScale) + dz / rules.craterScale * (dz / rules.craterScale)
            val depth = abs(0.5 / (distance * rules.craterFactor + .00001)).toInt()
            val x = sx / 2 + dx
            val z = sz / 2 + dz
            if (position(x, 0, z).x !in clip.minX()..clip.maxX() || position(x, 0, z).z !in clip.minZ()..clip.maxZ()) continue
            val top = room.surfaceTop - room.y
            for (y in top downTo maxOf(rules.craterBottom + 1, top - depth)) {
                put(level, clip, air, x, y, z)
            }
        }
    }

    private fun lavaExit(x: Int, z: Int) = when (room.exit) {
        Direction.EAST -> z > 5 && z < sz - 5 && x < sx - 5
        Direction.NORTH -> x > 5 && x < sx - 5 && z > sz - 5
        Direction.SOUTH -> x > 5 && x < sx - 5 && z < sz - 5
        Direction.WEST -> z > 5 && z < sz - 5 && x > sx - 5
        else -> false
    }

    private fun lavaChamber(level: WorldGenLevel, random: RandomSource, clip: BoundingBox) {
        for (x in 0..sx) for (y in 0..sy) for (z in 0..sz) {
            val side = x == 0 || x == sx || z == 0 || z == sz
            val boundary = side || y == 0 || y == 5 || y == sy
            val state = when {
                y == sy && (x == 3 || x == sx - 3) && (z == 3 || z == sz - 3) -> Blocks.LAVA.defaultBlockState()
                boundary -> when {
                    y == sy -> palette.ceiling
                    y == 0 -> Blocks.LAVA.defaultBlockState()
                    y in 5..9 -> when {
                        y == 5 && (x > 3 && x < sx - 3 && z > 3 && z < sz - 3 || lavaExit(x, z)) -> palette.floor
                        y > 5 && lavaExit(x, z) -> air
                        y == 5 && !side -> air
                        else -> palette.wall
                    }
                    y == 1 -> palette.accent
                    y in 2..4 && random.nextInt(10) > 4 -> palette.accent
                    else -> palette.wall
                }
                else -> air
            }
            put(level, clip, state, x, y, z)
        }
    }
}
