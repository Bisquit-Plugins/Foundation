package host.bisquit.foundation.oxygen

import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.block.state.BlockState

/** Visits matching blocks in loaded sections only. The callback must not retain the mutable position. */
internal fun forEachLoadedBlock(level: ServerLevel, min: BlockPos, max: BlockPos, matches: (BlockState) -> Boolean, visit: (BlockPos) -> Unit) {
    val bottom = maxOf(min.y, level.minBuildHeight)
    val top = minOf(max.y, level.maxBuildHeight - 1)
    if (bottom > top) return
    val pos = BlockPos.MutableBlockPos()
    for (cx in (min.x shr 4)..(max.x shr 4)) for (cz in (min.z shr 4)..(max.z shr 4)) {
        val chunk = level.chunkSource.getChunkNow(cx, cz) ?: continue
        for (sy in (bottom shr 4)..(top shr 4)) {
            val section = chunk.getSection(chunk.getSectionIndex(sy shl 4))
            if (!section.maybeHas { matches(it) }) continue
            for (z in maxOf(min.z, cz shl 4)..minOf(max.z, (cz shl 4) + 15)) {
                for (y in maxOf(bottom, sy shl 4)..minOf(top, (sy shl 4) + 15)) {
                    for (x in maxOf(min.x, cx shl 4)..minOf(max.x, (cx shl 4) + 15)) {
                        if (matches(section.getBlockState(x and 15, y and 15, z and 15))) visit(pos.set(x, y, z))
                    }
                }
            }
        }
    }
}
