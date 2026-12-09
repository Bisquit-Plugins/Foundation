package host.bisquit.foundation.world.terrain

import net.minecraft.util.Util
import net.minecraft.world.level.chunk.ChunkAccess
import net.minecraft.world.level.levelgen.Heightmap
import java.util.EnumSet
import java.util.concurrent.CompletableFuture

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
