package host.bisquit.space.tool

import host.bisquit.space.energy.BatteryItem
import host.bisquit.space.energy.EnergyFeature
import host.bisquit.space.energy.TieredSource
import host.bisquit.space.energy.gj
import host.bisquit.space.BisquitSpace
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.component.DataComponents
import net.minecraft.world.entity.Entity
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.neoforged.neoforge.energy.IEnergyStorage

/** The radioisotope source replenishes the standard battery store at its original 7 gJ output rate. */
class AtomicBatteryItem(properties: Properties) : Item(properties.stacksTo(1)) {
    private val battery by lazy {
        val item = BuiltInRegistries.ITEM.get(BisquitSpace.id("battery"))
        require(item is BatteryItem)
        item
    }

    fun recharge(stack: ItemStack) = battery.storage(stack).receiveEnergy(gj(7), false)

    fun storage(stack: ItemStack): IEnergyStorage {
        val stored = battery.storage(stack)
        return object : IEnergyStorage by stored, TieredSource {
            override val energyTier = 2
            override fun receiveEnergy(toReceive: Int, simulate: Boolean) = 0
            override fun canReceive() = false
            override fun extractEnergy(toExtract: Int, simulate: Boolean): Int {
                if (!simulate && stack.getOrDefault(EnergyFeature.ENERGY, 0) < gj(7)) recharge(stack)
                return minOf(toExtract.coerceAtLeast(0), gj(7)).let { requested ->
                    if (simulate) requested else stored.extractEnergy(requested, false).also { stack.set(DataComponents.MAX_STACK_SIZE, 1) }
                }
            }
        }
    }

    override fun inventoryTick(stack: ItemStack, level: Level, entity: Entity, slot: Int, selected: Boolean) {
        if (!level.isClientSide) recharge(stack)
    }

    override fun isBarVisible(stack: ItemStack) = battery.isBarVisible(stack)
    override fun getBarWidth(stack: ItemStack) = battery.getBarWidth(stack)
    override fun getBarColor(stack: ItemStack) = battery.getBarColor(stack)
    override fun appendHoverText(stack: ItemStack, context: TooltipContext, tooltip: MutableList<net.minecraft.network.chat.Component>, flag: net.minecraft.world.item.TooltipFlag) {
        tooltip += toolText("gui.infinite_item.desc")
        tooltip += toolText("gui.message.low_energy_output.name")
    }
}
