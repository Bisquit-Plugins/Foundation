package host.bisquit.foundation.rocket

import net.minecraft.core.BlockPos
import net.minecraft.core.registries.Registries
import net.minecraft.nbt.CompoundTag
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.level.Level

/** A controller frequency resolved to its dimension and full pad, without loading the destination chunk. */
data class RocketDestination(val frequency: Int, val dimension: ResourceKey<Level>, val pad: BlockPos) {
    fun save() = CompoundTag().apply {
        putInt("Frequency", frequency)
        putString("Dimension", dimension.location().toString())
        putLong("Pad", pad.asLong())
    }

    companion object {
        fun load(tag: CompoundTag): RocketDestination? {
            val dimension = tag.getString("Dimension").takeIf { it.isNotEmpty() }?.let(ResourceLocation::tryParse) ?: return null
            return RocketDestination(tag.getInt("Frequency"), ResourceKey.create(Registries.DIMENSION, dimension), BlockPos.of(tag.getLong("Pad")))
        }
    }
}
