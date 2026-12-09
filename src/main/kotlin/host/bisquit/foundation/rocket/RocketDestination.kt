package host.bisquit.foundation.rocket

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.world.level.Level

/** A controller frequency resolved to its dimension and full pad, without loading the destination chunk. */
data class RocketDestination(val frequency: Int, val dimension: ResourceKey<Level>, val pad: BlockPos) {
    companion object {
        val CODEC: Codec<RocketDestination> = RecordCodecBuilder.create {
            it.group(
                Codec.INT.fieldOf("Frequency").forGetter(RocketDestination::frequency),
                ResourceKey.codec(Registries.DIMENSION).fieldOf("Dimension").forGetter(RocketDestination::dimension),
                BlockPos.CODEC.fieldOf("Pad").forGetter(RocketDestination::pad),
            ).apply(it, ::RocketDestination)
        }
    }
}
