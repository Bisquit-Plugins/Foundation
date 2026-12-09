package host.bisquit.foundation.world.exo

import host.bisquit.foundation.Foundation
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.server.level.ServerLevel
import net.minecraft.tags.BlockTags
import net.minecraft.util.RandomSource
import net.minecraft.world.level.WorldGenLevel
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.LeavesBlock
import net.minecraft.world.level.block.RotatedPillarBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.levelgen.feature.Feature
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration
import net.minecraft.world.level.levelgen.structure.BoundingBox
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate
import net.minecraft.world.phys.shapes.BitSetDiscreteVoxelShape
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

private val exoStates = ConcurrentHashMap<String, BlockState>()

/** A block of this mod by id, remembered once registered; features look the same few up for every block they place. */
internal fun exoState(name: String): BlockState = exoStates[name]
    ?: BuiltInRegistries.BLOCK.getValue(Foundation.id(name)).defaultBlockState().also { if (!it.isAir) exoStates[name] = it }

internal val barnardaSoil = setOf("barnarda_c_grass", "barnarda_c_dirt", "barnarda_c_dirt_1")

internal fun WorldGenLevel.onSoil(pos: BlockPos, soils: Set<String>): Boolean {
    val ground = getBlockState(pos.below())
    return soils.any { ground.`is`(exoState(it).block) }
}

/** Places a fixed tree matrix with the original three-way random rotation and block traversal order. */
internal class MatrixTreeFeature(
    private val matrix: List<List<String>>,
    private val log: String,
    private val leaves: String?,
    private val soils: Set<String>,
    private val jungle: Boolean = false,
    private val small: Boolean = false,
) : Feature<NoneFeatureConfiguration>(NoneFeatureConfiguration.CODEC) {
    override fun place(context: FeaturePlaceContext<NoneFeatureConfiguration>): Boolean =
        grow(context.level(), context.random(), context.origin(), context.random().nextInt(3))

    fun grow(level: WorldGenLevel, random: RandomSource, origin: BlockPos, rotation: Int): Boolean {
        if (!level.onSoil(origin, soils) || origin.y + matrix.size > 256) return false
        val wood = exoState(log)
        val foliage = leaves?.let(::exoState) ?: Blocks.AIR.defaultBlockState()
        val placed = mutableListOf<BlockPos>()
        val leafPositions = mutableListOf<BlockPos>()
        for (y in matrix.indices) for (x in matrix[y].indices) for (z in matrix[y][x].indices) {
            val size = matrix[y].size
            val value = when (rotation) {
                1 -> matrix[y][z][x]
                2, 3 -> matrix[y][size - 1 - z][size - 1 - x]
                else -> matrix[y][x][z]
            }
            val block = when {
                jungle && value == '1' -> wood
                jungle && value == '2' -> foliage
                !jungle && value in "234" -> if (small) wood.setValue(RotatedPillarBlock.AXIS,
                    if (value == '3') Direction.Axis.X else Direction.Axis.Y) else wood
                !jungle && value in "17" -> foliage
                else -> continue
            }
            val pos = origin.offset(x - size / 2, y, z - matrix[y][x].length / 2)
            level.setBlock(pos, block, TREE_FLAGS)
            placed += pos
            if (block.hasProperty(LeavesBlock.DISTANCE)) leafPositions += pos
        }
        finishLeaves(level, leafPositions)
        updateEdges(level, placed)
        return true
    }
}

/** Three ordered coordinate shapes for a frozen tree. */
internal class FrozenTreeFeature : Feature<NoneFeatureConfiguration>(NoneFeatureConfiguration.CODEC) {
    override fun place(context: FeaturePlaceContext<NoneFeatureConfiguration>): Boolean {
        val level = context.level()
        val pos = context.origin()
        val ground = level.getBlockState(pos.below())
        val valid = BuiltInRegistries.BLOCK.getKey(ground.block).let { it.namespace == Foundation.ID && it.path in FROZEN_GROUND }
        val covered = (ground.`is`(Blocks.SNOW) || ground.canBeReplaced()) && FROZEN_GROUND.any { level.getBlockState(pos.below(2)).`is`(exoState(it).block) }
        if ((!valid && !covered) || !level.isEmptyBlock(pos)) return false
        val shape = when (context.random().nextInt(3)) {
            0 -> TreeCoordinates.FROZEN_0
            1 -> TreeCoordinates.FROZEN_1
            else -> TreeCoordinates.FROZEN_2
        }
        placeVoxels(level, pos, shape, exoState("proxima_b_log_2"), Blocks.AIR.defaultBlockState())
        return true
    }

