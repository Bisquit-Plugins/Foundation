package host.bisquit.space.world.terrain

import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.levelgen.feature.Feature
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration

/**
 * Venus's and Io's vapor pools (`bisquitspace:vapor_pool`): a buried sphere of [fluid] under air, lined with [shell],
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
            level.setBlock(pos, if (vented) Primer.AIR else config.vent, 2)
            vented = true
        }
        return true
    }
}

/**
 * Io's lava geysers (`bisquitspace:lava_vent`), placed on the surface. On [ground] the block below turns to [fluid]
 * with a [vent] above half the time and fluid spilling over it; on a pool of [fluid] a vent forms in its surface.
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
                level.setBlock(pos.below(), config.fluid, 2)
                if (context.random().nextInt(2) == 0) level.setBlock(pos, config.vent, 3)
                level.setBlock(pos.above(), config.fluid, 2)
            }
            below.fluidState.type.isSame(config.fluid.fluidState.type) -> {
                level.setBlock(pos.below(), config.vent, 3)
                level.setBlock(pos.below(2), config.fluid, 2)
            }
            else -> return false
        }
        return true
    }
}
