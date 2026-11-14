package host.bisquit.foundation.world.terrain

import java.util.concurrent.atomic.AtomicReferenceArray

/**
 * A lock-free cache of immutable values keyed by grid cell, holding at most `2^bits` of them: a cell whose slot is
 * taken evicts the old one. Worldgen threads share it; two threads missing the same cell both [compute] it, which is
 * harmless because [compute] must be a pure function of the cell.
 */
class GridCache<T : Any>(bits: Int, private val compute: (x: Int, z: Int) -> T) {
    private class Entry<T>(val x: Int, val z: Int, val value: T)

    private val mask = (1 shl bits) - 1
    private val entries = AtomicReferenceArray<Entry<T>?>(1 shl bits)

    operator fun get(x: Int, z: Int): T {
        val hash = x * -0x61c88647 + z * 0x27d4eb2f
        val slot = (hash xor (hash ushr 16)) and mask
        entries[slot]?.let { if (it.x == x && it.z == z) return it.value }
        return compute(x, z).also { entries[slot] = Entry(x, z, it) }
    }
}
