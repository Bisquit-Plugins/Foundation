package host.bisquit.foundation.logistics

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.rocket.RocketDestination
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.saveddata.SavedData
import net.minecraft.world.level.saveddata.SavedDataType
import java.util.Optional
import kotlin.jvm.optionals.getOrNull

/** Per-level frequency ownership and pad addresses survive chunk unloading; lookups never load a chunk. */
class ControllerDirectory : SavedData() {
    data class Address(val controller: BlockPos, val pad: BlockPos?)
    private val frequencies = mutableMapOf<Int, Address>()
    private val claims = mutableMapOf<BlockPos, Int>()
    private val claimants = mutableMapOf<Int, MutableSet<BlockPos>>()

    private fun putClaim(controller: BlockPos, frequency: Int): Boolean {
        val previous = claims.put(controller, frequency)
        if (previous == frequency) return false
        previous?.let { dropClaimant(controller, it) }
        claimants.getOrPut(frequency, ::mutableSetOf) += controller
        return true
    }

    private fun dropClaimant(controller: BlockPos, frequency: Int) {
        val set = claimants[frequency] ?: return
        set -= controller
        if (set.isEmpty()) claimants -= frequency
    }

    fun claim(frequency: Int, controller: BlockPos, pad: BlockPos?): Boolean {
        val address = Address(controller.immutable(), pad?.immutable())
        if (putClaim(address.controller, frequency)) setDirty()
        val previous = frequencies[frequency]
        if (frequency < 0 || previous != null && previous.controller != controller) return false
        if (previous != address) {
            remove(controller)
            putClaim(address.controller, frequency)
            frequencies[frequency] = address
            setDirty()
        }
        return true
    }

    fun remove(controller: BlockPos) {
        claims.remove(controller)?.let { dropClaimant(controller, it); setDirty() }
        if (frequencies.entries.removeIf { it.value.controller == controller }) setDirty()
    }

    fun address(frequency: Int): Address? = frequencies[frequency]

    override fun setDirty() {
        changes++
        super.setDirty()
    }

    /** One saved frequency: who owns it and, for an address, the pad it names. */
    private data class Entry(val frequency: Int, val controller: BlockPos, val pad: Optional<BlockPos> = Optional.empty())

    companion object {
        /** Counts every change to any level's directory, so controllers recompute validity and destinations only after one. */
        var changes = 0
            private set

        private val ENTRY: Codec<Entry> = RecordCodecBuilder.create { i ->
            i.group(
                Codec.INT.fieldOf("frequency").forGetter(Entry::frequency),
                BlockPos.CODEC.fieldOf("controller").forGetter(Entry::controller),
                BlockPos.CODEC.optionalFieldOf("pad").forGetter(Entry::pad),
            ).apply(i, ::Entry)
        }

        internal val CODEC: Codec<ControllerDirectory> = RecordCodecBuilder.create { i ->
            i.group(
                ENTRY.listOf().optionalFieldOf("addresses", listOf()).forGetter { directory ->
                    directory.frequencies.map { (frequency, address) -> Entry(frequency, address.controller, Optional.ofNullable(address.pad)) }
                },
                ENTRY.listOf().optionalFieldOf("claims", listOf()).forGetter { directory ->
                    directory.claims.map { (controller, frequency) -> Entry(frequency, controller) }
                },
            ).apply(i) { addresses, claims ->
                ControllerDirectory().apply {
                    addresses.forEach { frequencies[it.frequency] = Address(it.controller, it.pad.getOrNull()); putClaim(it.controller, it.frequency) }
                    claims.forEach { putClaim(it.controller, it.frequency) }
                }
            }
        }

        internal val TYPE = SavedDataType(Foundation.id("launch_controllers"), ::ControllerDirectory, CODEC)

        fun of(level: ServerLevel): ControllerDirectory = level.dataStorage.computeIfAbsent(TYPE)

        fun valid(level: ServerLevel, frequency: Int, source: BlockPos): Boolean = frequency >= 0 &&
            level.server.allLevels.none { world -> of(world).claimants[frequency]?.any { world !== level || it != source } == true }

        /** Prefer an address in this dimension; an interplanetary frequency must identify one other dimension. */
        fun destination(level: ServerLevel, frequency: Int, source: BlockPos): RocketDestination? {
            val local = of(level).address(frequency)
            if (local != null && local.controller != source) return local.pad?.let { RocketDestination(frequency, level.dimension(), it) }
            return level.server.allLevels.filter { it !== level }.mapNotNull { world ->
                of(world).address(frequency)?.pad?.let { RocketDestination(frequency, world.dimension(), it) }
            }.singleOrNull()
        }
    }
}
