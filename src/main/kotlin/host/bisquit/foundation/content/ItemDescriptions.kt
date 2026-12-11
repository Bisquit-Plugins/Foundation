package host.bisquit.foundation.content

import net.minecraft.ChatFormatting
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.component.CookingFuel
import net.minecraft.world.item.component.ItemLore
import net.minecraft.world.item.component.TooltipDisplay
import net.minecraft.world.level.storage.loot.providers.number.floats.ContextFloatProviders
import net.minecraft.world.level.storage.loot.providers.number.floats.ResolvableFloat
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt
import java.util.function.Consumer

/** Static tooltip lines, stored as translated components on the item's defaults. */
fun Item.Properties.description(vararg keys: String, color: ChatFormatting = ChatFormatting.GRAY): Item.Properties {
    val lines = keys.map { Component.translatable("tooltip.foundation.content.$it").withStyle { style -> style.withColor(color).withItalic(false) } }
    return component(DataComponents.LORE, ItemLore(lines, lines))
}

/** Furnace fuel that burns for [ticks] in any furnace. */
fun Item.Properties.burnTime(ticks: Int): Item.Properties = component(
    DataComponents.COOKING_FUEL,
    CookingFuel(ResolvableInt.Constant(ticks), ResolvableFloat.fromKey(ContextFloatProviders.COOKING_DEFAULT_SPEED_MULTIPLIER)),
)

/**
 * Oxygen tanks use damage as their fill gauge and must never be repaired or enchanted. A stack whose damage reaches its
 * max is invalid, so a tank's max damage is one more than its capacity and an empty tank sits one below the max.
 */
open class OxygenTankItem(properties: Properties) : Item(properties.setNoCombineRepair()) {
    override fun setDamage(stack: ItemStack, damage: Int) = super.setDamage(stack, damage.coerceAtMost(getMaxDamage(stack) - 1))

    override fun appendHoverText(stack: ItemStack, context: TooltipContext, display: TooltipDisplay, tooltip: Consumer<Component>, flag: TooltipFlag) {
        tooltip.accept(Component.translatable("tooltip.foundation.content.oxygen_remaining").append(": ${stack.oxygen}"))
    }
}

fun Item.Properties.oxygenCapacity(capacity: Int): Item.Properties = durability(capacity + 1)

/** The oxygen an [OxygenTankItem] holds when full. */
val ItemStack.oxygenCapacity get() = (maxDamage - 1).coerceAtLeast(0)

/** The oxygen left in an [OxygenTankItem]. */
val ItemStack.oxygen get() = (oxygenCapacity - damageValue).coerceAtLeast(0)
