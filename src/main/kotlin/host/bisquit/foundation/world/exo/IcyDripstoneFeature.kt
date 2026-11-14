package host.bisquit.foundation.world.exo

import host.bisquit.foundation.content.gs.exo.IcicleBlock
import net.minecraft.core.BlockPos
import net.minecraft.util.RandomSource
import net.minecraft.world.level.WorldGenLevel
import net.minecraft.world.level.levelgen.feature.Feature
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration
import kotlin.math.abs

/** Independent ceiling and floor scans with a five-piece dripstone taper. */
internal class IcyDripstoneFeature : Feature<NoneFeatureConfiguration>(NoneFeatureConfiguration.CODEC) {
    override fun place(context: FeaturePlaceContext<NoneFeatureConfiguration>): Boolean =
        generate(context.level(), context.random(), context.origin())

    fun generate(level: WorldGenLevel, random: RandomSource, chunkPos: BlockPos): Boolean {
        val x = chunkPos.x + random.nextInt(16) + 8
        val z = chunkPos.z + random.nextInt(16) + 8
        var placed = false
        val pos = BlockPos.MutableBlockPos()
        for (y in 100 downTo 46) {
            pos.set(x, y, z)
            if (validSurface(level, pos) && !level.canSeeSky(pos) && level.isEmptyBlock(pos.below())) placed = spike(level, random, pos.immutable(), false) || placed
        }
        for (y in 20 until 60) {
            pos.set(x, y, z)
            if (validSurface(level, pos) && level.isEmptyBlock(pos.above())) placed = spike(level, random, pos.immutable(), true) || placed
        }
        return placed
    }

    private fun validSurface(level: WorldGenLevel, pos: BlockPos): Boolean {
        val state = level.getBlockState(pos)
        return SURFACES.any { state == exoState(it) }
    }

    private companion object {
        val SURFACES = listOf("barnarda_c1_snowy_subsurface", "barnarda_c1_icy_subsurface", "barnarda_c1_stone")
    }

    private fun spike(level: WorldGenLevel, random: RandomSource, pos: BlockPos, up: Boolean): Boolean {
        var gap = 0
        fun offset(length: Int) = if (up) pos.above(length) else pos.below(length)
        while (offset(gap + 1).y in level.minBuildHeight until level.maxBuildHeight && level.isEmptyBlock(offset(gap + 1))) gap++
        val length = minOf(15, abs(gap - random.nextInt(gap + 1)))
        if (length < 3) return false
        level.setBlock(pos, exoState("barnarda_c1_icy_subsurface"), 2)
        level.setBlock(offset(1), exoState("barnarda_c1_dripstone_base").setValue(IcicleBlock.HANGING, !up), 2)
        for (i in 2..length) {
            val size = when {
                i < length - 1 -> "large"
                i == length - 1 -> "medium"
                random.nextBoolean() -> "thin"
                else -> "small"
            }
            level.setBlock(offset(i), exoState("barnarda_c1_dripstone_$size").setValue(IcicleBlock.HANGING, !up), 2)
        }
        return true
    }
}
