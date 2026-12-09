package host.bisquit.foundation.energy.wire

import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.energy.insert
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.neoforged.neoforge.capabilities.BlockCapabilityCache
import net.neoforged.neoforge.transfer.energy.EnergyHandler
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal
import net.neoforged.neoforge.transfer.transaction.Transaction
import net.neoforged.neoforge.transfer.transaction.TransactionContext

/**
 * A connected set of wires and the energy receivers around them. A producer's offer is handed straight to the
 * receivers, so it is debited only what they took: every receiver gets a share in proportion to what it asks for,
 * storage blocks (anything asking for more than [STORAGE_LEVEL] a tick) are filled last. Producers are never fed in
 * the tick they produce. What each receiver still wants this tick is part of the transaction, so an offer that is
 * rolled back leaves the network as it was.
 */
class WireNetwork(
    private val level: ServerLevel,
    val wires: Set<BlockPos>,
    val chunks: Set<Long>,
    val tier: WireTier,
    private val edges: List<Edge>,
) {
    class Edge(val pos: BlockPos, val cache: BlockCapabilityCache<EnergyHandler, Direction?>)

    private class Acceptor(val pos: BlockPos, val cache: BlockCapabilityCache<EnergyHandler, Direction?>, var remaining: Int)

    private class State(val remaining: IntArray, val producers: Set<BlockPos>)

    private var tick = Long.MIN_VALUE
    private val producers = HashSet<BlockPos>()
    private var acceptors = emptyList<Acceptor>()
    private var busy = false

    private val journal = object : SnapshotJournal<State>() {
        override fun createSnapshot() = State(IntArray(acceptors.size) { acceptors[it].remaining }, producers.toSet())

        override fun revertToSnapshot(snapshot: State) {
            acceptors.forEachIndexed { index, acceptor -> snapshot.remaining.getOrNull(index)?.let { acceptor.remaining = it } }
            producers.clear()
            producers += snapshot.producers
        }
    }

    /** Offers [amount] FE from a producer at [producer]; returns what the receivers took. */
    fun receive(amount: Int, producerTier: Int, producer: BlockPos?, transaction: TransactionContext): Int {
        if (busy || amount <= 0) return 0
        startTick(transaction)
        journal.updateSnapshots(transaction)
        if (producer != null) producers += producer
        val targets = acceptors.filter { it.remaining > 0 && it.pos != producer && it.pos !in producers }
        busy = true
        return try {
            distribute(targets, amount, minOf(tier.tier, producerTier), transaction)
        } finally {
            busy = false
        }
    }

    private fun startTick(transaction: TransactionContext) {
        if (level.gameTime == tick) return
        tick = level.gameTime
        producers.clear()
        acceptors = findAcceptors(transaction)
    }

    private fun findAcceptors(transaction: TransactionContext): List<Acceptor> {
        val seen = HashSet<BlockPos>()
        return edges.mapNotNull { edge ->
            if (edge.pos in seen) return@mapNotNull null
            val storage = edge.cache.capability ?: return@mapNotNull null
            val wanted = Transaction.open(transaction).use { storage.insert(Int.MAX_VALUE, it) }
            if (wanted <= 0) return@mapNotNull null
            seen += edge.pos
            Acceptor(edge.pos, edge.cache, wanted)
        }
    }

    private fun distribute(targets: List<Acceptor>, energy: Int, tier: Int, transaction: TransactionContext): Int {
        var left = energy
        left -= share(targets, left, tier, transaction) { minOf(it.remaining, STORAGE_LEVEL) }
        if (left > 0) left -= share(targets, left, tier, transaction) { it.remaining }
        return energy - left
    }

    /** Hands out [energy] in proportion to [wants]; returns what the receivers took. */
    private fun share(targets: List<Acceptor>, energy: Int, tier: Int, transaction: TransactionContext, wants: (Acceptor) -> Int): Int {
        var wantLeft = targets.sumOf { wants(it).toLong() }
        var left = energy.toLong()
        for (acceptor in targets) {
            val want = wants(acceptor).toLong()
            if (want > 0 && left > 0) {
                val offer = minOf(want, (left * want + wantLeft - 1) / wantLeft).toInt()
                val taken = acceptor.cache.capability?.insert(offer, tier, transaction) ?: 0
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
