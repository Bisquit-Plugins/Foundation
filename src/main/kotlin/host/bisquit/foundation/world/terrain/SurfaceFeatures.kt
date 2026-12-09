package host.bisquit.foundation.world.terrain

import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.tags.BiomeTags
import net.minecraft.util.RandomSource
import net.minecraft.world.level.WorldGenLevel
import net.minecraft.world.level.biome.Biomes
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.FallingBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.chunk.ChunkGenerator
import net.minecraft.world.level.levelgen.feature.Feature

/** Sealed underground crude-oil pockets, with two independent biome-dependent generation rolls. */
object OilDepositFeature : Feature {
    private val SIDES_AND_BELOW = Direction.entries.filter { it != Direction.UP }
    val CODEC: MapCodec<OilDepositFeature> = MapCodec.unit(this)

    override fun codec() = CODEC

    override fun place(level: WorldGenLevel, chunkGenerator: ChunkGenerator, random: RandomSource, origin: BlockPos): Boolean {
        val biome = level.getBiome(origin.offset(8, 0, 8))
        val chance = 0.09 * when {
            biome.`is`(BiomeTags.IS_MOUNTAIN) -> 0.5
            biome.`is`(BiomeTags.IS_OCEAN) || biome.`is`(Biomes.DESERT) -> 1.8
            else -> 1.0
        }
        val first = random.nextDouble() <= chance
        val second = random.nextDouble() <= chance
        if (!first && !second) return false
        val y = 17 + random.nextInt(10) + random.nextInt(5)
        val center = BlockPos(origin.x + 8 - random.nextInt(16), y, origin.z + 8 - random.nextInt(16))
        val radius = 3 + random.nextInt(5)
        val oil = host.bisquit.foundation.fluid.SpaceFluids.OIL.block?.get()?.defaultBlockState() ?: return false
        var placed = false
        for (x in -radius..radius) for (dy in -radius + 2..radius - 2) for (z in -radius..radius) {
            if (x * x + dy * dy * 3 + z * z > radius * radius) continue
            val pos = center.offset(x, dy, z)
            val open = SIDES_AND_BELOW.any { direction ->
                val adjacent = level.getBlockState(pos.relative(direction))
                adjacent.isAir || !adjacent.fluidState.isEmpty && adjacent.block != oil.block
            }
            if (open || level.getBlockState(pos.above()).block is FallingBlock) continue
            placed = level.setBlock(pos, oil, 2) || placed
        }
        return placed
    }
}

/**
 * Venus's and Io's vapor pools (`foundation:vapor_pool`): a buried sphere of [fluid] under air, lined with [shell],
 * and a shaft up to the surface capped by a [vent].
 */
data class VaporPoolFeature(val shell: BlockState, val fluid: BlockState, val vent: BlockState) : Feature {
    override fun codec() = CODEC

    override fun place(level: WorldGenLevel, chunkGenerator: ChunkGenerator, random: RandomSource, origin: BlockPos): Boolean {
        if (origin.y <= 4) return false
        val radius = 5 + random.nextInt(4)
        val radiusSq = radius * radius
        for (pos in BlockPos.betweenClosed(origin.offset(-radius, -radius, -radius), origin.offset(radius, radius, radius))) {
            val dy = pos.y - origin.y
            val distance = (pos.x - origin.x) * (pos.x - origin.x) + dy * dy + (pos.z - origin.z) * (pos.z - origin.z)
            if (distance > radiusSq) continue
            val state = when {
                distance >= radiusSq - 16 -> shell
                dy <= 0 -> fluid
                else -> Primer.AIR
            }
            level.setBlock(pos, state, 2)
        }
        var vented = false
        for (y in level.maxY downTo origin.y + 1) {
            val pos = BlockPos(origin.x, y, origin.z)
            if (level.getBlockState(pos).isAir) continue
            if (vented) level.setBlock(pos, Primer.AIR, 2) else ventAt(level, pos, vent, random)
            vented = true
        }
        return true
    }

    companion object {
        val CODEC: MapCodec<VaporPoolFeature> = RecordCodecBuilder.mapCodec { i ->
            i.group(
                BLOCK_STATE.fieldOf("shell").forGetter(VaporPoolFeature::shell),
                BLOCK_STATE.fieldOf("fluid").forGetter(VaporPoolFeature::fluid),
                BLOCK_STATE.fieldOf("vent").forGetter(VaporPoolFeature::vent),
            ).apply(i, ::VaporPoolFeature)
        }
    }
}

/**
 * Io's lava geysers (`foundation:lava_vent`), placed on the surface. On [ground], half the time, a [vent] stands on
 * [fluid] that feeds it, with fluid spilling over it; on a pool of [fluid] a vent forms in its surface.
 */
data class LavaVentFeature(val ground: Block, val vent: BlockState, val fluid: BlockState) : Feature {
    override fun codec() = CODEC

    override fun place(level: WorldGenLevel, chunkGenerator: ChunkGenerator, random: RandomSource, pos: BlockPos): Boolean {
        val below = level.getBlockState(pos.below())
        when {
            below.`is`(ground) -> {
                if (random.nextInt(2) != 0) return false
                level.setBlock(pos.below(), fluid, 2)
                ventAt(level, pos, vent, random)
                level.setBlock(pos.above(), fluid, 2)
                level.scheduleTick(pos.above(), fluid.fluidState.type, 0)
            }
            below.fluidState.type.isSame(fluid.fluidState.type) -> {
                ventAt(level, pos.below(), vent, random)
                level.setBlock(pos.below(2), fluid, 2)
            }
            else -> return false
        }
        return true
    }

    companion object {
        val CODEC: MapCodec<LavaVentFeature> = RecordCodecBuilder.mapCodec { i ->
            i.group(
                BuiltInRegistries.BLOCK.byNameCodec().fieldOf("ground").forGetter(LavaVentFeature::ground),
                BLOCK_STATE.fieldOf("vent").forGetter(LavaVentFeature::vent),
                BLOCK_STATE.fieldOf("fluid").forGetter(LavaVentFeature::fluid),
            ).apply(i, ::LavaVentFeature)
        }
    }
}

/** Places a [vent] with its first tick scheduled, which a geyser otherwise only gets from onPlace, never called in world generation. */
private fun ventAt(level: WorldGenLevel, pos: BlockPos, vent: BlockState, random: RandomSource) {
    level.setBlock(pos, vent, 2)
    level.scheduleTick(pos, vent.block, 10 + random.nextInt(10))
}
