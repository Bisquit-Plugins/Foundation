package host.bisquit.space.world.exo

import host.bisquit.space.BisquitSpace
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.tags.BlockTags
import net.minecraft.util.RandomSource
import net.minecraft.world.level.WorldGenLevel
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.LeavesBlock
import net.minecraft.world.level.block.RotatedPillarBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.levelgen.feature.Feature
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration

internal fun exoState(name: String): BlockState = BuiltInRegistries.BLOCK.get(BisquitSpace.id(name)).defaultBlockState()

internal val barnardaSoil = setOf("barnarda_c_grass", "barnarda_c_dirt", "barnarda_c_dirt_1")

internal fun WorldGenLevel.onSoil(pos: BlockPos, soils: Set<String>) = soils.any { getBlockState(pos.below()).`is`(exoState(it).block) }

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
                !jungle && value in "234" -> if (small) wood.setValue(RotatedPillarBlock.AXIS, if (value == '3') Direction.Axis.X else Direction.Axis.Y) else wood
                !jungle && value in "17" -> foliage
                else -> continue
            }
            val pos = origin.offset(x - size / 2, y, z - matrix[y][x].length / 2)
            level.setBlock(pos, block, 3)
            if (block.hasProperty(LeavesBlock.DISTANCE)) leafPositions += pos
        }
        finishLeaves(level, leafPositions)
        return true
    }
}

/** WorldGenFrozenTree's three ordered coordinate shapes; the old provider never enabled this generator. */
internal class FrozenTreeFeature : Feature<NoneFeatureConfiguration>(NoneFeatureConfiguration.CODEC) {
    override fun place(context: FeaturePlaceContext<NoneFeatureConfiguration>): Boolean {
        val level = context.level()
        val pos = context.origin()
        val ground = level.getBlockState(pos.below())
        val valid = BuiltInRegistries.BLOCK.getKey(ground.block).let { it.namespace == BisquitSpace.ID && it.path in FROZEN_GROUND }
        val covered = (ground.`is`(Blocks.SNOW) || ground.canBeReplaced()) && FROZEN_GROUND.any { level.getBlockState(pos.below(2)).`is`(exoState(it).block) }
        if ((!valid && !covered) || !level.isEmptyBlock(pos)) return false
        val shape = when (context.random().nextInt(3)) {
            0 -> TreeCoordinates.FROZEN_0
            1 -> TreeCoordinates.FROZEN_1
            else -> TreeCoordinates.FROZEN_2
        }
        placeVoxels(level, pos, shape, exoState("proxima_b_log_2"), Blocks.AIR.defaultBlockState(), 3)
        return true
    }

    private companion object {
        val FROZEN_GROUND = setOf("surface", "subsurface", "stone", "ice_surface", "ash_rock", "gold_ore", "tin_ore", "copper_ore", "coal_ore", "silicon_ore", "diamond_ore", "rocky_surface", "mushroom_skin", "mushroom_geyser", "mud").map { "proxima_b_$it" }.toSet()
    }
}

internal fun placeVoxels(level: WorldGenLevel, origin: BlockPos, shape: List<TreeVoxel>, wood: BlockState, leaves: BlockState, flags: Int = 2) {
    shape.forEach { level.setBlock(origin.offset(it.x, it.y, it.z), if (it.leaves) leaves else wood, flags) }
    if (leaves.hasProperty(LeavesBlock.DISTANCE)) finishLeaves(level, shape.filter { it.leaves }.map { origin.offset(it.x, it.y, it.z) })
}

/** Assigns modern leaf distances after a complete shape is placed, as vanilla tree generation does. */
private fun finishLeaves(level: WorldGenLevel, positions: List<BlockPos>) {
    for (distance in 1 until LeavesBlock.DECAY_DISTANCE) for (pos in positions) {
        val state = level.getBlockState(pos)
        if (!state.hasProperty(LeavesBlock.DISTANCE) || state.getValue(LeavesBlock.DISTANCE) <= distance) continue
        val attached = Direction.entries.any { direction ->
            val neighbor = level.getBlockState(pos.relative(direction))
            if (distance == 1) neighbor.`is`(BlockTags.LOGS)
            else neighbor.hasProperty(LeavesBlock.DISTANCE) && neighbor.getValue(LeavesBlock.DISTANCE) == distance - 1
        }
        if (attached) level.setBlock(pos, state.setValue(LeavesBlock.DISTANCE, distance), 2)
    }
}

/** WorldGenTree_Jungle's roots and two crowns, retaining the initial random clearance walk. */
internal class JungleTreeFeature : Feature<NoneFeatureConfiguration>(NoneFeatureConfiguration.CODEC) {
    override fun place(context: FeaturePlaceContext<NoneFeatureConfiguration>): Boolean {
        val random = context.random()
        val rare = random.nextInt(50) == 0
        return grow(context.level(), random, context.origin(), if (rare) 2 else 1, if (rare) 1 else random.nextInt(2) + 1)
    }

    fun grow(level: WorldGenLevel, random: RandomSource, pos: BlockPos, type: Int, crown: Int): Boolean {
        if (pos.y < 1 || pos.y + 1 > 256 || !level.onSoil(pos, barnardaSoil - "barnarda_c_dirt_1")) return false
        for (y in pos.y..pos.y + 1) for (x in pos.x - 2..pos.x + 2) for (z in pos.z - 2..pos.z + 2) {
            val block = level.getBlockState(BlockPos(x, y, z))
            if (y !in 0..255 || !(block.isAir || block.`is`(BlockTags.LEAVES) || block.canBeReplaced() || block.`is`(BlockTags.LOGS))) return false
        }
        if (pos.y >= 255) return true
        for (y in pos.y - 3..pos.y) {
            val dy = y - pos.y
            val radius = 1 - dy / 2
            for (x in pos.x - radius..pos.x + radius) for (z in pos.z - radius..pos.z + radius) {
                if (kotlin.math.abs(x - pos.x) == radius && kotlin.math.abs(z - pos.z) == radius) random.nextInt(2)
            }
        }
        val wood = exoState("barnarda_c_test_log")
        val leaves = exoState("barnarda_c_leaves")
        for (height in 0 until 3) {
            val block = level.getBlockState(pos.above(height))
            if (block.isAir || block.`is`(BlockTags.LEAVES)) {
                placeVoxels(level, pos, if (type == 1) TreeCoordinates.JUNGLE_ROOTS_1 else TreeCoordinates.JUNGLE_ROOTS_2, wood, leaves)
                placeVoxels(level, pos.offset(0, 6, -1), if (crown == 1) TreeCoordinates.JUNGLE_CROWN_1 else TreeCoordinates.JUNGLE_CROWN_2, wood, leaves)
            }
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
