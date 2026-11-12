package host.bisquit.foundation.energy

import net.neoforged.neoforge.energy.IEnergyStorage

/**
 * The energy store of a block entity. Extraction is limited to [maxExtract] per tick in total (call [startTick] once
 * a tick); consuming machines also use [maxExtract] as their draw per tick. The buffer itself is the
 * unrestricted view; machines expose [input] and [output] on their sides. Changing [maxExtract] refreshes the
 * output allowance and sets the receive rate to 2.5 times the draw.
 */
class EnergyBuffer(val capacity: Int, maxExtract: Int, var maxReceive: Int = maxExtract * 5 / 2) : IEnergyStorage, TieredEnergy {
    internal var changed: () -> Unit = {}
    var maxExtract = maxExtract
        set(value) {
            field = value.coerceAtLeast(0)
            extractLeft = field
            maxReceive = field * 5 / 2
        }

    var stored = 0
        set(value) {
            val next = value.coerceIn(0, capacity)
            if (field == next) return
            field = next
            changed()
        }

    var poweredByTier = 1
        internal set

    private var extractLeft = maxExtract

    val space get() = capacity - stored

    fun startTick() {
        extractLeft = maxExtract
    }

    override fun receiveTiered(amount: Int, simulate: Boolean, tier: Int): Int {
        val received = minOf(space, maxReceive, amount).coerceAtLeast(0)
        if (!simulate && received > 0) {
            stored += received
            poweredByTier = tier.coerceIn(1, 6)
        }
        return received
    }

    override fun receiveEnergy(toReceive: Int, simulate: Boolean) = receiveTiered(toReceive, simulate, 1)

    override fun extractEnergy(toExtract: Int, simulate: Boolean): Int {
        val extracted = minOf(stored, extractLeft, toExtract).coerceAtLeast(0)
        if (!simulate) {
            stored -= extracted
            extractLeft -= extracted
        }
        return extracted
    }

    override fun getEnergyStored() = stored
    override fun getMaxEnergyStored() = capacity
    override fun canExtract() = maxExtract > 0
    override fun canReceive() = maxReceive > 0

    /** Receive-only view, for a machine's power input side. */
    val input: IEnergyStorage = object : IEnergyStorage by this@EnergyBuffer, TieredEnergy by this@EnergyBuffer {
        override fun extractEnergy(toExtract: Int, simulate: Boolean) = 0
        override fun canExtract() = false
    }

    /** Extract-only view, for a machine's power output side. */
    val output: IEnergyStorage = object : IEnergyStorage by this@EnergyBuffer {
        override fun receiveEnergy(toReceive: Int, simulate: Boolean) = 0
        override fun canReceive() = false
    }
}
