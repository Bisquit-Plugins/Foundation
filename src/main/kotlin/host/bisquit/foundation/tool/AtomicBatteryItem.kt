package host.bisquit.foundation.tool

import host.bisquit.foundation.energy.TieredSource
import host.bisquit.foundation.energy.gj
import net.minecraft.network.chat.Component
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.component.TooltipDisplay
import net.neoforged.neoforge.transfer.TransferPreconditions
import net.neoforged.neoforge.transfer.energy.EnergyHandler
import net.neoforged.neoforge.transfer.transaction.TransactionContext
import java.util.function.Consumer

/** An inexhaustible tier-two source, limited to 7 gJ for each discharge request. */
class AtomicBatteryItem(properties: Properties) : Item(properties.stacksTo(1)) {
    fun storage(stack: ItemStack): EnergyHandler = object : EnergyHandler, TieredSource {
        override val energyTier = 2
        override fun getAmountAsLong() = Int.MAX_VALUE.toLong()
        override fun getCapacityAsLong() = Int.MAX_VALUE.toLong()
        override fun insert(amount: Int, transaction: TransactionContext): Int {
            TransferPreconditions.checkNonNegative(amount)
            return 0
        }
        override fun extract(amount: Int, transaction: TransactionContext): Int {
            TransferPreconditions.checkNonNegative(amount)
            return if (stack.count == 1) minOf(amount, gj(7)) else 0
        }
    }
    override fun appendHoverText(stack: ItemStack, context: TooltipContext, display: TooltipDisplay, tooltip: Consumer<Component>,
        flag: TooltipFlag) {
        tooltip.accept(toolText("gui.infinite_item.desc"))
        tooltip.accept(toolText("gui.message.low_energy_output.name"))
    }
}
