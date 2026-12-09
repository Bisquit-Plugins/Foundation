package host.bisquit.foundation.world.terrain

import host.bisquit.foundation.Foundation
import com.mojang.serialization.MapCodec
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.util.RandomSource
import net.minecraft.world.level.WorldGenLevel
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.chunk.ChunkGenerator
import net.minecraft.world.level.levelgen.feature.Feature

object NickelDepositFeature : Feature {
    val CODEC: MapCodec<NickelDepositFeature> = MapCodec.unit(this)

    private val matrix = listOf(
        listOf("0000", "0110", "0110", "0000"),
        listOf("0110", "1221", "1321", "0110"),
        listOf("1110", "1210", "1110", "0000"),
        listOf("0100", "1110", "0100", "0000"),
    )

    override fun codec() = CODEC

    override fun place(level: WorldGenLevel, chunkGenerator: ChunkGenerator, random: RandomSource, origin: BlockPos): Boolean {
        if (random.nextInt(100) >= 85) return false
        val rock = BuiltInRegistries.BLOCK.getValue(Foundation.id("asteroid_rock")).defaultBlockState()
        val nickel = BuiltInRegistries.BLOCK.getValue(Foundation.id("nickel_ore")).defaultBlockState()
        val copper = Blocks.COPPER_ORE.defaultBlockState()
        for (y in matrix.indices) for (x in 0..3) for (z in 0..3) {
            val cell = when (random.nextInt(4)) {
                0 -> matrix[y][x][z]
                1 -> matrix[y][z][x]
                2 -> matrix[y][3 - x][3 - z]
                else -> matrix[y][3 - z][x]
            }
            val mixed = if (random.nextBoolean()) copper else nickel
            val pos = origin.offset(x + 6, y, z + 6)
            if (!level.getBlockState(pos).isSolidRender) continue
            val block = when (cell) {
                '1' -> rock
                '2' -> nickel
                '3' -> mixed
                else -> continue
            }
            level.setBlock(pos, block, 2)
        }
        return true
    }
}
