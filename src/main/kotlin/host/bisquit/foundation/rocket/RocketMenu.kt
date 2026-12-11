package host.bisquit.foundation.rocket

import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.SimpleMenuProvider
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.DataSlot
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack

/** The rocket's cargo bay and the player's inventory. */
class RocketMenu(id: Int, inventory: Inventory, val rocket: RocketEntity) : AbstractContainerMenu(RocketFeature.menu.get(), id) {
    private val cargoSlots = rocket.cargo.containerSize
    val height = if (cargoSlots == 0) 132 else 149 + cargoSlots * 2
    private val status = DataSlot.standalone()
    private val delay = DataSlot.standalone()
    val launchStatus get() = status.get()
    val launchDelay get() = delay.get()

    init {
        addDataSlot(status)
        addDataSlot(delay)
        for (index in 0 until cargoSlots) addSlot(Slot(rocket.cargo, index, 8 + index % 9 * 18, 50 + index / 9 * 18, Slot.Section.CONTAINER))
        val rows = if (cargoSlots == 0) 50 else height - 86
        val hotbar = if (cargoSlots == 0) 108 else height - 28
        for (row in 0..2) for (column in 0..8) addSlot(Slot(inventory, 9 + row * 9 + column, 8 + column * 18, rows + row * 18, Slot.Section.INVENTORY))
        for (column in 0..8) addSlot(Slot(inventory, column, 8 + column * 18, hotbar, Slot.Section.HOTBAR))
    }

    override fun stillValid(player: Player) = player.isAlive && rocket.isAlive && rocket.level() === player.level() &&
        player.level().isLoaded(rocket.blockPosition()) && rocket.distanceToSqr(player) <= 64.0

    override fun broadcastChanges() {
        status.set(rocket.cargoLaunchStatus)
        delay.set(rocket.cargoLaunchDelay)
        super.broadcastChanges()
    }

    override fun clickMenuButton(player: Player, button: Int): Boolean {
        if (button != 0 || !stillValid(player) || !rocket.unmanned) return false
        rocket.requestCargoLaunch()
        return true
    }

    override fun quickMoveStack(player: Player, index: Int): ItemStack {
        val slot = slots.getOrNull(index)?.takeIf { it.hasItem() } ?: return ItemStack.EMPTY
        val stack = slot.item
        val original = stack.copy()
        val moved = if (index < cargoSlots) moveItemStackTo(stack, cargoSlots, slots.size, true) else moveItemStackTo(stack, 0, cargoSlots, false)
        if (!moved) return ItemStack.EMPTY
        if (stack.isEmpty) slot.setByPlayer(ItemStack.EMPTY) else slot.setChanged()
        return original
    }

    companion object {
        fun open(player: ServerPlayer, rocket: RocketEntity) {
            player.openMenu(object : SimpleMenuProvider({ id, inventory, _ -> RocketMenu(id, inventory, rocket) }, rocket.item.hoverName) {
                override fun writeClientSideData(menu: AbstractContainerMenu, buffer: RegistryFriendlyByteBuf) {
                    buffer.writeVarInt(rocket.id)
                }
            })
        }
    }
}
