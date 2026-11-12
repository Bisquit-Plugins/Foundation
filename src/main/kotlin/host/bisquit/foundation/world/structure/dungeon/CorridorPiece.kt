package host.bisquit.foundation.world.structure.dungeon

import net.minecraft.core.Direction
import net.minecraft.util.RandomSource
import net.minecraft.world.level.WorldGenLevel
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.Mirror
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.levelgen.structure.BoundingBox

class CorridorPiece(configuration: DungeonConfiguration, room: DungeonRoom) : DungeonPiece(configuration, room) {
    override fun generate(level: WorldGenLevel, random: RandomSource, clip: BoundingBox) {
        val contents = configuration.contents
        val lava = contents.corridorStyle == CorridorStyle.LAVA
        val io = configuration.layout.entrance == EntranceStyle.LAVA
        for (x in 0..sx) for (y in 0..sy) for (z in 0..sz) {
            val along = if (room.direction.axis == Direction.Axis.Z) z else x
            val cross = if (room.direction.axis == Direction.Axis.Z) x else z
            val width = if (room.direction.axis == Direction.Axis.Z) sx else sz
            val length = if (room.direction.axis == Direction.Axis.Z) sz else sx
            val lamp = (along + 1) % contents.lightInterval == 0 && (!lava || along != length)
            val wall = cross == 0 || cross == width || lava && (cross == 1 || cross == width - 1)
            var state = when {
                y == 0 -> palette.floor
                y == sy -> if (configuration.layout.style == LayoutStyle.GALACTICRAFT ||
                    y == configuration.layout.hallwayHeight) palette.ceiling else palette.wall
                wall -> palette.wall
                else -> air
            }
            if (lava && lamp && y == 2) {
                state = when (cross) {
                    0, width -> Blocks.LAVA.defaultBlockState()
                    1, width - 1 -> Blocks.IRON_BARS.defaultBlockState()
                    else -> air
                }
            } else if (!lava && !wall && y == sy - contents.torchCeilingOffset && lamp && (cross == 1 || cross == width - 1)) {
                val facing = if (room.direction.axis == Direction.Axis.Z) {
                    if (cross == 1) Direction.EAST else Direction.WEST
                } else if (cross == 1) Direction.SOUTH else Direction.NORTH
                state = palette.torch.setValue(BlockStateProperties.HORIZONTAL_FACING, facing).mirror(Mirror.LEFT_RIGHT)
            }
            if (io && lamp && width + 1 >= 10 && (cross == 3 || cross == width - 3)) state = palette.wall
            put(level, clip, state, x, y, z)
        }
    }
}
