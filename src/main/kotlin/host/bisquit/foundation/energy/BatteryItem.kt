package host.bisquit.foundation.energy

import net.minecraft.ChatFormatting
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.util.Mth
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.component.TooltipDisplay
import net.neoforged.neoforge.transfer.access.ItemAccess
import net.neoforged.neoforge.transfer.energy.EnergyHandler
import net.neoforged.neoforge.transfer.energy.ItemAccessEnergyHandler
import net.neoforged.neoforge.transfer.item.ItemResource
import net.neoforged.neoforge.transfer.transaction.TransactionContext
import java.util.function.Consumer
import kotlin.math.roundToInt

/**
 * An item that stores FE, shown on its durability bar. Charge lives in the [EnergyFeature.ENERGY] component; an empty
 * battery has none. Once charged, batteries remain unstackable even after discharge. Only a single battery charges.
 */
class BatteryItem(properties: Properties, val capacity: Int = gj(15000), val transfer: Int = gj(200)) : Item(properties) {
    fun energy(stack: ItemStack) = stack.getOrDefault(EnergyFeature.ENERGY, 0)

    fun storage(access: ItemAccess): EnergyHandler = Storage(access)

    override fun isBarVisible(stack: ItemStack) = energy(stack) < capacity

    override fun getBarWidth(stack: ItemStack) = (13f * energy(stack) / capacity).roundToInt()

    override fun getBarColor(stack: ItemStack) = Mth.hsvToRgb(energy(stack).toFloat() / capacity / 3f, 1f, 1f)

    override fun appendHoverText(stack: ItemStack, context: TooltipContext, display: TooltipDisplay, tooltip: Consumer<Component>, flag: TooltipFlag) {
        val energy = energy(stack)
        val color = when {
            energy <= capacity / 3 -> ChatFormatting.DARK_RED
            energy > capacity * 2 / 3 -> ChatFormatting.DARK_GREEN
            else -> ChatFormatting.GOLD
        }
        tooltip.accept(Component.literal("${formatEnergy(energy)}/${formatEnergy(capacity)}").withStyle(color))
    }

    private inner class Storage(access: ItemAccess) : ItemAccessEnergyHandler(access, EnergyFeature.ENERGY.get(), capacity, transfer) {
        override fun update(accessResource: ItemResource, newAmount: Int): ItemResource =
            accessResource.with(EnergyFeature.ENERGY, newAmount).with(DataComponents.MAX_STACK_SIZE, 1)

        override fun insert(amount: Int, transaction: TransactionContext) = if (itemAccess.amount == 1) super.insert(amount, transaction) else 0

        override fun extract(amount: Int, transaction: TransactionContext) = if (itemAccess.amount == 1) super.extract(amount, transaction) else 0
    }
}
