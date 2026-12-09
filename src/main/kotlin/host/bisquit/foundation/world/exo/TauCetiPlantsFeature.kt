package host.bisquit.foundation.world.exo

import net.minecraft.core.BlockPos
import net.minecraft.util.RandomSource
import net.minecraft.world.level.WorldGenLevel
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.chunk.ChunkGenerator
import net.minecraft.world.level.levelgen.feature.Feature

internal enum class TauCetiPlants(val id: String) { SHELF("shelf"), ALGAE("algae"), DEEP("deep") }

/** The three active Tau Ceti decorators, including full-column scans and segmented algae. */
internal class TauCetiPlantsFeature(private val kind: TauCetiPlants, private val attempts: VegetationConfig) : Feature {
    override fun codec() = CODECS.getValue(kind)

    override fun place(level: WorldGenLevel, chunkGenerator: ChunkGenerator, random: RandomSource, origin: BlockPos): Boolean {
        val stone = exoState("tauceti_f_stone")
        fun scan(count: Int, action: (BlockPos) -> Boolean) {
            repeat(count) {
                val x = origin.x + random.nextInt(16) + 8
                val z = origin.z + random.nextInt(16) + 8
                var state = level.getBlockState(BlockPos(x, 100, z))
                for (y in 100 downTo 1) {
                    val below = level.getBlockState(BlockPos(x, y - 1, z))
                    if (state.`is`(Blocks.WATER) && below == stone) {
                        if (action(BlockPos(x, y, z))) break
                        state = level.getBlockState(BlockPos(x, y - 1, z))
                    } else state = below
                }
            }
        }
        fun algae(pos: BlockPos) {
            val size = random.nextInt(15) + 1
            putPlant(level, pos, "algae_base")
            for (l in 1 until size - 1) if (level.getBlockState(pos.above(l + 1)).`is`(Blocks.WATER)) putPlant(level, pos.above(l), "algae")
            if (level.getBlockState(pos.above(size)).`is`(Blocks.WATER)) putPlant(level, pos.above(size - 1), "algae_top")
        }
        when (kind) {
            TauCetiPlants.SHELF -> {
                scan(attempts["red_algae"]) { pos ->
                    if (pos.y < 91) putPlant(level, pos, "red_algae")
                    false
                }
                scan(attempts["slime_algae"]) { pos ->
                    if (pos.y < 90) {
                        putPlant(level, pos, "slime_algae_base")
                        putPlant(level, pos.above(), "slime_algae_top")
                    }
                    false
                }
            }
            TauCetiPlants.ALGAE -> scan(attempts["algae"]) { pos -> algae(pos); true }
            TauCetiPlants.DEEP -> {
                scan(attempts["dirt_discs"]) { pos ->
                    circle(level, random, pos, exoState("tauceti_f_dirt"), stone, 8)
                    false
                }
                scan(attempts["algae"]) { pos -> if (pos.y > 35) { algae(pos); true } else false }
                scan(attempts["thick_algae"]) { pos ->
                    if (pos.y > 35) putPlant(level, pos, "thick_algae")
                    false
                }
            }
        }
        return true
    }

    private fun putPlant(level: WorldGenLevel, pos: BlockPos, name: String) {
        level.setBlock(pos, exoState("tauceti_f_$name").setValue(BlockStateProperties.WATERLOGGED, true), 3)
    }

    companion object {
        val CODECS = VegetationConfig.codecs(TauCetiPlants.entries, ::TauCetiPlantsFeature) { it.attempts }
    }
}
