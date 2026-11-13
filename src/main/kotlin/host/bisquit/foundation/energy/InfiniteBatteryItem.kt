package host.bisquit.foundation.energy

import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.neoforged.neoforge.energy.IEnergyStorage

/** A creative battery that supplies any requested amount without storing or accepting charge. */
class InfiniteBatteryItem(properties: Properties) : Item(properties.stacksTo(1)) {
    override fun appendHoverText(stack: ItemStack, context: TooltipContext, tooltip: MutableList<Component>, flag: TooltipFlag) {
        tooltip += Component.translatable("gui.foundation.creative_only").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC)
    }

    val storage: IEnergyStorage = object : IEnergyStorage, TieredSource {
        override val energyTier = 3
        override fun receiveEnergy(toReceive: Int, simulate: Boolean) = 0
        override fun extractEnergy(toExtract: Int, simulate: Boolean) = toExtract.coerceAtLeast(0)
        override fun getEnergyStored() = Int.MAX_VALUE
        override fun getMaxEnergyStored() = Int.MAX_VALUE
        override fun canExtract() = true
        override fun canReceive() = false
    }
}
