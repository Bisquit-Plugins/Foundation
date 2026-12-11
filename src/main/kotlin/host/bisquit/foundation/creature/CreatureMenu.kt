package host.bisquit.foundation.creature

import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.SimpleMenuProvider
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack

class CreatureMenu(id: Int, inventory: Inventory, val wolf: AstroWolf) : AbstractContainerMenu(CreatureFeature.wolfMenu.get(), id) {
    private val equipment = wolf.gear
    private val gearSlots = equipment.containerSize

    init {
        for (index in 0..2) addSlot(object : Slot(equipment, index, 6, 15 + index * 20, Section.EQUIPMENT) {
            override fun mayPlace(stack: ItemStack) = equipment.canPlaceItem(index, stack)
            override fun getMaxStackSize() = 1
        })
        for (row in 0..2) for (column in 0..8) addSlot(Slot(inventory, 9 + row * 9 + column, 8 + column * 18, 84 + row * 18, Slot.Section.INVENTORY))
        for (column in 0..8) addSlot(Slot(inventory, column, 8 + column * 18, 142, Slot.Section.HOTBAR))
    }

    override fun stillValid(player: Player) = player.isAlive && wolf.isAlive && wolf.level() === player.level() &&
        player.level().isLoaded(wolf.blockPosition()) && wolf.isOwnedBy(player) && wolf.distanceToSqr(player) <= 64.0

    override fun quickMoveStack(player: Player, index: Int): ItemStack {
        val slot = slots.getOrNull(index) ?: return ItemStack.EMPTY
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY
        val stack = slot.item
        val original = stack.copy()
        val moved = if (index < gearSlots) moveItemStackTo(stack, gearSlots, slots.size, true) else {
            var moved = false
            for (target in 0 until gearSlots) {
                if (slots[target].mayPlace(stack)) moved = moveItemStackTo(stack, target, target + 1, false) || moved
                if (stack.isEmpty) break
            }
            if (moved) true
            else if (index < gearSlots + 27) moveItemStackTo(stack, gearSlots + 27, slots.size, false)
            else moveItemStackTo(stack, gearSlots, gearSlots + 27, false)
        }
        if (!moved || original.count == stack.count) return ItemStack.EMPTY
        if (stack.isEmpty) slot.setByPlayer(ItemStack.EMPTY) else slot.setChanged()
        slot.onTake(player, stack)
        return original
    }

    companion object {
        internal fun open(player: ServerPlayer, wolf: AstroWolf) {
            if (!wolf.isOwnedBy(player) || wolf.distanceToSqr(player) > 64.0 || !wolf.isAlive) return
            player.openMenu(object : SimpleMenuProvider({ id, inventory, _ -> CreatureMenu(id, inventory, wolf) },
                Component.translatable("entity.foundation.astro_wolf")) {
                override fun writeClientSideData(menu: AbstractContainerMenu, buffer: RegistryFriendlyByteBuf) {
                    buffer.writeVarInt(wolf.id)
                }
            })
        }
    }
}
