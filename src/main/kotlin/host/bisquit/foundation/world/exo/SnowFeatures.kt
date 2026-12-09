package host.bisquit.foundation.world.exo

import net.minecraft.core.BlockPos
import net.minecraft.util.RandomSource
import net.minecraft.world.level.WorldGenLevel
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.SnowLayerBlock
import net.minecraft.world.level.chunk.ChunkGenerator
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.level.levelgen.feature.Feature

/** WE_SnowGen with Barnarda_C_Mountains' altitude, jitter, full snow blocks and water freezing. */
internal class MountainSnowFeature : FixedFeature() {
    override fun place(level: WorldGenLevel, chunkGenerator: ChunkGenerator, random: RandomSource, origin: BlockPos): Boolean {
        val pos = BlockPos.MutableBlockPos()
        for (x in 0 until 16) for (z in 0 until 16) {
            val wx = origin.x + x
            val wz = origin.z + z
            // Everything above the highest block is air: only its altitude draws are kept.
            val top = level.getHeight(Heightmap.Types.WORLD_SURFACE, wx, wz) - 1
            var y = 255
            while (y > top && y >= 120 + random.nextInt(9)) y--
            if (y > top) continue
            while (y >= 120 + random.nextInt(9)) {
                pos.set(wx, y, wz)
                val block = level.getBlockState(pos)
                if (!block.isAir) {
                    if (block.`is`(Blocks.WATER)) {
                        level.setBlock(pos, Blocks.ICE.defaultBlockState(), 2)
                        if (random.nextInt(3) == 0) level.setBlock(pos.above(), Blocks.SNOW_BLOCK.defaultBlockState(), 2)
                    } else level.setBlock(pos.above(), Blocks.SNOW_BLOCK.defaultBlockState(), 2)
                    break
                }
                y--
            }
        }
        return true
    }
}

internal enum class C1Plants(val id: String, val layers: Int) {
    LOWLANDS("lowlands", 0), PLAINS("plains", 3), HILLS("hills", 4),
    ICE_MOUNTAINS("ice_mountains", 4), HIGHLANDS("highlands", 0),
}

/** The five C1 decorators: variable snow thickness and twenty cave-dripstone attempts per chunk. */
internal class C1PlantsFeature(private val kind: C1Plants, private val attempts: VegetationConfig) : Feature {
    override fun codec() = CODECS.getValue(kind)

    override fun place(level: WorldGenLevel, chunkGenerator: ChunkGenerator, random: RandomSource, origin: BlockPos): Boolean {
        lake(level, random, origin, Blocks.WATER.defaultBlockState(), attempts["water_lake_chance"], 20, true)
        lake(level, random, origin, Blocks.LAVA.defaultBlockState(), attempts["lava_lake_chance"], 40, true)
        repeat(attempts["snow"]) {
            val pos = surface(level, random, origin)
            if (level.isEmptyBlock(pos) && level.onSoil(pos, setOf("barnarda_c1_snowy_surface"))) {
                level.setBlock(pos, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, random.nextInt(kind.layers) + 1), 3)
            }
        }
        repeat(attempts["dripstone"]) { ExoWorlds.dripstone.generate(level, random, origin) }
        return true
    }

    companion object {
        val CODECS = VegetationConfig.codecs(C1Plants.entries, ::C1PlantsFeature) { it.attempts }
    }
}
