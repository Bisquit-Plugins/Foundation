package host.bisquit.foundation.gadget

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import host.bisquit.foundation.race.SpaceRaces
import io.netty.buffer.ByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.syncher.EntityDataSerializer
import net.minecraft.world.entity.player.Player

/** Row-major RGB pixels, with a channel range of 0..255 rendered over 256. */
data class FlagDesign(val width: Int, val height: Int, val colors: List<Int>) {
    init {
        require(width > 0 && height > 0 && colors.size == width * height)
    }

    companion object {
        val DEFAULT = FlagDesign(48, 32, List(48 * 32) { 0xffffff })

        /** A malformed design reads as [DEFAULT]. */
        private fun orDefault(width: Int, height: Int, colors: List<Int>) =
            if (width > 0 && height > 0 && width.toLong() * height == colors.size.toLong()) FlagDesign(width, height, colors) else DEFAULT

        val CODEC: Codec<FlagDesign> = RecordCodecBuilder.create { instance ->
            instance.group(
                Codec.INT.fieldOf("Width").forGetter(FlagDesign::width),
                Codec.INT.fieldOf("Height").forGetter(FlagDesign::height),
                Codec.INT.listOf().fieldOf("Colors").forGetter(FlagDesign::colors),
            ).apply(instance, ::orDefault)
        }

        private val STREAM_CODEC: StreamCodec<ByteBuf, FlagDesign> = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FlagDesign::width,
            ByteBufCodecs.VAR_INT, FlagDesign::height,
            ByteBufCodecs.INT.apply(ByteBufCodecs.list(65536)), FlagDesign::colors,
            ::orDefault,
        )

        /** Synchronizes a planted flag's design; registered by [GadgetFeature]. */
        val SERIALIZER: EntityDataSerializer<FlagDesign> = EntityDataSerializer.forValueType(STREAM_CODEC)
    }
}

object FlagDesigns {
    fun designFor(player: Player): FlagDesign = SpaceRaces.flagFor(player) ?: FlagDesign.DEFAULT
}
