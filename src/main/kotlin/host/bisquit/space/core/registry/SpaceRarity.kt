package host.bisquit.space.core.registry

import net.minecraft.ChatFormatting
import net.minecraft.world.item.Rarity
import net.neoforged.fml.common.asm.enumextension.EnumProxy

object SpaceRarity {
    @JvmField
    val PARAMETERS = EnumProxy(Rarity::class.java, -1, "bisquitspace:space", ChatFormatting.BLUE)

    val SPACE: Rarity get() = PARAMETERS.value
}
