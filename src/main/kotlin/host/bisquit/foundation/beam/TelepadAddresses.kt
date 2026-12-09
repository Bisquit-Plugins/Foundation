package host.bisquit.foundation.beam

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import host.bisquit.foundation.Foundation
import net.minecraft.core.BlockPos
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.Level
import net.minecraft.world.level.saveddata.SavedData
import net.minecraft.world.level.saveddata.SavedDataType

/** Addresses are unique across dimensions. Looking up an address never requests a chunk. */
class TelepadAddresses : SavedData() {
    data class Entry(val pos: BlockPos, val enabled: Boolean, val dimension: Identifier = Level.OVERWORLD.identifier())
    private val addresses = mutableMapOf<Int, Entry>()

    operator fun get(address: Int) = addresses[address]

    fun claim(address: Int, pos: BlockPos, enabled: Boolean, dimension: Identifier = Level.OVERWORLD.identifier()): Boolean {
        if (address < 0 || addresses[address]?.let { it.pos != pos || it.dimension != dimension } == true) return false
        val entry = Entry(pos.immutable(), enabled, dimension)
        if (addresses.put(address, entry) != entry) setDirty()
        return true
    }

    fun remove(address: Int, pos: BlockPos, dimension: Identifier = Level.OVERWORLD.identifier()) {
        if (addresses[address]?.let { it.pos == pos && it.dimension == dimension } == true) {
            addresses.remove(address)
            setDirty()
        }
    }

    companion object {
        private val PAD: Codec<Pair<Int, Entry>> = RecordCodecBuilder.create { instance ->
            instance.group(
                Codec.INT.fieldOf("Address").forGetter { it.first },
                BlockPos.CODEC.fieldOf("Pos").forGetter { it.second.pos },
                Codec.BOOL.fieldOf("Enabled").forGetter { it.second.enabled },
                Identifier.CODEC.optionalFieldOf("Dimension", Level.OVERWORLD.identifier()).forGetter { it.second.dimension },
            ).apply(instance) { address, pos, enabled, dimension -> address to Entry(pos, enabled, dimension) }
        }

        val CODEC: Codec<TelepadAddresses> = PAD.listOf().fieldOf("Pads").codec()
            .xmap({ pads -> TelepadAddresses().apply { addresses.putAll(pads) } }, { it.addresses.toList() })

        val TYPE = SavedDataType(Foundation.id("telepads"), ::TelepadAddresses, CODEC)

        fun of(level: ServerLevel): TelepadAddresses = level.server.dataStorage.computeIfAbsent(TYPE)
    }
}
