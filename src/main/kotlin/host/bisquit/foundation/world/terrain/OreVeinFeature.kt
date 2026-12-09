package host.bisquit.foundation.world.terrain

import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.BlockPos
import net.minecraft.util.Mth
import net.minecraft.util.RandomSource
import net.minecraft.world.level.WorldGenLevel
import net.minecraft.world.level.chunk.ChunkGenerator
import net.minecraft.world.level.levelgen.feature.BlockReplacement
import net.minecraft.world.level.levelgen.feature.Feature

/**
 * Ore volumes used by Galacticraft's clumps, World Engine's veins, and the Overworld decorator, read like vanilla's
 * `minecraft:ore`. [Shape] is fixed by the feature type: `foundation:clump_ore`, `vein_ore` or `overworld_ore`.
 */
class OreVeinFeature(val targets: List<BlockReplacement>, val size: Int, val discardChanceOnAirExposure: Float, private val shape: Shape) : Feature {
    enum class Shape(val clump: Boolean, val inclusive: Boolean) {
        CLUMP(clump = true, inclusive = false),
        VEIN(clump = false, inclusive = false),
        OVERWORLD(clump = false, inclusive = true);

        val codec: MapCodec<OreVeinFeature> = RecordCodecBuilder.mapCodec { i ->
            i.group(
                BlockReplacement.CODEC.listOf().fieldOf("targets").forGetter(OreVeinFeature::targets),
                Codec.intRange(0, 64).fieldOf("size").forGetter(OreVeinFeature::size),
                Codec.floatRange(0f, 1f).fieldOf("discard_chance_on_air_exposure").forGetter(OreVeinFeature::discardChanceOnAirExposure),
            ).apply(i) { targets, size, discard -> OreVeinFeature(targets, size, discard, this) }
        }
    }

    override fun codec() = shape.codec

    override fun place(level: WorldGenLevel, chunkGenerator: ChunkGenerator, random: RandomSource, origin: BlockPos): Boolean {
        val clump = shape.clump
        val inclusive = shape.inclusive
        if (size == 0) return false
        val angle = random.nextFloat() * Math.PI.toFloat()
        val dx = LegacyMath.sin(angle) * size / 8f
        val dz = LegacyMath.cos(angle) * size / 8f
        val ax = origin.x + 8f + dx
        val bx = origin.x + 8f - dx
        val az = origin.z + 8f + dz
        val bz = origin.z + 8f - dz
        val ay = origin.y + random.nextInt(3) - 2.0
        val by = origin.y + random.nextInt(3) - 2.0
        val clumpSize = if (clump) (random.nextDouble() * size + 1.0) / 16.0 else 0.0
        var placed = false
        val pos = BlockPos.MutableBlockPos()
        for (step in 0 until size + if (inclusive) 1 else 0) {
            val fraction = step.toFloat() / size
            val x = ax + (bx - ax).toDouble() * fraction
            val y = ay + (by - ay) * fraction
            val z = az + (bz - az).toDouble() * fraction
            val radius = ((LegacyMath.sin(Math.PI.toFloat() * fraction) + 1f) *
                (if (clump) clumpSize else random.nextDouble() * size / 16.0) + 1.0) / 2.0
            for (px in Mth.floor(x - radius)..Mth.floor(x + radius)) {
                val fx = (px + 0.5 - x) / radius
                if (fx * fx >= 1) continue
                for (py in Mth.floor(y - radius)..Mth.floor(y + radius)) {
                    val fy = (py + 0.5 - y) / radius
                    if (fx * fx + fy * fy >= 1 || level.isOutsideBuildHeight(py)) continue
                    for (pz in Mth.floor(z - radius)..Mth.floor(z + radius)) {
                        val fz = (pz + 0.5 - z) / radius
                        if (fx * fx + fy * fy + fz * fz >= 1) continue
                        pos.set(px, py, pz)
                        if (!level.ensureCanWrite(pos)) continue
                        val state = level.getBlockState(pos)
                        val target = targets.firstOrNull { it.target().test(state, pos, random) } ?: continue
                        level.setBlock(pos, target.state(), 2)
                        placed = true
                    }
                }
            }
        }
        return placed
    }
}
