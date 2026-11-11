package host.bisquit.space.world.terrain

import net.minecraft.core.BlockPos
import net.minecraft.tags.FluidTags
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.levelgen.feature.Feature
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext
import net.minecraft.world.level.levelgen.feature.LakeFeature

/** The old 16 by 8 lake volume, with a half-height fluid fill and a lava-only lining. */
class SurfaceLakeFeature(private val maxY: Int = 255) : Feature<LakeFeature.Configuration>(LakeFeature.Configuration.CODEC) {
    override fun place(context: FeaturePlaceContext<LakeFeature.Configuration>): Boolean {
        val level = context.level()
        val random = context.random()
        if (context.origin().y > maxY) return false
        var origin = context.origin().offset(-8, 0, -8)
        while (origin.y > 5 && level.isEmptyBlock(origin)) origin = origin.below()
        if (origin.y <= 4) return false
        origin = origin.below(4)
        val fluid = context.config().fluid().getState(random, origin)
        val cells = BooleanArray(2048)
        fun index(x: Int, y: Int, z: Int) = (x * 16 + z) * 8 + y
        repeat(random.nextInt(4) + 4) {
            val sx = random.nextDouble() * 6 + 3
            val sy = random.nextDouble() * 4 + 2
            val sz = random.nextDouble() * 6 + 3
            val cx = random.nextDouble() * (14 - sx) + 1 + sx / 2
            val cy = random.nextDouble() * (4 - sy) + 2 + sy / 2
            val cz = random.nextDouble() * (14 - sz) + 1 + sz / 2
            for (x in 1 until 15) for (z in 1 until 15) for (y in 1 until 7) {
                val dx = (x - cx) * 2 / sx
                val dy = (y - cy) * 2 / sy
                val dz = (z - cz) * 2 / sz
                if (dx * dx + dy * dy + dz * dz < 1) cells[index(x, y, z)] = true
            }
        }
        fun boundary(x: Int, y: Int, z: Int) = !cells[index(x, y, z)] && (
            x < 15 && cells[index(x + 1, y, z)] || x > 0 && cells[index(x - 1, y, z)] ||
                z < 15 && cells[index(x, y, z + 1)] || z > 0 && cells[index(x, y, z - 1)] ||
                y < 7 && cells[index(x, y + 1, z)] || y > 0 && cells[index(x, y - 1, z)]
            )
        for (x in 0 until 16) for (z in 0 until 16) for (y in 0 until 8) {
            if (!boundary(x, y, z)) continue
            val state = level.getBlockState(origin.offset(x, y, z))
            if (y >= 4 && !state.fluidState.isEmpty || y < 4 && !state.isSolid && state.block != fluid.block) return false
        }
        for (x in 0 until 16) for (z in 0 until 16) for (y in 0 until 8) {
            if (cells[index(x, y, z)]) level.setBlock(origin.offset(x, y, z), if (y >= 4) Blocks.AIR.defaultBlockState() else fluid, 2)
        }
        if (fluid.fluidState.`is`(FluidTags.LAVA)) {
            for (x in 0 until 16) for (z in 0 until 16) for (y in 0 until 8) {
                if (!boundary(x, y, z) || y >= 4 && random.nextInt(2) == 0) continue
                val pos = origin.offset(x, y, z)
                if (level.getBlockState(pos).isSolid) level.setBlock(pos, context.config().barrier().getState(random, pos), 2)
            }
        }
        return true
    }
}
