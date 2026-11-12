package host.bisquit.foundation.beam

import net.minecraft.core.BlockPos
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.Tag
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.Level
import net.minecraft.world.level.saveddata.SavedData

/** Addresses are unique across dimensions. Looking up an address never requests a chunk. */
class TelepadAddresses : SavedData() {
    data class Entry(val pos: BlockPos, val enabled: Boolean, val dimension: ResourceLocation = Level.OVERWORLD.location())
    private val addresses = mutableMapOf<Int, Entry>()

    operator fun get(address: Int) = addresses[address]

    fun claim(address: Int, pos: BlockPos, enabled: Boolean, dimension: ResourceLocation = Level.OVERWORLD.location()): Boolean {
        if (address < 0 || addresses[address]?.let { it.pos != pos || it.dimension != dimension } == true) return false
        val entry = Entry(pos.immutable(), enabled, dimension)
        if (addresses.put(address, entry) != entry) setDirty()
        return true
    }

    fun remove(address: Int, pos: BlockPos, dimension: ResourceLocation = Level.OVERWORLD.location()) {
        if (addresses[address]?.let { it.pos == pos && it.dimension == dimension } == true) {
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
                    it.putString("Dimension", entry.dimension.toString())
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
                    addresses[entry.getInt("Address")] = Entry(BlockPos.of(entry.getLong("Pos")), entry.getBoolean("Enabled"),
                        ResourceLocation.tryParse(entry.getString("Dimension")) ?: Level.OVERWORLD.location())
                }
            }
        })

        fun of(level: ServerLevel): TelepadAddresses = level.server.overworld().dataStorage.computeIfAbsent(FACTORY, "foundation_telepads")
    }
}
