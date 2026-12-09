package host.bisquit.foundation.energy

import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.component.TooltipDisplay
import net.neoforged.neoforge.transfer.energy.EnergyHandler
import net.neoforged.neoforge.transfer.energy.InfiniteEnergyHandler
import java.util.function.Consumer

/** A creative battery that supplies any requested amount without storing or accepting charge. */
class InfiniteBatteryItem(properties: Properties) : Item(properties.stacksTo(1)) {
    override fun appendHoverText(stack: ItemStack, context: TooltipContext, display: TooltipDisplay, tooltip: Consumer<Component>, flag: TooltipFlag) {
        tooltip.accept(Component.translatable("gui.foundation.creative_only").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC))
    }

    val storage: EnergyHandler = object : EnergyHandler by InfiniteEnergyHandler.INSTANCE, TieredSource {
        override val energyTier = 3
    }
}
