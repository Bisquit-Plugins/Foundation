package host.bisquit.foundation.world.terrain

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
import net.minecraft.world.level.levelgen.feature.Feature
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration

/** Sealed underground crude-oil pockets, with two independent biome-dependent generation rolls. */
object OilDepositFeature : Feature<NoneFeatureConfiguration>(NoneFeatureConfiguration.CODEC) {
    private val SIDES_AND_BELOW = Direction.entries.filter { it != Direction.UP }

    override fun place(context: FeaturePlaceContext<NoneFeatureConfiguration>): Boolean {
        val level = context.level()
        val random = context.random()
        val biome = level.getBiome(context.origin().offset(8, 0, 8))
        val chance = 0.09 * when {
            biome.`is`(BiomeTags.IS_MOUNTAIN) -> 0.5
            biome.`is`(BiomeTags.IS_OCEAN) || biome.`is`(Biomes.DESERT) -> 1.8
            else -> 1.0
        }
        val first = random.nextDouble() <= chance
        val second = random.nextDouble() <= chance
        if (!first && !second) return false
        val y = 17 + random.nextInt(10) + random.nextInt(5)
        val center = BlockPos(context.origin().x + 8 - random.nextInt(16), y, context.origin().z + 8 - random.nextInt(16))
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
data class VaporPoolConfig(val shell: BlockState, val fluid: BlockState, val vent: BlockState) : FeatureConfiguration {
    companion object {
        val CODEC = RecordCodecBuilder.create { i ->
            i.group(
                BLOCK_STATE.fieldOf("shell").forGetter(VaporPoolConfig::shell),
                BLOCK_STATE.fieldOf("fluid").forGetter(VaporPoolConfig::fluid),
                BLOCK_STATE.fieldOf("vent").forGetter(VaporPoolConfig::vent),
            ).apply(i, ::VaporPoolConfig)
        }
    }
}

object VaporPoolFeature : Feature<VaporPoolConfig>(VaporPoolConfig.CODEC) {
    override fun place(context: FeaturePlaceContext<VaporPoolConfig>): Boolean {
        val origin = context.origin()
        val level = context.level()
        val config = context.config()
        if (origin.y <= 4) return false
        val radius = 5 + context.random().nextInt(4)
        val radiusSq = radius * radius
        for (pos in BlockPos.betweenClosed(origin.offset(-radius, -radius, -radius), origin.offset(radius, radius, radius))) {
            val dy = pos.y - origin.y
            val distance = (pos.x - origin.x) * (pos.x - origin.x) + dy * dy + (pos.z - origin.z) * (pos.z - origin.z)
            if (distance > radiusSq) continue
            val state = when {
                distance >= radiusSq - 16 -> config.shell
                dy <= 0 -> config.fluid
                else -> Primer.AIR
            }
            level.setBlock(pos, state, 2)
        }
        var vented = false
        for (y in level.maxBuildHeight - 1 downTo origin.y + 1) {
            val pos = BlockPos(origin.x, y, origin.z)
            if (level.getBlockState(pos).isAir) continue
            if (vented) level.setBlock(pos, Primer.AIR, 2) else ventAt(level, pos, config.vent, context.random())
            vented = true
        }
        return true
    }
}

/**
 * Io's lava geysers (`foundation:lava_vent`), placed on the surface. On [ground], half the time, a [vent] stands on
 * [fluid] that feeds it, with fluid spilling over it; on a pool of [fluid] a vent forms in its surface.
 */
data class LavaVentConfig(val ground: Block, val vent: BlockState, val fluid: BlockState) : FeatureConfiguration {
    companion object {
        val CODEC = RecordCodecBuilder.create { i ->
            i.group(
                BuiltInRegistries.BLOCK.byNameCodec().fieldOf("ground").forGetter(LavaVentConfig::ground),
                BLOCK_STATE.fieldOf("vent").forGetter(LavaVentConfig::vent),
                BLOCK_STATE.fieldOf("fluid").forGetter(LavaVentConfig::fluid),
            ).apply(i, ::LavaVentConfig)
        }
    }
}

object LavaVentFeature : Feature<LavaVentConfig>(LavaVentConfig.CODEC) {
    override fun place(context: FeaturePlaceContext<LavaVentConfig>): Boolean {
        val pos = context.origin()
        val level = context.level()
        val config = context.config()
        val below = level.getBlockState(pos.below())
        when {
            below.`is`(config.ground) -> {
                if (context.random().nextInt(2) != 0) return false
                level.setBlock(pos.below(), config.fluid, 2)
                ventAt(level, pos, config.vent, context.random())
                level.setBlock(pos.above(), config.fluid, 2)
                level.scheduleTick(pos.above(), config.fluid.fluidState.type, 0)
            }
            below.fluidState.type.isSame(config.fluid.fluidState.type) -> {
                ventAt(level, pos.below(), config.vent, context.random())
                level.setBlock(pos.below(2), config.fluid, 2)
            }
            else -> return false
        }
        return true
    }
}

/** Places a [vent] with its first tick scheduled, which a geyser otherwise only gets from onPlace, never called in world generation. */
private fun ventAt(level: WorldGenLevel, pos: BlockPos, vent: BlockState, random: RandomSource) {
    level.setBlock(pos, vent, 2)
    level.scheduleTick(pos, vent.block, 10 + random.nextInt(10))
}
