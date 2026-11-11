package host.bisquit.space.energy

import net.minecraft.ChatFormatting
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.util.Mth
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.neoforged.neoforge.energy.IEnergyStorage
import kotlin.math.roundToInt

/**
 * An item that stores FE, shown on its durability bar. Charge lives in the [EnergyFeature.ENERGY] component; an empty
 * battery has none, so empty batteries stack while charged ones do not. Only a single battery charges, as in 1.12.
 */
class BatteryItem(properties: Properties, val capacity: Int = gj(15000), val transfer: Int = gj(200)) : Item(properties) {
    fun energy(stack: ItemStack) = stack.getOrDefault(EnergyFeature.ENERGY, 0)

    fun storage(stack: ItemStack): IEnergyStorage = Storage(stack)

    override fun isBarVisible(stack: ItemStack) = energy(stack) < capacity

    override fun getBarWidth(stack: ItemStack) = (13f * energy(stack) / capacity).roundToInt()

    override fun getBarColor(stack: ItemStack) = Mth.hsvToRgb(energy(stack).toFloat() / capacity / 3f, 1f, 1f)

    override fun appendHoverText(stack: ItemStack, context: TooltipContext, tooltip: MutableList<Component>, flag: TooltipFlag) {
        val energy = energy(stack)
        val color = when {
            energy <= capacity / 3 -> ChatFormatting.DARK_RED
            energy > capacity * 2 / 3 -> ChatFormatting.DARK_GREEN
            else -> ChatFormatting.GOLD
        }
        tooltip += Component.literal("${formatEnergy(energy)}/${formatEnergy(capacity)}").withStyle(color)
    }

    private inner class Storage(private val stack: ItemStack) : IEnergyStorage {
        private var energy: Int
            get() = energy(stack)
            set(value) {
                if (value > 0) {
                    stack.set(EnergyFeature.ENERGY, value)
                    stack.set(DataComponents.MAX_STACK_SIZE, 1)
                } else {
                    stack.remove(EnergyFeature.ENERGY)
                    stack.set(DataComponents.MAX_STACK_SIZE, defaultMaxStackSize)
                }
            }

        override fun receiveEnergy(toReceive: Int, simulate: Boolean): Int {
            if (stack.count != 1) return 0
            val received = minOf(capacity - energy, transfer, toReceive).coerceAtLeast(0)
            if (!simulate && received > 0) energy += received
            return received
        }

        override fun extractEnergy(toExtract: Int, simulate: Boolean): Int {
            if (stack.count != 1) return 0
            val extracted = minOf(energy, transfer, toExtract).coerceAtLeast(0)
            if (!simulate && extracted > 0) energy -= extracted
            return extracted
        }

        override fun getEnergyStored() = energy
        override fun getMaxEnergyStored() = capacity
        override fun canExtract() = true
        override fun canReceive() = true
    }
}
