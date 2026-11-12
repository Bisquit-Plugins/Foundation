package host.bisquit.space.gadget

import net.minecraft.nbt.CompoundTag
import net.minecraft.world.entity.player.Player
import host.bisquit.space.race.SpaceRaces

/** Row-major RGB pixels, with a channel range of 0..255 rendered over 256. */
data class FlagDesign(val width: Int, val height: Int, val colors: List<Int>) {
    init {
        require(width > 0 && height > 0 && colors.size == width * height)
    }

    internal fun save() = CompoundTag().apply {
        putInt("Width", width)
        putInt("Height", height)
        putIntArray("Colors", colors)
    }

    companion object {
        val DEFAULT = FlagDesign(48, 32, List(48 * 32) { 0xffffff })

        internal fun load(tag: CompoundTag): FlagDesign {
            val width = tag.getInt("Width")
            val height = tag.getInt("Height")
            val colors = tag.getIntArray("Colors").toList()
            return if (width > 0 && height > 0 && width.toLong() * height == colors.size.toLong()) {
                FlagDesign(width, height, colors)
            } else DEFAULT
        }
    }
}

object FlagDesigns {
    @Suppress("UNUSED_PARAMETER")
    fun designFor(player: Player): FlagDesign = SpaceRaces.flagFor(player) ?: FlagDesign.DEFAULT
}
