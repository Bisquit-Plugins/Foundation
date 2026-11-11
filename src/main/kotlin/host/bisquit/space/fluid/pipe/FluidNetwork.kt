package host.bisquit.space.fluid.pipe

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.level.Level
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction
import java.util.WeakHashMap

/** Pipe shares persist the network buffer between loaded sessions. */
class FluidNetwork private constructor(val pipes: List<FluidPipeBlockEntity>) {
    var valid = true
        private set
    private var lastTick = Long.MIN_VALUE
    private var outputOffset = 0
    val capacity get() = pipes.size * PIPE_CAPACITY
    val contents: FluidStack
        get() {
            val fluid = pipes.firstOrNull { !it.buffer.isEmpty }?.buffer ?: return FluidStack.EMPTY
            return fluid.copyWithAmount(pipes.sumOf { it.buffer.amount })
        }

    fun invalidate() {
        valid = false
    }

    fun fill(resource: FluidStack, action: FluidAction): Int {
        if (resource.isEmpty) return 0
        val stored = contents
        if (!stored.isEmpty && !FluidStack.isSameFluidSameComponents(stored, resource)) return 0
        val accepted = resource.amount.coerceAtMost((capacity - stored.amount).coerceAtLeast(0))
        if (action.execute() && accepted > 0) store(resource.copyWithAmount(stored.amount + accepted))
        return accepted
    }

    private fun store(fluid: FluidStack) {
        val each = fluid.amount / pipes.size
        val remainder = fluid.amount % pipes.size
        pipes.forEachIndexed { index, pipe -> pipe.store(fluid.copyWithAmount(each + if (index < remainder) 1 else 0)) }
    }

    fun remove(pipe: FluidPipeBlockEntity) {
        val remaining = pipes.filter { it !== pipe && !it.isRemoved }
        if (remaining.isNotEmpty()) {
            val fluid = contents
            pipe.store(FluidStack.EMPTY)
            FluidNetwork(remaining).store(fluid)
        }
        invalidate()
    }

    fun tick(level: Level) {
        if (lastTick == level.gameTime || pipes.any { it.lastNetworkTick == level.gameTime }) return
        lastTick = level.gameTime
        pipes.forEach { it.lastNetworkTick = level.gameTime }
        for (pipe in pipes) {
            if (!pipe.pull) continue
            for (side in Direction.entries) {
                val pos = pipe.blockPos.relative(side)
                if (!level.hasChunkAt(pos) || level.getBlockEntity(pos) is FluidPipeBlockEntity) continue
                val source = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side.opposite) ?: continue
                val offered = source.drain(PULL_RATE, FluidAction.SIMULATE)
                val accepted = fill(offered, FluidAction.SIMULATE)
                if (accepted > 0) fill(source.drain(offered.copyWithAmount(accepted), FluidAction.EXECUTE), FluidAction.EXECUTE)
            }
        }
        pending.getOrPut(level, ::linkedSetOf).add(this)
    }

    private fun distribute(level: Level) {
        val fluid = contents
        var transferred = 0
        if (!fluid.isEmpty) {
            val destinations = linkedMapOf<BlockPos, MutableList<IFluidHandler>>()
            pipes.filterNot { it.pull }.forEach { pipe ->
                Direction.entries.forEach { side ->
                    val pos = pipe.blockPos.relative(side)
                    if (level.hasChunkAt(pos) && level.getBlockEntity(pos) !is FluidPipeBlockEntity) {
                        val handler = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side.opposite)
                        if (handler != null && handler.fill(fluid, FluidAction.SIMULATE) > 0) {
                            destinations.getOrPut(pos, ::mutableListOf).add(handler)
                        }
                    }
                }
            }
            val targets = destinations.values.toList()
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
            if (sent > 0) store(fluid.copyWithAmount(fluid.amount - sent))
            transferred = sent
        }
        val remaining = contents
        val visible = if (transferred > 0) fluid else remaining
        pipes.forEach { it.sync(visible, visible.amount.toFloat() / capacity) }
        if (!fluid.isEmpty && remaining.isEmpty) {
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

    companion object {
        private val pending = WeakHashMap<Level, MutableSet<FluidNetwork>>()
        const val PIPE_CAPACITY = 200
        const val PULL_RATE = 100

        fun tickEnd(level: Level) {
            pending.remove(level)?.filter { it.valid }?.forEach { it.distribute(level) }
        }

        fun find(start: FluidPipeBlockEntity): FluidNetwork {
            start.cachedNetwork?.takeIf { it.valid }?.let { return it }
            val level = requireNotNull(start.level)
            val found = linkedSetOf<FluidPipeBlockEntity>()
            val queue = ArrayDeque<FluidPipeBlockEntity>()
            queue.add(start)
            while (queue.isNotEmpty()) {
                val pipe = queue.removeFirst()
                if (pipe in found || pipe.isRemoved) continue
                pipe.cachedNetwork?.invalidate()
                found.add(pipe)
                for (side in Direction.entries) {
                    val pos = pipe.blockPos.relative(side)
                    if (!level.hasChunkAt(pos)) continue
                    val neighbor = level.getBlockEntity(pos) as? FluidPipeBlockEntity ?: continue
                    if (pipe.color.connects(neighbor.color)) queue.add(neighbor)
                }
            }
            return FluidNetwork(found.toList()).also { network ->
                val fluids = mutableListOf<FluidStack>()
                for (pipe in found) {
                    val stored = pipe.buffer
                    if (stored.isEmpty) continue
                    val same = fluids.firstOrNull { FluidStack.isSameFluidSameComponents(it, stored) }
                    if (same != null) same.grow(stored.amount) else fluids.add(stored.copy())
                }
                fluids.maxByOrNull { it.amount }?.let { network.store(it.copyWithAmount(minOf(it.amount, network.capacity))) }
                found.forEach { it.cachedNetwork = network }
            }
        }
    }
}
