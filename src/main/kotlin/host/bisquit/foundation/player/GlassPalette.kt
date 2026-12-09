package host.bisquit.foundation.player

import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import host.bisquit.foundation.utility.PainterBlockEntity
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.world.entity.player.Player

/** The last nearby painter's glass colors stay with the player until another painter replaces them. */
data class GlassPalette(val glass: Int = -1, val clearGlass: Int = -1, val strongGlass: Int = -1) {
    val colors get() = listOf(glass, clearGlass, strongGlass)

    companion object {
        val CODEC: MapCodec<GlassPalette> = RecordCodecBuilder.mapCodec { instance ->
            instance.group(
                Codec.INT.fieldOf("glass").forGetter(GlassPalette::glass),
                Codec.INT.fieldOf("clear_glass").forGetter(GlassPalette::clearGlass),
                Codec.INT.fieldOf("strong_glass").forGetter(GlassPalette::strongGlass),
            ).apply(instance, ::GlassPalette)
        }
        val STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, GlassPalette::glass,
            ByteBufCodecs.INT, GlassPalette::clearGlass,
            ByteBufCodecs.INT, GlassPalette::strongGlass,
            ::GlassPalette,
        )

        fun update(player: Player) {
            val painter = PainterBlockEntity.nearest(player.level(), player.blockPosition()) ?: return
            val next = GlassPalette(painter.glass, painter.clearGlass, painter.strongGlass)
            if (next != player.getData(PlayerFeature.glassPalette)) player.setData(PlayerFeature.glassPalette, next)
        }
    }
}
