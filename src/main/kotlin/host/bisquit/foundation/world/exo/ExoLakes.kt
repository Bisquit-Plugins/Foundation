package host.bisquit.foundation.world.exo

import net.minecraft.core.BlockPos
import net.minecraft.util.RandomSource
import net.minecraft.world.level.WorldGenLevel
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.levelgen.Heightmap

/** WE_LakesGen, including its ellipsoid order, per-column freezing, and partially written failed lakes. */
internal fun lake(level: WorldGenLevel, random: RandomSource, origin: BlockPos, fluid: BlockState, rarity: Int, maxY: Int = 255,
    underground: Boolean = false): Boolean {
    if (random.nextInt(rarity) != 0) return false
    val center = origin.offset(8, 0, 8)
    var y = if (underground) random.nextInt(maxY + 1) else level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, center.x, center.z)
    if (y !in 0..maxY) return false
    while (y > 5 && level.isEmptyBlock(BlockPos(origin.x, y, origin.z))) y--
    if (y <= 4) return false
    y -= 4
    val cells = BooleanArray(2048)
    var w = 0
    while (w < random.nextInt(4) + 4) {
        val sx = random.nextDouble() * 6 + 3
        val sy = random.nextDouble() * 4 + 2
        val sz = random.nextDouble() * 6 + 3
        val cx = random.nextDouble() * (14 - sx) + 1 + sx / 2
        val cy = random.nextDouble() * (4 - sy) + 2 + sy / 2
        val cz = random.nextDouble() * (14 - sz) + 1 + sz / 2
        for (x in 1 until 15) for (z in 1 until 15) for (dy in 1 until 7) {
            val dx = (x - cx) * 2 / sx
            val ny = (dy - cy) * 2 / sy
            val dz = (z - cz) * 2 / sz
            if (dx * dx + ny * ny + dz * dz < 1) cells[(x * 16 + z) * 8 + dy] = true
        }
        w++
    }
    val pos = BlockPos.MutableBlockPos()
    for (x in 0 until 16) for (z in 0 until 16) {
        for (dy in 0 until 8) {
            val index = (x * 16 + z) * 8 + dy
            pos.set(origin.x + x, y + dy, origin.z + z)
            val boundary = !cells[index] && (
                x < 15 && cells[index + 128] || x > 0 && cells[index - 128] ||
                    z < 15 && cells[index + 8] || z > 0 && cells[index - 8] ||
                    dy < 7 && cells[index + 1] || dy > 0 && cells[index - 1]
                )
            if (boundary) {
                val block = level.getBlockState(pos)
                if (dy >= 4 && !block.fluidState.isEmpty) return false
                if (dy < 4 && !block.isSolid && block != fluid) return false
            }
            if (cells[index]) level.setBlock(pos, if (dy >= 4) Blocks.AIR.defaultBlockState() else fluid, 3)
        }
        if (y + 4 >= 111 + random.nextInt(3)) level.setBlock(pos.set(origin.x + x, y + 4, origin.z + z), Blocks.ICE.defaultBlockState(), 3)
    }
    return true
}

/** A spherical, stone-lined oil reservoir. */
internal fun oilPool(level: WorldGenLevel, random: RandomSource, origin: BlockPos): Boolean {
    if (origin.y <= 4) return false
    val radius = 5 + random.nextInt(4)
    val radiusSq = radius * radius
    val shell = exoState("proxima_b_stone")
    val oil = exoState("oil")
    for (x in -radius..radius) for (y in -radius..radius) for (z in -radius..radius) {
        val distance = x * x + y * y + z * z
        if (distance <= radiusSq) {
            val block = if (distance >= radiusSq - 16) shell else if (y <= 0) oil else Blocks.AIR.defaultBlockState()
            level.setBlock(origin.offset(x, y, z), block, if (distance == radiusSq) 3 else 2)
        }
    }
    return true
}

/** A five-block-thick replacement disc. */
internal fun circle(level: WorldGenLevel, random: RandomSource, origin: BlockPos, block: BlockState, replace: BlockState, radius: Int) {
    val r = random.nextInt(radius - 2) + 2
    val pos = BlockPos.MutableBlockPos()
    for (x in -r..r) for (z in -r..r) if (x * x + z * z <= r * r) for (y in -2..2) {
        if (level.getBlockState(pos.setWithOffset(origin, x, y, z)) == replace) level.setBlock(pos, block, 2)
    }
}
