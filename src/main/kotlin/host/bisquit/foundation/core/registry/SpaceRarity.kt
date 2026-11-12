package host.bisquit.foundation.core.registry

import net.minecraft.ChatFormatting
import net.minecraft.world.item.Rarity
import net.neoforged.fml.common.asm.enumextension.EnumProxy

object SpaceRarity {
    @JvmField
    val PARAMETERS = EnumProxy(Rarity::class.java, -1, "foundation:space", ChatFormatting.BLUE)

    val SPACE: Rarity get() = PARAMETERS.value
}
