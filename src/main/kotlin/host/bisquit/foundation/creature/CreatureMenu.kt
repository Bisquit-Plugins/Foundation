package host.bisquit.foundation.creature

import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.SimpleMenuProvider
import net.minecraft.world.entity.TamableAnimal
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack

class CreatureMenu(id: Int, inventory: Inventory, val creature: TamableAnimal) : AbstractContainerMenu(
    if (creature is Slimeling) CreatureFeature.slimelingMenu.get() else CreatureFeature.wolfMenu.get(), id,
) {
    val slimeling get() = creature as? Slimeling
    val wolf get() = creature as? AstroWolf
    private val equipment = when (creature) {
        is Slimeling -> creature.cargo
        is AstroWolf -> creature.gear
        else -> error("Unsupported creature inventory")
    }
    private val gearSlots = equipment.containerSize

    init {
        if (creature is Slimeling) {
            addSlot(object : Slot(equipment, 0, 9, 30) {
                override fun mayPlace(stack: ItemStack) = equipment.canPlaceItem(0, stack)
                override fun getMaxStackSize() = 1
            })
            for (row in 0..2) for (column in 0..8) {
                val index = 1 + row * 9 + column
                addSlot(object : Slot(equipment, index, 8 + column * 18, 54 + row * 18) {
                    override fun isActive() = creature.cargo.hasCargo
                    override fun mayPlace(stack: ItemStack) = creature.cargo.hasCargo
                    override fun mayPickup(player: Player) = creature.cargo.hasCargo
                })
            }
        } else {
            for (index in 0..2) addSlot(object : Slot(equipment, index, 6, 15 + index * 20) {
                override fun mayPlace(stack: ItemStack) = equipment.canPlaceItem(index, stack)
                override fun getMaxStackSize() = 1
            })
        }
        val start = if (creature is Slimeling) 129 else 84
        for (row in 0..2) for (column in 0..8) addSlot(Slot(inventory, 9 + row * 9 + column, 8 + column * 18, start + row * 18))
        for (column in 0..8) addSlot(Slot(inventory, column, 8 + column * 18, start + 58))
    }

    override fun stillValid(player: Player) = player.isAlive && creature.isAlive && creature.level() === player.level() &&
        player.level().isLoaded(creature.blockPosition()) && creature.isOwnedBy(player) && creature.distanceToSqr(player) <= 64.0

    override fun quickMoveStack(player: Player, index: Int): ItemStack {
        if (creature is Slimeling && index == 0 && creature.cargo.hasCargo) return ItemStack.EMPTY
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
        internal fun open(player: ServerPlayer, creature: TamableAnimal) {
            if (!creature.isOwnedBy(player) || creature.distanceToSqr(player) > 64.0 || !creature.isAlive) return
            val title = Component.translatable(if (creature is Slimeling) "container.slimeling_inventory.name" else "entity.foundation.astro_wolf")
            player.openMenu(SimpleMenuProvider({ id, inventory, _ -> CreatureMenu(id, inventory, creature) }, title)) { buffer ->
                buffer.writeVarInt(creature.id)
            }
        }
    }
}
