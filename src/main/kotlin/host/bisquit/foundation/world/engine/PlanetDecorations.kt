package host.bisquit.foundation.world.engine

import host.bisquit.foundation.Foundation
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.levelgen.feature.Feature
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration

/** A single displaced slimeling egg attempt, after the biome's one-in-four or one-in-five roll. */
object MarsEggFeature : Feature<NoneFeatureConfiguration>(NoneFeatureConfiguration.CODEC) {
    override fun place(context: FeaturePlaceContext<NoneFeatureConfiguration>): Boolean {
        val random = context.random()
        val center = context.origin().offset(random.nextInt(16) + 8, 0, random.nextInt(16) + 8)
        val pos = center.offset(random.nextInt(8) - random.nextInt(8), random.nextInt(4) - random.nextInt(4), random.nextInt(8) - random.nextInt(8))
        val level = context.level()
        if (!level.isEmptyBlock(pos) || !level.getBlockState(pos.below()).`is`(planetBlock("mars_fine_regolith"))) return false
        val color = listOf("red", "blue", "yellow")[random.nextInt(3)]
        return level.setBlock(pos, planetBlock("${color}_slimeling_egg").defaultBlockState(), 2)
    }
}

/** Enceladus's underground crystals. Mountain attempts scatter a short cluster at a shared height. */
class EnceladusCrystalFeature(private val clustered: Boolean) : Feature<NoneFeatureConfiguration>(NoneFeatureConfiguration.CODEC) {
    override fun place(context: FeaturePlaceContext<NoneFeatureConfiguration>): Boolean {
        val random = context.random()
        val level = context.level()
        val ground = planetBlock("enceladus_grunt")
        val crystal = planetBlock("enceladus_crystal").defaultBlockState()
        fun put(pos: BlockPos) {
            if (level.isEmptyBlock(pos) && level.getBlockState(pos.below()).`is`(ground))
                level.setBlock(pos, crystal.setValue(BlockStateProperties.HORIZONTAL_FACING, directions[random.nextInt(4)]), 2)
            if (level.isEmptyBlock(pos) && level.getBlockState(pos.above()).`is`(ground))
                level.setBlock(pos, crystal.setValue(BlockStateProperties.HORIZONTAL_FACING, directions[random.nextInt(4)]), 2)
        }
        if (!clustered) put(context.origin()) else {
            var j = 1
            while (j < random.nextInt(3) + 3) {
                put(context.origin().offset(j * if (random.nextBoolean()) 1 else -1, 0, j * if (random.nextBoolean()) 1 else -1))
                j++
            }
        }
        return true
    }

    private val directions = listOf(Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST)
}

/** Triton's secondary vents lie on X coordinates divisible by 150, one sampled column per plains chunk. */
object TritonStripedGeyserFeature : Feature<NoneFeatureConfiguration>(NoneFeatureConfiguration.CODEC) {
    override fun place(context: FeaturePlaceContext<NoneFeatureConfiguration>): Boolean {
        val pos = context.origin()
        val level = context.level()
        if (pos.x % 150 != 0 || !level.isEmptyBlock(pos.above()) || !level.getBlockState(pos.below()).`is`(planetBlock("triton_grunt"))) return false
        return level.setBlock(pos.below(), planetBlock("triton_geyser_2").defaultBlockState(), 3)
    }
}

private fun planetBlock(name: String) = BuiltInRegistries.BLOCK.get(Foundation.id(name))
