package host.bisquit.foundation.world.engine

import host.bisquit.foundation.Foundation
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import com.mojang.serialization.MapCodec
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.util.RandomSource
import net.minecraft.world.level.WorldGenLevel
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.chunk.ChunkGenerator
import net.minecraft.world.level.levelgen.feature.Feature

/** Enceladus's underground crystals. Mountain attempts scatter a short cluster at a shared height. */
class EnceladusCrystalFeature private constructor(private val clustered: Boolean) : Feature {
    private val unitCodec: MapCodec<EnceladusCrystalFeature> = MapCodec.unit(this)

    override fun codec() = unitCodec

    override fun place(level: WorldGenLevel, chunkGenerator: ChunkGenerator, random: RandomSource, origin: BlockPos): Boolean {
        val ground = planetBlock("enceladus_grunt")
        val crystal = planetBlock("enceladus_crystal").defaultBlockState()
        fun put(pos: BlockPos) {
            if (level.isEmptyBlock(pos) && level.getBlockState(pos.below()).`is`(ground))
                level.setBlock(pos, crystal.setValue(BlockStateProperties.HORIZONTAL_FACING, directions[random.nextInt(4)]), 2)
            if (level.isEmptyBlock(pos) && level.getBlockState(pos.above()).`is`(ground))
                level.setBlock(pos, crystal.setValue(BlockStateProperties.HORIZONTAL_FACING, directions[random.nextInt(4)]), 2)
        }
        if (!clustered) put(origin) else {
            var j = 1
            while (j < random.nextInt(3) + 3) {
                put(origin.offset(j * if (random.nextBoolean()) 1 else -1, 0, j * if (random.nextBoolean()) 1 else -1))
                j++
            }
        }
        return true
    }

    private val directions = listOf(Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST)

    companion object {
        val SINGLE = EnceladusCrystalFeature(clustered = false)
        val CLUSTER = EnceladusCrystalFeature(clustered = true)
    }
}

/** Triton's secondary vents lie on X coordinates divisible by 150, one sampled column per plains chunk. */
object TritonStripedGeyserFeature : Feature {
    val CODEC: MapCodec<TritonStripedGeyserFeature> = MapCodec.unit(this)

    override fun codec() = CODEC

    override fun place(level: WorldGenLevel, chunkGenerator: ChunkGenerator, random: RandomSource, pos: BlockPos): Boolean {
        if (pos.x % 150 != 0 || !level.isEmptyBlock(pos.above()) || !level.getBlockState(pos.below()).`is`(planetBlock("triton_grunt"))) return false
        return level.setBlock(pos.below(), planetBlock("triton_geyser_2").defaultBlockState(), 3)
    }
}

private fun planetBlock(name: String) = BuiltInRegistries.BLOCK.getValue(Foundation.id(name))
