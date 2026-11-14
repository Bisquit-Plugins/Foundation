package host.bisquit.foundation.fluid.pipe

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.level.Level
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction
import java.util.WeakHashMap

/**
 * A connected set of pipes holding their fluid as one buffer. Each pipe's saved share is computed from it on demand
 * and written into the pipes when the network is dropped, so a fill touches no pipe. Endpoints are the non-pipe sides
 * found while building; their capability caches follow handlers that appear or vanish there.
 */
class FluidNetwork private constructor(val pipes: List<FluidPipeBlockEntity>, endpoints: List<Endpoint>) {
    private class Endpoint(val pipe: FluidPipeBlockEntity, val side: Direction) {
        val pos: BlockPos = pipe.blockPos.relative(side)
        val handler get() = pipe.neighborFluid(side)
    }

    var valid = true
        private set
    private var lastTick = Long.MIN_VALUE
    private var outputOffset = 0
    private var stored = FluidStack.EMPTY
    private var unsaved = false
    private val sources = endpoints.filter { it.pipe.pull }
    private val outputs = endpoints.filterNot { it.pipe.pull }.groupBy { it.pos }.values.toList()
    private val chunkPipes = pipes.distinctBy { ChunkPos.asLong(it.blockPos) }
    val capacity = pipes.size * PIPE_CAPACITY
    val contents: FluidStack get() = stored.copy()

    internal fun shareOf(pipe: FluidPipeBlockEntity) = share(stored, pipe.networkIndex, pipes.size)

    fun invalidate() {
        if (!valid) return
        valid = false
        pipes.forEachIndexed { index, pipe ->
            pipe.store(share(stored, index, pipes.size), mark = false)
            if (pipe.cachedNetwork === this) pipe.cachedNetwork = null
        }
        if (unsaved) markChunks()
    }

    fun fill(resource: FluidStack, action: FluidAction): Int {
        if (resource.isEmpty) return 0
        if (!stored.isEmpty && !FluidStack.isSameFluidSameComponents(stored, resource)) return 0
        val accepted = resource.amount.coerceAtMost((capacity - stored.amount).coerceAtLeast(0))
        if (action.execute() && accepted > 0) {
            stored = resource.copyWithAmount(stored.amount + accepted)
            unsaved = true
        }
        return accepted
    }

    fun remove(pipe: FluidPipeBlockEntity) {
        val remaining = pipes.filter { it !== pipe && !it.isRemoved }
        if (remaining.isEmpty()) return invalidate()
        valid = false
        pipe.store(FluidStack.EMPTY)
        remaining.forEachIndexed { index, it -> it.store(share(stored, index, remaining.size)) }
        pipes.forEach { if (it.cachedNetwork === this) it.cachedNetwork = null }
    }

    fun tick(level: Level) {
        if (lastTick == level.gameTime || pipes.any { it.lastNetworkTick == level.gameTime }) return
        lastTick = level.gameTime
        pipes.forEach { it.lastNetworkTick = level.gameTime }
        for (endpoint in sources) {
            val source = endpoint.handler ?: continue
            val offered = source.drain(PULL_RATE, FluidAction.SIMULATE)
            val accepted = fill(offered, FluidAction.SIMULATE)
            if (accepted > 0) fill(source.drain(offered.copyWithAmount(accepted), FluidAction.EXECUTE), FluidAction.EXECUTE)
        }
        pending.getOrPut(level, ::linkedSetOf).add(this)
    }

