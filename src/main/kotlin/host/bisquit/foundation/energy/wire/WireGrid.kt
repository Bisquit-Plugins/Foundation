package host.bisquit.foundation.energy.wire

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.level.LevelAccessor
import net.neoforged.neoforge.capabilities.BlockCapabilityCache
import net.neoforged.neoforge.capabilities.Capabilities
import java.util.WeakHashMap

/**
 * The wire networks of one level. A network is found by flood fill the first time one of its wires is used and kept
 * until a wire in or next to it changes, or a chunk it reaches loads or unloads; then it is dropped and the next use
 * rebuilds it. That is how placing a wire merges networks and breaking one splits them.
 */
class WireGrid private constructor(private val level: ServerLevel) {
    private val networks = HashMap<BlockPos, WireNetwork>()
    private var active: Set<WireNetwork>? = null
    private val byChunk = HashMap<Long, MutableSet<WireNetwork>>()

    fun networkAt(pos: BlockPos): WireNetwork? = networks[pos] ?: build(pos)

    private fun tickEnd() = (active ?: networks.values.toSet().also { active = it }).forEach { it.tickEnd() }

    /** A wire at [pos] was placed, removed or switched. */
    fun changed(pos: BlockPos) {
        drop(networks[pos])
        Direction.entries.forEach { drop(networks[pos.relative(it)]) }
    }

    private fun chunkChanged(chunk: Long) {
        byChunk[chunk]?.toList()?.forEach(::drop)
    }

    private fun drop(network: WireNetwork?) {
        network ?: return
        active = null
        network.wires.forEach { networks.remove(it, network) }
        network.chunks.forEach { chunk ->
            byChunk[chunk]?.let { if (it.remove(network) && it.isEmpty()) byChunk.remove(chunk) }
        }
    }

    private fun build(start: BlockPos): WireNetwork? {
        if (!level.isLoaded(start) || !WireBlock.conducts(level.getBlockState(start))) return null
        val wires = hashSetOf(start.immutable())
        val queue = ArrayDeque(wires)
        val chunks = HashSet<Long>()
        val edges = mutableListOf<WireNetwork.Edge>()
        var tier = WireTier.entries.last()
        while (queue.isNotEmpty()) {
            val pos = queue.removeFirst()
            chunks += ChunkPos.asLong(pos)
            (level.getBlockState(pos).block as? WireBlock)?.let { tier = minOf(tier, it.tier) }
            for (side in Direction.entries) {
                val next = pos.relative(side)
                when {
                    next in wires -> {}
                    !level.isLoaded(next) -> chunks += ChunkPos.asLong(next)
                    WireBlock.conducts(level.getBlockState(next)) -> {
                        wires += next
                        queue += next
                    }
                    else -> edges += WireNetwork.Edge(next, BlockCapabilityCache.create(Capabilities.EnergyStorage.BLOCK, level, next, side.opposite))
                }
            }
        }
        val network = WireNetwork(level, wires, chunks, tier, edges)
        active = null
        wires.forEach { networks[it] = network }
        chunks.forEach { byChunk.getOrPut(it, ::HashSet) += network }
        return network
    }

    companion object {
        private val grids = WeakHashMap<ServerLevel, WireGrid>()

        fun of(level: ServerLevel): WireGrid = grids.getOrPut(level) { WireGrid(level) }

        fun tickEnd(level: LevelAccessor) {
            if (level is ServerLevel) grids[level]?.tickEnd()
        }

        fun onChunk(level: LevelAccessor, chunk: ChunkPos) {
            if (level !is ServerLevel) return
            val pos = chunk.toLong()
            level.server.execute { grids[level]?.chunkChanged(pos) }
        }

        fun onUnload(level: LevelAccessor) {
            if (level is ServerLevel) grids.remove(level)
        }
    }
}
