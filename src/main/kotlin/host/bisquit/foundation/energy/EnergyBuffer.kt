package host.bisquit.foundation.energy

import net.neoforged.neoforge.transfer.TransferPreconditions
import net.neoforged.neoforge.transfer.energy.EnergyHandler
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal
import net.neoforged.neoforge.transfer.transaction.TransactionContext

/**
 * The energy store of a block entity. Extraction is limited to [maxExtract] per tick in total (call [startTick] once
 * a tick); consuming machines also use [maxExtract] as their draw per tick. The buffer itself is the
 * unrestricted view; machines expose [input] and [output] on their sides. Changing [maxExtract] refreshes the
 * output allowance and sets the receive rate to 2.5 times the draw.
 *
 * The owner changes [stored] directly; everyone else goes through [insert] and [extract] in a transaction.
 */
class EnergyBuffer(val capacity: Int, maxExtract: Int, var maxReceive: Int = maxExtract * 5 / 2) : EnergyHandler, TieredEnergy {
    internal var changed: () -> Unit = {}
    var maxExtract = maxExtract
        set(value) {
            field = value.coerceAtLeast(0)
            extractLeft = field
            maxReceive = field * 5 / 2
        }

    private var energy = 0
    var stored
        get() = energy
        set(value) {
            val next = value.coerceIn(0, capacity)
            if (energy == next) return
            energy = next
            changed()
        }

    var poweredByTier = 1
        internal set

    private var extractLeft = maxExtract

    val space get() = capacity - energy

    fun startTick() {
        extractLeft = maxExtract
    }

    private data class Snapshot(val energy: Int, val extractLeft: Int, val tier: Int)

    private val journal = object : SnapshotJournal<Snapshot>() {
        override fun createSnapshot() = Snapshot(energy, extractLeft, poweredByTier)

        override fun revertToSnapshot(snapshot: Snapshot) {
            energy = snapshot.energy
            extractLeft = snapshot.extractLeft
            poweredByTier = snapshot.tier
        }

        override fun onRootCommit(originalState: Snapshot) {
            if (energy != originalState.energy) changed()
        }
    }

    override fun insertTiered(amount: Int, tier: Int, transaction: TransactionContext): Int {
        TransferPreconditions.checkNonNegative(amount)
        val received = minOf(space, maxReceive, amount)
        if (received <= 0) return 0
        journal.updateSnapshots(transaction)
        energy += received
        poweredByTier = tier.coerceIn(1, 6)
        return received
    }

    override fun insert(amount: Int, transaction: TransactionContext) = insertTiered(amount, 1, transaction)

    override fun extract(amount: Int, transaction: TransactionContext): Int {
        TransferPreconditions.checkNonNegative(amount)
        val extracted = minOf(energy, extractLeft, amount)
        if (extracted <= 0) return 0
        journal.updateSnapshots(transaction)
        energy -= extracted
        extractLeft -= extracted
        return extracted
    }

    override fun getAmountAsLong() = energy.toLong()
    override fun getCapacityAsLong() = capacity.toLong()

    /** Receive-only view, for a machine's power input side. */
    val input: EnergyHandler = object : EnergyHandler by this, TieredEnergy by this {
        override fun extract(amount: Int, transaction: TransactionContext) = 0
    }

    /** Extract-only view, for a machine's power output side. */
    val output: EnergyHandler = object : EnergyHandler by this {
        override fun insert(amount: Int, transaction: TransactionContext) = 0
    }
}
