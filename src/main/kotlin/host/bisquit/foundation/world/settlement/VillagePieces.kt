package host.bisquit.foundation.world.settlement

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.levelgen.Heightmap

internal open class VillageWell(data: PieceData, kind: String = "moon_well") : SettlementPiece(kind, data) {
    override val groundOffset get() = 3
    override fun build(p: Placement) {
        if (!ground(p)) return
        with(p) {
            fill(1, 0, 1, 4, 12, 4, state("tin_decoration_block_2"), Blocks.WATER.defaultBlockState())
            air(2, 12, 2, 3, 12, 3)
            for (x in listOf(1, 4)) for (z in listOf(1, 4)) fill(x, 13, z, x, 14, z, Blocks.DARK_OAK_FENCE.defaultBlockState())
            fill(1, 15, 1, 4, 15, 4, state("tin_decoration_block_2"))
            for (x in 0..5) for (z in 0..5) if (x == 0 || x == 5 || z == 0 || z == 5) {
                put(Blocks.SPRUCE_PLANKS.defaultBlockState(), x, 11, z)
                clearUp(x, 12, z)
            }
        }
    }
}
internal class VillageStart(data: PieceData) : VillageWell(data, "moon_start")
internal class VillageHouse(data: PieceData) : SettlementPiece("moon_house", data) {
    override val groundOffset get() = 8
    override fun build(p: Placement) { if (ground(p)) p.buildHouse() }
}
internal class VillageWoodHut(data: PieceData) : SettlementPiece("moon_wood_hut", data) {
    override val groundOffset get() = 8
    override fun build(p: Placement) { if (ground(p)) p.buildWoodHut() }
}
internal open class VillageRoad(data: PieceData, kind: String = "moon_road") : SettlementPiece(kind, data) {
    override fun build(p: Placement) {}
}
internal class VillagePath(data: PieceData) : VillageRoad(data, "moon_path") {
    override fun build(p: Placement) {
        for (x in maxOf(boundingBox.minX(), p.bounds.minX())..minOf(boundingBox.maxX(), p.bounds.maxX()))
            for (z in maxOf(boundingBox.minZ(), p.bounds.minZ())..minOf(boundingBox.maxZ(), p.bounds.maxZ())) {
            val pos = BlockPos(x, p.level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1, z)
            val floor = p.level.getBlockState(pos)
            if (p.bounds.isInside(pos) && (floor.`is`(settlementBlock("moon_turf")) || floor.isAir))
                p.level.setBlock(pos, Blocks.SPRUCE_PLANKS.defaultBlockState(), 2)
        }
    }
}
internal class VillageField(data: PieceData) : SettlementPiece("moon_field", data) {
    override val groundOffset get() = 6
    override fun build(p: Placement) { if (ground(p)) p.field(false, intArrayOf()) }
}
internal class VillageField2(data: PieceData) : SettlementPiece("moon_field_2", data) {
    override val groundOffset get() = 3
    override fun build(p: Placement) { if (ground(p)) p.field(true, data.details.getIntArray("Crops").orElseGet { IntArray(0) }) }
}
private fun Placement.field(crops: Boolean, types: IntArray) {
    air(0, 1, 0, 12, 4, 8)
    val soil = if (crops) Blocks.FARMLAND.defaultBlockState() else Blocks.DIRT.defaultBlockState()
    for (x in listOf(1, 4, 7, 10)) fill(x, 0, 1, x + 1, 0, 7, soil)
    for (x in listOf(0, 6, 12)) fill(x, 0, 0, x, 0, 8, Blocks.OAK_LOG.defaultBlockState())
    for (z in listOf(0, 8)) fill(1, 0, z, 11, 0, z, Blocks.OAK_LOG.defaultBlockState())
    for (x in listOf(3, 9)) fill(x, 0, 1, x, 0, 7, Blocks.WATER.defaultBlockState())
    for (z in 1..7) for (x in 1..11) if (x % 3 != 0) {
        if (crops) {
            val block = when (types[x / 3]) { 0 -> Blocks.CARROTS; 1 -> Blocks.POTATOES; else -> Blocks.WHEAT }
            put(block.defaultBlockState().setValue(BlockStateProperties.AGE_7, 2 + random.nextInt(6)), x, 1, z)
        } else if (random.nextInt(3) == 0) {
            put(listOf(Blocks.OAK_SAPLING, Blocks.SPRUCE_SAPLING, Blocks.BIRCH_SAPLING)[random.nextInt(3)].defaultBlockState(), x, 1, z)
        }
    }
    for (z in 0..8) for (x in 0..12) { clearUp(x, 4, z); fillDown(Blocks.DIRT.defaultBlockState(), x, -1, z) }
}
internal class VillageTorch(data: PieceData) : SettlementPiece("moon_torch", data) {
    override val groundOffset get() = 3
    override fun build(p: Placement) {
        if (!ground(p)) return
        with(p) {
            air(0, 0, 0, 2, 3, 1)
            fill(1, 0, 0, 1, 2, 0, Blocks.DARK_OAK_FENCE.defaultBlockState())
            put(Blocks.WOOL.black().defaultBlockState(), 1, 3, 0)
            put(glowstoneTorch(Direction.EAST), 2, 3, 0)
            put(glowstoneTorch(Direction.SOUTH), 1, 3, 1)
            put(glowstoneTorch(Direction.WEST), 0, 3, 0)
            put(glowstoneTorch(Direction.NORTH), 1, 3, -1)
        }
    }
}
/** A torch facing [direction] in a piece's own layout, which placing turns with the piece, as it does every block state. */
internal fun glowstoneTorch(direction: Direction) = state("glowstone_wall_torch").setValue(BlockStateProperties.HORIZONTAL_FACING, direction)
