package host.bisquit.foundation.world.terrain

import net.minecraft.core.BlockPos
import net.minecraft.util.Mth
import net.minecraft.world.level.levelgen.feature.Feature
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration

/** Ore volumes used by Galacticraft's clumps, World Engine's veins, and the Overworld decorator. */
class OreVeinFeature(private val clump: Boolean = false, private val inclusive: Boolean = false) : Feature<OreConfiguration>(OreConfiguration.CODEC) {
    override fun place(context: FeaturePlaceContext<OreConfiguration>): Boolean {
        val random = context.random()
        val config = context.config()
        val size = config.size
        if (size == 0) return false
        val origin = context.origin()
        val angle = random.nextFloat() * Math.PI.toFloat()
        val dx = Mth.sin(angle) * size / 8f
        val dz = Mth.cos(angle) * size / 8f
        val ax = origin.x + 8f + dx
        val bx = origin.x + 8f - dx
        val az = origin.z + 8f + dz
        val bz = origin.z + 8f - dz
        val ay = origin.y + random.nextInt(3) - 2.0
        val by = origin.y + random.nextInt(3) - 2.0
        val clumpSize = if (clump) (random.nextDouble() * size + 1.0) / 16.0 else 0.0
        val level = context.level()
        var placed = false
        val pos = BlockPos.MutableBlockPos()
        for (step in 0 until size + if (inclusive) 1 else 0) {
            val fraction = step.toFloat() / size
            val x = ax + (bx - ax).toDouble() * fraction
            val y = ay + (by - ay) * fraction
            val z = az + (bz - az).toDouble() * fraction
            val radius = ((Mth.sin(Math.PI.toFloat() * fraction) + 1f) *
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
                        val target = config.targetStates.firstOrNull { it.target.test(state, random) } ?: continue
                        level.setBlock(pos, target.state, 2)
                        placed = true
                    }
                }
            }
        }
        return placed
    }
}
