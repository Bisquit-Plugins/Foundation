package host.bisquit.space.content

import net.minecraft.ChatFormatting
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.component.ItemLore

/** Static legacy tooltip lines, stored as translated components on the item's defaults. */
fun Item.Properties.description(vararg keys: String, color: ChatFormatting = ChatFormatting.GRAY): Item.Properties {
    val lines = keys.map { Component.translatable("tooltip.bisquitspace.content.$it").withStyle { style -> style.withColor(color).withItalic(false) } }
    return component(DataComponents.LORE, ItemLore(lines, lines))
}

/** Oxygen tanks use damage as their fill gauge and must never be repaired or enchanted. */
open class OxygenTankItem(properties: Properties) : Item(properties.setNoRepair()) {
    override fun isEnchantable(stack: ItemStack) = false

    override fun appendHoverText(stack: ItemStack, context: TooltipContext, tooltip: MutableList<Component>, flag: TooltipFlag) {
        tooltip += Component.translatable("tooltip.bisquitspace.content.oxygen_remaining").append(": ${stack.maxDamage - stack.damageValue}")
    }
}
