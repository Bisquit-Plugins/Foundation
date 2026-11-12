package host.bisquit.foundation.world.exo.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.gs.exo.Barnards
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.world.exo.exoState
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.Registries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.resources.ResourceKey
import net.minecraft.util.RandomSource
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.LeavesBlock
import net.minecraft.world.level.block.SaplingBlock
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object ExoVegetationGameTests {
    private data class Tree(val ground: String, val trunk: String, val leaves: String?)

    private val trees = mapOf(
        "barnarda_c_forest_tree" to Tree("barnarda_c_grass", "barnarda_c_test_log", "barnarda_c_leaves"),
        "barnarda_c_forest_tree_2" to Tree("barnarda_c_grass", "barnarda_c_test_log", "barnarda_c_leaves"),
        "barnarda_c_small_tree" to Tree("barnarda_c_grass", "barnarda_c_test_log", "barnarda_c_leaves"),
        "barnarda_c_swamp_tree" to Tree("barnarda_c_dirt", "barnarda_c_test_log", "barnarda_c_leaves"),
        "barnarda_c_swamp_tree_2" to Tree("barnarda_c_dirt_1", "barnarda_c_test_log", "barnarda_c_leaves"),
        "barnarda_c_jungle_tree" to Tree("barnarda_c_grass", "barnarda_c_test_log", "barnarda_c_leaves"),
        "barnarda_c_jungle_bush" to Tree("barnarda_c_grass", "barnarda_c_test_log", "barnarda_c_leaves"),
        "barnarda_c_violet_tree" to Tree("barnarda_c_grass", "barnarda_c_test_log", "barnarda_c_leaves"),
        "proxima_b_burnt_tree" to Tree("proxima_b_grass", "proxima_b_log_1", null),
        "proxima_b_burnt_tree_2" to Tree("proxima_b_grass", "proxima_b_log_1", null),
        "proxima_b_ice_tree" to Tree("proxima_b_ice_surface", "proxima_b_log_2", null),
        "proxima_b_frozen_tree" to Tree("proxima_b_ice_surface", "proxima_b_log_2", null),
        "proxima_b_mushroom" to Tree("proxima_b_rocky_surface", "proxima_b_mushroom_log", "proxima_b_mushroom_skin"),
    )

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 200)
    @JvmStatic
    fun everyTreeGrowsOnlyOnItsGround(helper: GameTestHelper) {
        val level = helper.level
        val pos = helper.absolutePos(BlockPos(0, 90, 0))
        val box = BlockPos.betweenClosed(pos.offset(-8, -1, -8), pos.offset(16, 34, 16)).map(BlockPos::immutable)
        for ((name, expected) in trees) {
            val feature = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE)
                .getOrThrow(ResourceKey.create(Registries.CONFIGURED_FEATURE, Foundation.id(name)))
            box.forEach { level.setBlock(it, Blocks.AIR.defaultBlockState(), 2) }
            level.setBlock(pos.below(), Blocks.BEDROCK.defaultBlockState(), 2)
            val before = box.map(level::getBlockState)
            helper.assertTrue(!feature.place(level, level.chunkSource.generator, RandomSource.create(19), pos), "$name accepted bedrock")
            helper.assertTrue(before == box.map(level::getBlockState), "$name changed blocks on invalid ground")
            level.setBlock(pos.below(), exoState(expected.ground), 2)
            helper.assertTrue(feature.place(level, level.chunkSource.generator, RandomSource.create(19), pos), "$name rejected ${expected.ground}")
            helper.assertTrue(box.any { level.getBlockState(it).`is`(exoState(expected.trunk).block) }, "$name has no trunk")
            expected.leaves?.let { leaves ->
                helper.assertTrue(box.any { level.getBlockState(it).`is`(exoState(leaves).block) }, "$name has no leaves or cap")
                if (exoState(leaves).hasProperty(LeavesBlock.DISTANCE)) {
                    helper.assertTrue(box.any { level.getBlockState(it).let { state -> state.`is`(exoState(leaves)
                        .block) && state.getValue(LeavesBlock.DISTANCE) < LeavesBlock.DECAY_DISTANCE } }, "$name leaves have no connection to their trunk")
                }
            }
        }
        box.forEach { level.setBlock(it, Blocks.AIR.defaultBlockState(), 2) }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun violetSaplingUsesPortedForestTrees(helper: GameTestHelper) {
        val level = helper.level
        val pos = helper.absolutePos(BlockPos(0, 90, 0))
        val box = BlockPos.betweenClosed(pos.offset(-8, 0, -8), pos.offset(8, 15, 8)).map(BlockPos::immutable)
        box.forEach { level.setBlock(it, Blocks.AIR.defaultBlockState(), 2) }
        level.setBlock(pos.below(), Barnards.GRASS.get().defaultBlockState(), 2)
        val sapling = Barnards.SAPLING.get()
        val state = sapling.defaultBlockState().setValue(SaplingBlock.STAGE, 1)
        level.setBlock(pos, state, 2)
        sapling.advanceTree(level, pos, state, RandomSource.create(19))
        helper.assertTrue(box.any { level.getBlockState(it).`is`(Barnards.VIOLET_LOG.get()) }, "sapling produced no violet log")
        helper.assertTrue(box.any { level.getBlockState(it).`is`(Barnards.LEAVES.get()) }, "sapling produced no leaves")
        box.forEach { level.setBlock(it, Blocks.AIR.defaultBlockState(), 2) }
        level.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), 2)
        helper.succeed()
    }
}
