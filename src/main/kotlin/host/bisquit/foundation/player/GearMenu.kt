package host.bisquit.foundation.player

import com.mojang.datafixers.util.Pair
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.InventoryMenu
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents
import net.minecraft.world.item.enchantment.EnchantmentHelper

class GearMenu internal constructor(id: Int, inventory: Inventory, gear: GearInventory) :
    AbstractContainerMenu(PlayerFeature.menu.get(), id) {
    init {
        for (row in 0..2) for (column in 0..8) {
            addSlot(Slot(inventory, column + row * 9 + 9, 8 + column * 18, 84 + row * 18))
        }
        for (column in 0..8) addSlot(Slot(inventory, column, 8 + column * 18, 142))
        val armor = listOf(
            EquipmentSlot.HEAD to InventoryMenu.EMPTY_ARMOR_SLOT_HELMET,
            EquipmentSlot.CHEST to InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE,
            EquipmentSlot.LEGS to InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS,
            EquipmentSlot.FEET to InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS,
        )
        armor.forEachIndexed { i, (equipment, icon) ->
            addSlot(object : Slot(inventory, 39 - i, 61, 8 + i * 18) {
                override fun getMaxStackSize() = 1
                override fun getNoItemIcon() = Pair.of(InventoryMenu.BLOCK_ATLAS, icon)
                override fun mayPlace(stack: ItemStack) = stack.canEquip(equipment, inventory.player)
                override fun mayPickup(player: Player) = player.isCreative ||
                    !EnchantmentHelper.has(item, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE)

                override fun setByPlayer(stack: ItemStack, previous: ItemStack) {
                    inventory.player.onEquipItem(equipment, previous, stack)
                    super.setByPlayer(stack, previous)
                }
            })
        }
        GearSlot.entries.forEach { addSlot(GearInventorySlot(gear, it)) }
    }

    override fun stillValid(player: Player) = player.isAlive

    override fun quickMoveStack(player: Player, index: Int): ItemStack {
        val slot = slots.getOrNull(index) ?: return ItemStack.EMPTY
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY
        val stack = slot.item
        val original = stack.copy()
        val moved = if (index >= 36) {
            moveItemStackTo(stack, 0, 36, true)
        } else {
            val eligible = (36 until slots.size).filter { slots[it].mayPlace(stack) }
            val target = eligible.firstOrNull { !slots[it].hasItem() }
            when {
                target != null -> moveItemStackTo(stack, target, target + 1, false)
                eligible.isNotEmpty() -> false
                index < 27 -> moveItemStackTo(stack, 27, 36, false)
                else -> moveItemStackTo(stack, 0, 27, false)
            }
        }
        if (!moved || stack.count == original.count) return ItemStack.EMPTY
        if (stack.isEmpty) slot.setByPlayer(ItemStack.EMPTY) else slot.setChanged()
        slot.onTake(player, stack)
        return original
    }
}

internal class GearInventorySlot(inventory: GearInventory, private val gearSlot: GearSlot) :
    Slot(inventory, gearSlot.ordinal, gearSlot.x, gearSlot.y) {
    override fun getMaxStackSize() = 1
    override fun mayPlace(stack: ItemStack) = gearSlot.accepts(stack)
}
