package host.bisquit.foundation.logistics

import host.bisquit.foundation.rocket.RocketDestination
import net.minecraft.core.BlockPos
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.saveddata.SavedData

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

    override fun save(tag: CompoundTag, registries: HolderLookup.Provider): CompoundTag {
        frequencies.forEach { (frequency, address) ->
            tag.put(frequency.toString(), CompoundTag().apply {
                putLong("Controller", address.controller.asLong())
                address.pad?.let { putLong("Pad", it.asLong()) }
            })
        }
        tag.put("Claims", CompoundTag().apply { claims.forEach { (pos, frequency) -> putInt(pos.asLong().toString(), frequency) } })
        return tag
    }

    companion object {
        /** Counts every change to any level's directory, so controllers recompute validity and destinations only after one. */
        var changes = 0
            private set

        internal val FACTORY = Factory(::ControllerDirectory, { tag, _ ->
            ControllerDirectory().apply {
                tag.allKeys.forEach { key ->
                    val frequency = key.toIntOrNull() ?: return@forEach
                    val address = tag.getCompound(key)
                    frequencies[frequency] = Address(BlockPos.of(address.getLong("Controller")),
                        if (address.contains("Pad")) BlockPos.of(address.getLong("Pad")) else null)
                    putClaim(BlockPos.of(address.getLong("Controller")), frequency)
                }
                val savedClaims = tag.getCompound("Claims")
                savedClaims.allKeys.forEach { key -> key.toLongOrNull()?.let { putClaim(BlockPos.of(it), savedClaims.getInt(key)) } }
            }
        })

        fun of(level: ServerLevel): ControllerDirectory = level.dataStorage.computeIfAbsent(FACTORY, "foundation_launch_controllers")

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
