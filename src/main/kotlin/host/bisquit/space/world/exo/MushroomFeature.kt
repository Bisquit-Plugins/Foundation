package host.bisquit.space.world.exo

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.level.WorldGenLevel
import net.minecraft.world.level.block.RotatedPillarBlock
import net.minecraft.world.level.levelgen.feature.Feature
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration

/** WorldGenMushroom's two leg arrangements and four-layer acid-filled cap. */
internal class MushroomFeature : Feature<NoneFeatureConfiguration>(NoneFeatureConfiguration.CODEC) {
    override fun place(context: FeaturePlaceContext<NoneFeatureConfiguration>): Boolean {
        val level = context.level()
        val origin = context.origin()
        val random = context.random()
        if (!level.onSoil(origin, setOf("proxima_b_rocky_surface")) || !level.isEmptyBlock(origin)) return false
        val log = exoState("proxima_b_mushroom_log")
        fun leg(pos: BlockPos, axis: Direction.Axis = Direction.Axis.Y) {
            level.setBlock(pos, log.setValue(RotatedPillarBlock.AXIS, axis), 3)
        }
        var pos = origin
        when (random.nextInt(2)) {
            0 -> {
                leg(pos.east()); leg(pos.south(3)); leg(pos.north(2).west(2))
                pos = pos.above()
                leg(pos.east()); leg(pos.south(2)); leg(pos.north(2).west(2))
                pos = pos.above()
                leg(pos); leg(pos.east(), Direction.Axis.X); leg(pos.south(2)); leg(pos.north().west(), Direction.Axis.Z)
                pos = pos.above()
                leg(pos); leg(pos.south(), Direction.Axis.Z)
                leg(pos.above())
            }
            1 -> {
                leg(pos.south(2).east(2)); leg(pos.west(2)); leg(pos.north(3))
                pos = pos.above()
                leg(pos.south(2).east(2)); leg(pos.west()); leg(pos.north(3))
                pos = pos.above()
                leg(pos); leg(pos.south().east(), Direction.Axis.X); leg(pos.west(), Direction.Axis.X); leg(pos.north(3))
                pos = pos.above()
                leg(pos); leg(pos.north(2))
                pos = pos.above()
                leg(pos); leg(pos.north(), Direction.Axis.X)
            }
        }
        val height = 5 + random.nextInt(4)
        for (i in 0 until height / 2) leg(origin.above(height - i))
        val cap = origin.above(height)
        val matrix = TreeMatrices.MUSHROOM
        for (y in matrix.indices) for (x in matrix[y].indices) for (z in matrix[y][x].indices) {
            val block = when (matrix[y][x][z]) {
                '1' -> exoState("proxima_b_mushroom_skin")
                '2' -> if (random.nextInt(5) == 0) exoState("sulphuric_acid") else continue
                '3' -> exoState("proxima_b_mushroom_geyser")
                else -> continue
            }
            level.setBlock(cap.offset(x - matrix[y].size / 2, y, z - matrix[y][x].length / 2), block, 3)
        }
        return true
    }
}
