package host.bisquit.foundation.energy.wire

import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.energy.receive
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.neoforged.neoforge.capabilities.BlockCapabilityCache
import net.neoforged.neoforge.energy.IEnergyStorage

/**
 * A connected set of wires and the energy receivers around them. A producer's offer is handed straight to the
 * receivers, so it is debited only what they took: every receiver gets a share in proportion to what it asks for,
 * storage blocks (anything asking for more than [STORAGE_LEVEL] a tick) are filled last. Producers are never fed in
 * the tick they produce.
 */
class WireNetwork(
    private val level: ServerLevel,
    val wires: Set<BlockPos>,
    val chunks: Set<Long>,
    val tier: WireTier,
    private val edges: List<Edge>,
) {
    class Edge(val pos: BlockPos, val cache: BlockCapabilityCache<IEnergyStorage, *>)

    private class Acceptor(val pos: BlockPos, val cache: BlockCapabilityCache<IEnergyStorage, *>, var remaining: Int)

    private var tick = Long.MIN_VALUE
    private val producers = HashSet<BlockPos>()
    private var acceptors = emptyList<Acceptor>()
    private var busy = false

    /** Offers [amount] FE from a producer at [producer]; returns what the receivers took. */
    fun receive(amount: Int, simulate: Boolean, producerTier: Int, producer: BlockPos?): Int {
        if (busy || amount <= 0) return 0
        startTick()
        if (producer != null && !simulate) producers += producer
        val targets = acceptors.filter { it.remaining > 0 && it.pos != producer && it.pos !in producers }
        if (simulate) return minOf(amount.toLong(), targets.sumOf { it.remaining.toLong() }).toInt()
        busy = true
        return try {
            distribute(targets, amount, minOf(tier.tier, producerTier))
        } finally {
            busy = false
        }
    }

    private fun startTick() {
        if (level.gameTime == tick) return
        tick = level.gameTime
        producers.clear()
        acceptors = findAcceptors()
    }

    private fun findAcceptors(): List<Acceptor> {
        val seen = HashSet<BlockPos>()
        return edges.mapNotNull { edge ->
            if (edge.pos in seen) return@mapNotNull null
            val storage = edge.cache.capability?.takeIf { it.canReceive() } ?: return@mapNotNull null
            val wanted = storage.receiveEnergy(Int.MAX_VALUE, true)
            if (wanted <= 0) return@mapNotNull null
            seen += edge.pos
            Acceptor(edge.pos, edge.cache, wanted)
        }
    }

    private fun distribute(targets: List<Acceptor>, energy: Int, tier: Int): Int {
        var left = energy
        left -= share(targets, left, tier) { minOf(it.remaining, STORAGE_LEVEL) }
        if (left > 0) left -= share(targets, left, tier) { it.remaining }
        return energy - left
    }

    /** Hands out [energy] in proportion to [wants]; returns what the receivers took. */
    private fun share(targets: List<Acceptor>, energy: Int, tier: Int, wants: (Acceptor) -> Int): Int {
        var wantLeft = targets.sumOf { wants(it).toLong() }
        var left = energy.toLong()
        for (acceptor in targets) {
            val want = wants(acceptor).toLong()
            if (want > 0 && left > 0) {
                val offer = minOf(want, (left * want + wantLeft - 1) / wantLeft).toInt()
                val taken = acceptor.cache.capability?.receive(offer, tier) ?: 0
                acceptor.remaining -= taken
                left -= taken
            }
            wantLeft -= want
        }
        return (energy - left).toInt()
    }

    companion object {
        val STORAGE_LEVEL = gj(200)
    }
}
