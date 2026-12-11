package host.bisquit.foundation.vehicle

import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.SimpleMenuProvider
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.DataSlot
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack

class VehicleMenu(id: Int, inventory: Inventory, val vehicle: GroundVehicle) : AbstractContainerMenu(
    if (vehicle.kind == VehicleKind.BUGGY) VehicleFeature.buggyMenu.get() else VehicleFeature.roverMenu.get(), id,
) {
    val cargoSlots = vehicle.cargo.containerSize
    private val rows = cargoSlots / 9
    private val fuel = DataSlot.standalone()
    val fuelAmount get() = fuel.get()
    val capacity get() = vehicle.kind.tankCapacity

    init {
        addDataSlot(fuel)
        fuel.set(vehicle.fuelAmount)
        for (row in 0 until rows) for (column in 0..8) {
            addSlot(Slot(vehicle.cargo, column + row * 9, 8 + column * 18, 50 + row * 18, Slot.Section.CONTAINER))
        }
        for (row in 0..2) for (column in 0..8) {
            addSlot(Slot(inventory, column + row * 9 + 9, 8 + column * 18, 49 + row * 18 + 14 + rows * 18, Slot.Section.INVENTORY))
        }
        for (column in 0..8) addSlot(Slot(inventory, column, 8 + column * 18, 107 + 14 + rows * 18, Slot.Section.HOTBAR))
    }

    override fun broadcastChanges() {
        fuel.set(vehicle.fuelAmount)
        super.broadcastChanges()
    }

    override fun stillValid(player: Player) = player.isAlive && vehicle.isAlive && vehicle.level() === player.level() &&
        player.level().isLoaded(vehicle.blockPosition()) && vehicle.firstPassenger === player && vehicle.distanceToSqr(player) <= 64.0

    override fun quickMoveStack(player: Player, index: Int): ItemStack {
        val slot = slots.getOrNull(index) ?: return ItemStack.EMPTY
        if (!slot.hasItem()) return ItemStack.EMPTY
        val stack = slot.item
        val original = stack.copy()
        val moved = if (index < cargoSlots) moveItemStackTo(stack, cargoSlots, cargoSlots + 36, true)
            else moveItemStackTo(stack, 0, cargoSlots, false)
        if (!moved) return ItemStack.EMPTY
        if (stack.isEmpty) slot.setByPlayer(ItemStack.EMPTY) else slot.setChanged()
        slot.onTake(player, stack)
        return original
    }

    companion object {
        fun open(player: ServerPlayer, vehicle: GroundVehicle) {
            if (vehicle.firstPassenger !== player || !vehicle.isAlive) return
            player.openMenu(object : SimpleMenuProvider({ id, inventory, _ -> VehicleMenu(id, inventory, vehicle) }, vehicle.name) {
                override fun writeClientSideData(menu: AbstractContainerMenu, buffer: RegistryFriendlyByteBuf) {
                    buffer.writeVarInt(vehicle.id)
                }
            })
        }
    }
}
