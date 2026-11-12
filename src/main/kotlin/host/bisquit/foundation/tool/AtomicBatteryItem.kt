package host.bisquit.foundation.tool

import host.bisquit.foundation.energy.TieredSource
import host.bisquit.foundation.energy.gj
import net.minecraft.network.chat.Component
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.neoforged.neoforge.energy.IEnergyStorage

/** An inexhaustible tier-two source, limited to 7 gJ for each discharge request. */
class AtomicBatteryItem(properties: Properties) : Item(properties.stacksTo(1)) {
    fun storage(stack: ItemStack): IEnergyStorage = object : IEnergyStorage, TieredSource {
            override val energyTier = 2
            override fun receiveEnergy(toReceive: Int, simulate: Boolean) = 0
            override fun canReceive() = false
            override fun canExtract() = true
            override fun getEnergyStored() = Int.MAX_VALUE
            override fun getMaxEnergyStored() = Int.MAX_VALUE
            override fun extractEnergy(toExtract: Int, simulate: Boolean) =
                if (stack.count == 1) minOf(toExtract.coerceAtLeast(0), gj(7)) else 0
    }
    override fun appendHoverText(stack: ItemStack, context: TooltipContext, tooltip: MutableList<Component>, flag: TooltipFlag) {
        tooltip += toolText("gui.infinite_item.desc")
        tooltip += toolText("gui.message.low_energy_output.name")
    }
}
