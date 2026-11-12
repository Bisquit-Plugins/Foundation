package host.bisquit.foundation.energy.wire

import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.energy.receive
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.neoforged.neoforge.capabilities.BlockCapabilityCache
import net.neoforged.neoforge.energy.IEnergyStorage

/**
 * A connected set of wires and the energy receivers around them. Power is shared at the end of the level tick:
 * every receiver gets a share in proportion to what it asks for, storage blocks (anything asking for more than
 * [STORAGE_LEVEL] a tick) are filled last.
 */
class WireNetwork(
    private val level: ServerLevel,
    val wires: Set<BlockPos>,
    val chunks: Set<Long>,
    val tier: WireTier,
    private val edges: List<Edge>,
) {
    class Edge(val pos: BlockPos, val cache: BlockCapabilityCache<IEnergyStorage, *>)

    private class Acceptor(val pos: BlockPos, val storage: IEnergyStorage, var remaining: Int)

    private var tick = Long.MIN_VALUE
    private var pending = 0
    private var producerTier = 1
    private val producers = HashSet<BlockPos>()
    private var demandByPos = emptyMap<BlockPos, Int>()
    private var demand = 0L
    private var busy = false

    /** Offers [amount] FE from a producer at [producer] (skipped as a receiver); returns what the network took. */
    fun receive(amount: Int, simulate: Boolean, producerTier: Int, producer: BlockPos?): Int {
        if (busy || amount <= 0) return 0
        startTick()
        val ownDemand = if (producer in producers) 0 else demandByPos[producer] ?: 0
        val accepted = minOf(amount.toLong(), (demand - ownDemand - pending).coerceAtLeast(0)).toInt()
        if (simulate || accepted <= 0) return accepted
        pending += accepted
        this.producerTier = maxOf(this.producerTier, producerTier)
        if (producer != null && producers.add(producer)) demand -= ownDemand
        return accepted
    }

    fun tickEnd() {
        if (pending <= 0) return
        val targets = findAcceptors().filter { it.pos !in producers }
        busy = true
        val sent = try {
            distribute(targets, pending, minOf(tier.tier, producerTier))
        } finally {
            busy = false
        }
        pending = if (targets.isEmpty()) 0 else pending - sent
    }

    private fun startTick() {
        if (level.gameTime == tick) return
        tick = level.gameTime
        producerTier = 1
        producers.clear()
        demandByPos = findAcceptors().associate { it.pos to it.remaining }
        demand = demandByPos.values.sumOf { it.toLong() }
    }

    private fun findAcceptors(): List<Acceptor> {
        val seen = HashSet<BlockPos>()
        return edges.mapNotNull { edge ->
            if (edge.pos in seen) return@mapNotNull null
            val storage = edge.cache.capability?.takeIf { it.canReceive() } ?: return@mapNotNull null
            val wanted = storage.receiveEnergy(Int.MAX_VALUE, true)
            if (wanted <= 0) return@mapNotNull null
            seen += edge.pos
            Acceptor(edge.pos, storage, wanted)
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
                val taken = acceptor.storage.receive(offer, tier)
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
