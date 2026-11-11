package host.bisquit.space.beam

import net.minecraft.core.BlockPos
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.Tag
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.saveddata.SavedData

/** Per-dimension address book. Looking up an address never requests a chunk. */
class TelepadAddresses : SavedData() {
    data class Entry(val pos: BlockPos, val enabled: Boolean)
    private val addresses = mutableMapOf<Int, Entry>()

    operator fun get(address: Int) = addresses[address]

    fun claim(address: Int, pos: BlockPos, enabled: Boolean): Boolean {
        if (address < 0 || addresses[address]?.pos?.let { it != pos } == true) return false
        val entry = Entry(pos.immutable(), enabled)
        if (addresses.put(address, entry) != entry) setDirty()
        return true
    }

    fun remove(address: Int, pos: BlockPos) {
        if (addresses[address]?.pos == pos) {
            addresses.remove(address)
            setDirty()
        }
    }

    override fun save(tag: CompoundTag, registries: HolderLookup.Provider): CompoundTag {
        tag.put("Pads", ListTag().also { list ->
            addresses.forEach { (address, entry) ->
                list.add(CompoundTag().also {
                    it.putInt("Address", address)
                    it.putLong("Pos", entry.pos.asLong())
                    it.putBoolean("Enabled", entry.enabled)
                })
            }
        })
        return tag
    }

    companion object {
        internal val FACTORY = Factory(::TelepadAddresses, { tag, _ ->
            TelepadAddresses().apply {
                val list = tag.getList("Pads", Tag.TAG_COMPOUND.toInt())
                for (index in list.indices) {
                    val entry = list.getCompound(index)
                    addresses[entry.getInt("Address")] = Entry(BlockPos.of(entry.getLong("Pos")), entry.getBoolean("Enabled"))
                }
            }
        })

        fun of(level: ServerLevel): TelepadAddresses = level.dataStorage.computeIfAbsent(FACTORY, "bisquitspace_telepads")
    }
}
