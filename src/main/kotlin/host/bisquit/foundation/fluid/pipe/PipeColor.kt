package host.bisquit.foundation.fluid.pipe

import net.minecraft.util.StringRepresentable
import net.minecraft.world.item.DyeColor

enum class PipeColor(val dye: DyeColor? = null) : StringRepresentable {
    NONE, WHITE(DyeColor.WHITE), ORANGE(DyeColor.ORANGE), MAGENTA(DyeColor.MAGENTA),
    LIGHT_BLUE(DyeColor.LIGHT_BLUE), YELLOW(DyeColor.YELLOW), LIME(DyeColor.LIME),
    PINK(DyeColor.PINK), GRAY(DyeColor.GRAY), LIGHT_GRAY(DyeColor.LIGHT_GRAY),
    CYAN(DyeColor.CYAN), PURPLE(DyeColor.PURPLE), BLUE(DyeColor.BLUE),
    BROWN(DyeColor.BROWN), GREEN(DyeColor.GREEN), RED(DyeColor.RED), BLACK(DyeColor.BLACK);

    override fun getSerializedName() = name.lowercase()

    fun connects(other: PipeColor) = this == NONE || other == NONE || this == WHITE || other == WHITE || this == other
}
