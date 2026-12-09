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

/** Oxygen tanks use damage as their fill gauge and must never be repaired or enchanted. */
open class OxygenTankItem(properties: Properties) : Item(properties.setNoCombineRepair()) {
    override fun appendHoverText(stack: ItemStack, context: TooltipContext, display: TooltipDisplay, tooltip: Consumer<Component>, flag: TooltipFlag) {
        tooltip.accept(Component.translatable("tooltip.foundation.content.oxygen_remaining").append(": ${stack.maxDamage - stack.damageValue}"))
    }
}
