package host.bisquit.foundation.world.terrain

import net.minecraft.util.Util
import net.minecraft.world.level.chunk.ChunkAccess
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.levelgen.Heightmap
import java.util.EnumSet
import java.util.concurrent.CompletableFuture
import net.minecraft.world.level.levelgen.NoiseColumn

/**
 * The terrain step of the generators whose worlds span y 0 to 255: runs [fill] on the worldgen background executor with
 * those sections of [chunk] held, then primes the worldgen heightmaps, as vanilla's noise generator does. [fill]
 * writes with `setBlockState(..., false)`, since the sections are already held.
 */
fun fillChunkAsync(chunk: ChunkAccess, fill: () -> Unit): CompletableFuture<ChunkAccess> = CompletableFuture.supplyAsync({
    val sections = (chunk.minY.coerceAtLeast(0)..chunk.maxY.coerceAtMost(255) step 16)
        .map { chunk.getSection(chunk.getSectionIndex(it)) }
    sections.forEach { it.acquire() }
    try {
        fill()
    } finally {
        sections.forEach { it.release() }
    }
    Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG))
    chunk
}, Util.backgroundExecutor().forName("buildTerrain"))

/**
 * A column of [height] blocks from [minY] for height queries, with [block] giving the state at each y: blocks holding
 * a fluid keep their state, as vanilla columns keep fluids, and every other non-air block counts as solid.
 */
fun noiseColumn(minY: Int, height: Int, block: (Int) -> BlockState) = NoiseColumn(minY, height).apply {
    for (y in minY until minY + height) {
        when (val state = columnState(block(y))) {
            NoiseColumn.AIR -> {}
            null -> setSolid(y)
            else -> setFluid(y, state)
        }
    }
}

/** What a [noiseColumn] keeps of [state]: [NoiseColumn.AIR], the state itself if it holds a fluid, or [NoiseColumn.SOLID]. */
fun columnState(state: BlockState): BlockState? = when {
    state.isAir -> NoiseColumn.AIR
    state.fluidState.isEmpty -> NoiseColumn.SOLID
    else -> state
}