    private fun distribute(level: Level) {
        val fluid = stored
        var transferred = 0
        if (!fluid.isEmpty) {
            val targets = outputs.mapNotNull { group ->
                group.mapNotNull { endpoint -> endpoint.handler?.takeIf { it.fill(fluid, FluidAction.SIMULATE) > 0 } }.ifEmpty { null }
            }
            var sent = 0
            for (index in targets.indices) {
                val share = fluid.amount / targets.size + if (index < fluid.amount % targets.size) 1 else 0
                for (handler in targets[(index + outputOffset) % targets.size]) {
                    val used = handler.fill(fluid.copyWithAmount(share), FluidAction.EXECUTE)
                    if (used > 0) {
                        sent += used
                        break
                    }
                }
            }
            outputOffset = if (targets.isEmpty()) 0 else (outputOffset + 1) % targets.size
            if (sent > 0) {
                stored = if (sent >= fluid.amount) FluidStack.EMPTY else fluid.copyWithAmount(fluid.amount - sent)
                unsaved = true
            }
            transferred = sent
        }
        if (unsaved) {
            unsaved = false
            markChunks()
        }
        val visible = if (transferred > 0) fluid else stored
        pipes.forEach { it.sync(visible, visible.amount.toFloat() / capacity) }
        if (!fluid.isEmpty && stored.isEmpty) {
            pipes.forEach { pipe ->
                Direction.entries.forEach { side ->
                    val pos = pipe.blockPos.relative(side)
                    if (level.hasChunkAt(pos)) {
                        val neighbor = level.getBlockEntity(pos) as? FluidPipeBlockEntity
                        if (neighbor != null && neighbor.cachedNetwork !== this && pipe.color.connects(neighbor.color)) {
                            neighbor.cachedNetwork?.invalidate()
                            invalidate()
                        }
                    }
                }
            }
        }
    }

    private fun markChunks() = chunkPipes.forEach { pipe -> pipe.level?.blockEntityChanged(pipe.blockPos) }

    companion object {
        private val pending = WeakHashMap<Level, MutableSet<FluidNetwork>>()
        const val PIPE_CAPACITY = 200
        const val PULL_RATE = 100

        private fun share(fluid: FluidStack, index: Int, count: Int) =
            fluid.copyWithAmount(fluid.amount / count + if (index < fluid.amount % count) 1 else 0)

        fun tickEnd(level: Level) {
            pending.remove(level)?.filter { it.valid }?.forEach { it.distribute(level) }
        }

        fun clear(level: Level) { pending.remove(level)?.forEach { it.invalidate() } }

        fun find(start: FluidPipeBlockEntity): FluidNetwork {
            start.cachedNetwork?.takeIf { it.valid }?.let { return it }
            val level = requireNotNull(start.level)
            val found = linkedSetOf<FluidPipeBlockEntity>()
            val endpoints = mutableListOf<Endpoint>()
            val queue = ArrayDeque<FluidPipeBlockEntity>()
            queue.add(start)
            while (queue.isNotEmpty()) {
                val pipe = queue.removeFirst()
                if (pipe in found || pipe.isRemoved) continue
                pipe.cachedNetwork?.invalidate()
                found.add(pipe)
                for (side in Direction.entries) {
                    val pos = pipe.blockPos.relative(side)
                    val neighbor = if (level.hasChunkAt(pos)) level.getBlockEntity(pos) else null
                    if (neighbor !is FluidPipeBlockEntity) endpoints += Endpoint(pipe, side)
                    else if (pipe.color.connects(neighbor.color)) queue.add(neighbor)
                }
            }
            return FluidNetwork(found.toList(), endpoints).also { network ->
                val fluids = mutableListOf<FluidStack>()
                for (pipe in found) {
                    val stored = pipe.buffer
                    if (stored.isEmpty) continue
                    val same = fluids.firstOrNull { FluidStack.isSameFluidSameComponents(it, stored) }
                    if (same != null) same.grow(stored.amount) else fluids.add(stored.copy())
                }
                fluids.maxByOrNull { it.amount }?.let { network.stored = it.copyWithAmount(minOf(it.amount, network.capacity)) }
                network.pipes.forEachIndexed { index, pipe ->
                    pipe.cachedNetwork = network
                    pipe.networkIndex = index
                }
            }
        }
    }
}
