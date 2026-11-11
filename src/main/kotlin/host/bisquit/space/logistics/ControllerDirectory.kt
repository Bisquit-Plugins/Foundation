package host.bisquit.space.logistics

import host.bisquit.space.rocket.RocketDestination
import net.minecraft.core.BlockPos
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.saveddata.SavedData

/** Per-level frequency ownership and pad addresses survive chunk unloading; lookups never load a chunk. */
class ControllerDirectory : SavedData() {
    data class Address(val controller: BlockPos, val pad: BlockPos?)
    private val frequencies = mutableMapOf<Int, Address>()

    fun claim(frequency: Int, controller: BlockPos, pad: BlockPos?): Boolean {
        val address = Address(controller.immutable(), pad?.immutable())
        val previous = frequencies[frequency]
        if (frequency < 0 || previous != null && previous.controller != controller) return false
        if (previous != address) {
            remove(controller)
            frequencies[frequency] = address
            setDirty()
        }
        return true
    }

    fun remove(controller: BlockPos) {
        if (frequencies.entries.removeIf { it.value.controller == controller }) setDirty()
    }

    fun address(frequency: Int): Address? = frequencies[frequency]

    override fun save(tag: CompoundTag, registries: HolderLookup.Provider): CompoundTag {
        frequencies.forEach { (frequency, address) ->
            tag.put(frequency.toString(), CompoundTag().apply {
                putLong("Controller", address.controller.asLong())
                address.pad?.let { putLong("Pad", it.asLong()) }
            })
        }
        return tag
    }

    companion object {
        private val FACTORY = Factory(::ControllerDirectory, { tag, _ ->
            ControllerDirectory().apply {
                tag.allKeys.forEach { key ->
                    val frequency = key.toIntOrNull() ?: return@forEach
                    val address = tag.getCompound(key)
                    frequencies[frequency] = Address(BlockPos.of(address.getLong("Controller")),
                        if (address.contains("Pad")) BlockPos.of(address.getLong("Pad")) else null)
                }
            }
        })

        fun of(level: ServerLevel): ControllerDirectory = level.dataStorage.computeIfAbsent(FACTORY, "bisquitspace_launch_controllers")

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