    private companion object {
        val FROZEN_GROUND = setOf("surface", "subsurface", "stone", "ice_surface", "ash_rock", "gold_ore", "tin_ore", "copper_ore", "coal_ore",
            "silicon_ore", "diamond_ore", "rocky_surface", "mushroom_skin", "mushroom_geyser", "mud").map { "proxima_b_$it" }.toSet()
    }
}

internal fun placeVoxels(level: WorldGenLevel, origin: BlockPos, shape: List<TreeVoxel>, wood: BlockState, leaves: BlockState) {
    val placed = shape.map { origin.offset(it.x, it.y, it.z) }
    shape.forEachIndexed { i, voxel -> level.setBlock(placed[i], if (voxel.leaves) leaves else wood, TREE_FLAGS) }
    if (leaves.hasProperty(LeavesBlock.DISTANCE)) finishLeaves(level, placed.filterIndexed { i, _ -> shape[i].leaves })
    updateEdges(level, placed)
}

/** Placement flags of vanilla trees: neighbours are told, but shapes are only updated along the finished outside. */
private const val TREE_FLAGS = Block.UPDATE_ALL or Block.UPDATE_KNOWN_SHAPE

/** The shape update vanilla trees make along their outside once complete, for trees grown in a live level; generated trees keep their neighbours as placed. */
private fun updateEdges(level: WorldGenLevel, positions: List<BlockPos>) {
    if (level !is ServerLevel) return
    val box = BoundingBox.encapsulatingPositions(positions).orElse(null) ?: return
    val shape = BitSetDiscreteVoxelShape(box.xSpan, box.ySpan, box.zSpan)
    positions.forEach { shape.fill(it.x - box.minX(), it.y - box.minY(), it.z - box.minZ()) }
    StructureTemplate.updateShapeAtEdge(level, Block.UPDATE_ALL, shape, box.minX(), box.minY(), box.minZ())
}

/**
 * Assigns modern leaf distances after a complete shape is placed, as vanilla tree generation does: up to six rounds,
 * each giving distance d to leaves among [positions] beside a log (d = 1) or a leaf at d - 1. The rounds run on the
 * states read once, and each changed leaf is written once.
 */
private fun finishLeaves(level: WorldGenLevel, positions: List<BlockPos>) {
    val leaves = LinkedHashMap<BlockPos, BlockState>()
    for (pos in positions) level.getBlockState(pos).let { if (it.hasProperty(LeavesBlock.DISTANCE)) leaves[pos] = it }
    if (leaves.isEmpty()) return
    val distances = HashMap<BlockPos, Int>()
    leaves.forEach { (pos, state) -> distances[pos] = state.getValue(LeavesBlock.DISTANCE) }
    val around = HashMap<BlockPos, BlockState>()
    fun outside(pos: BlockPos) = around.getOrPut(pos) { level.getBlockState(pos) }
    val neighbours = leaves.keys.associateWith { pos -> Direction.entries.map(pos::relative) }
    for (distance in 1 until LeavesBlock.DECAY_DISTANCE) for ((pos, sides) in neighbours) {
        if (distances.getValue(pos) <= distance) continue
        val attached = sides.any { side ->
            val leaf = distances[side]
            when {
                leaf != null -> distance > 1 && leaf == distance - 1
                distance == 1 -> outside(side).`is`(BlockTags.LOGS)
                else -> outside(side).let { it.hasProperty(LeavesBlock.DISTANCE) && it.getValue(LeavesBlock.DISTANCE) == distance - 1 }
            }
        }
        if (attached) distances[pos] = distance
    }
    leaves.forEach { (pos, state) ->
        val distance = distances.getValue(pos)
        if (distance != state.getValue(LeavesBlock.DISTANCE)) level.setBlock(pos, state.setValue(LeavesBlock.DISTANCE, distance), TREE_FLAGS)
    }
}

