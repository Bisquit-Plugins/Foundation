package host.bisquit.space.world.station

import host.bisquit.space.BisquitSpace
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.level.LevelAccessor
import net.minecraft.world.level.block.Block

/**
 * The starting platform of 1.12's `WorldGenSpaceStation`: an open deck leading into a short hall, with the arrival
 * block at [place]'s `base` and travellers set down on top of it.
 */
object StationPlatform {
    /** The platform's lowest corner relative to the arrival block. */
    val ORIGIN = BlockPos(-10, -2, -3)

    /** Bottom layer first; each layer is rows of increasing z, each row of increasing x. `#` is hull, `w` window. */
    val LAYERS = listOf(
        listOf("######........", "######........", "######........", "######........", "######........", "######........", "######........"),
        listOf("##############", "#.....########", "#.....########", "#.....########", "#.....########", "#.....########", "##############"),
        listOf("......###...##", ".......#.....#", "..............", "..............", "..............", ".......#.....#", "......###...##"),
        listOf("......##w...w#", ".......#.....w", "..............", "..............", "..............", ".......#.....w", "......##w...w#"),
        listOf("......###...##", ".......#.....#", "..............", "..............", "..............", ".......#.....#", "......###...##"),
        listOf("......########", "......##.....#", "......##.....#", "......##.....#", "......##.....#", "......##.....#", "......########"),
        listOf(".......#######", ".......#######", ".......#######", ".......#######", ".......#######", ".......#######", ".......#######"),
    )

    fun place(level: LevelAccessor, base: BlockPos, orbit: StationOrbit) {
        level.setBlock(base, BuiltInRegistries.BLOCK.get(BisquitSpace.id("space_station_base")).defaultBlockState(), Block.UPDATE_CLIENTS)
        val hull = orbit.hull.defaultBlockState()
        cells(base, '#').forEach { level.setBlock(it, hull, Block.UPDATE_CLIENTS) }
        val window = orbit.window.defaultBlockState()
        cells(base, 'w').forEach { level.setBlock(it, Block.updateFromNeighbourShapes(window, level, it), Block.UPDATE_CLIENTS) }
    }

    private fun cells(base: BlockPos, kind: Char) = LAYERS.flatMapIndexed { y, rows ->
        rows.flatMapIndexed { z, row -> row.indices.filter { row[it] == kind }.map { x -> base.offset(ORIGIN).offset(x, y, z) } }
    }
}