/** Roots and two crowns with an initial random clearance walk. */
internal class JungleTreeFeature : Feature<NoneFeatureConfiguration>(NoneFeatureConfiguration.CODEC) {
    override fun place(context: FeaturePlaceContext<NoneFeatureConfiguration>): Boolean {
        val random = context.random()
        val rare = random.nextInt(50) == 0
        return grow(context.level(), random, context.origin(), if (rare) 2 else 1, if (rare) 1 else random.nextInt(2) + 1)
    }

    fun grow(level: WorldGenLevel, random: RandomSource, pos: BlockPos, type: Int, crown: Int): Boolean {
        if (pos.y < 1 || pos.y + 1 > 256 || !level.onSoil(pos, barnardaSoil - "barnarda_c_dirt_1")) return false
        val probe = BlockPos.MutableBlockPos()
        for (y in pos.y..pos.y + 1) for (x in pos.x - 2..pos.x + 2) for (z in pos.z - 2..pos.z + 2) {
            val block = level.getBlockState(probe.set(x, y, z))
            if (y !in 0..255 || !(block.isAir || block.`is`(BlockTags.LEAVES) || block.canBeReplaced() || block.`is`(BlockTags.LOGS))) return false
        }
        if (pos.y >= 255) return true
        for (y in pos.y - 3..pos.y) {
            val dy = y - pos.y
            val radius = 1 - dy / 2
            for (x in pos.x - radius..pos.x + radius) for (z in pos.z - radius..pos.z + radius) {
                if (abs(x - pos.x) == radius && abs(z - pos.z) == radius) random.nextInt(2)
            }
        }
        val wood = exoState("barnarda_c_test_log")
        val leaves = exoState("barnarda_c_leaves")
        if ((0 until 3).any { height -> level.getBlockState(pos.above(height)).let { it.isAir || it.`is`(BlockTags.LEAVES) } }) {
            placeVoxels(level, pos, if (type == 1) TreeCoordinates.JUNGLE_ROOTS_1 else TreeCoordinates.JUNGLE_ROOTS_2, wood, leaves)
            placeVoxels(level, pos.offset(0, 6, -1), if (crown == 1) TreeCoordinates.JUNGLE_CROWN_1 else TreeCoordinates.JUNGLE_CROWN_2, wood, leaves)
        }
        return true
    }
}

/** The low, cross-shaped trees placed directly by Barnarda_C_Jungle.decorateBiome. */
internal class JungleBushFeature : Feature<NoneFeatureConfiguration>(NoneFeatureConfiguration.CODEC) {
    override fun place(context: FeaturePlaceContext<NoneFeatureConfiguration>): Boolean {
        val level = context.level()
        var pos = context.origin()
        if (!level.onSoil(pos, setOf("barnarda_c_grass")) || !level.isEmptyBlock(pos)) return false
        val wood = exoState("barnarda_c_test_log")
        val leaves = exoState("barnarda_c_leaves")
        level.setBlock(pos, wood, 3)
        if (context.random().nextInt(10) == 0) {
            pos = pos.above()
            level.setBlock(pos, wood, 3)
        }
        listOf(Direction.EAST, Direction.WEST, Direction.NORTH, Direction.SOUTH).forEach { direction ->
            level.setBlock(pos.relative(direction), leaves, 3)
            level.setBlock(pos.relative(direction, 2), leaves, 3)
        }
        listOf(pos.east().north(), pos.east().south(), pos.west().north(), pos.west().south(), pos.above()).forEach { level.setBlock(it, leaves, 3) }
        finishLeaves(level, BlockPos.betweenClosed(pos.offset(-2, 0, -2), pos.offset(2, 1, 2)).map(BlockPos::immutable))
        return true
    }
}

/** The violet sapling's two forest shapes and its eleven-by-nine-block clearance check. */
internal class VioletTreeFeature : Feature<NoneFeatureConfiguration>(NoneFeatureConfiguration.CODEC) {
    override fun place(context: FeaturePlaceContext<NoneFeatureConfiguration>): Boolean {
        val level = context.level()
        val pos = context.origin()
        val random = context.random()
        val rotation = random.nextInt(3)
        val rotation2 = random.nextInt(3)
        if (BlockPos.betweenClosed(pos.offset(-5, 2, -5), pos.offset(5, 10, 5)).any { !level.isEmptyBlock(it) }) return false
        return if (random.nextInt(2) == 0) ExoWorlds.forest.grow(level, random, pos, rotation) else ExoWorlds.forest2.grow(level, random, pos, rotation2)
    }
}
