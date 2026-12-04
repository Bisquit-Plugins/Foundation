package host.bisquit.foundation.world.travel

import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.rocket.RocketEntity
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.Container
import net.minecraft.world.ContainerHelper
import net.minecraft.world.SimpleContainer
import net.minecraft.world.SimpleMenuProvider
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.ContainerData
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.FluidUtil
import net.neoforged.neoforge.fluids.capability.templates.FluidTank

/**
 * What a rocket hands back where it lands, in order: its cargo, the pads it launched from, the rocket itself; its fuel in
 * mB; and the [tier] of the rocket, which picks the Mars lander.
 */
data class RocketCargo(val items: List<ItemStack>, val fuel: Int, val tier: Int = 1) {
    companion object {
        fun of(rocket: RocketEntity) =
            RocketCargo(rocket.cargo.items.map(ItemStack::copy) + rocket.launchPad.copy() + rocket.item.copy(), rocket.fuel, rocket.tier.tier)
    }
}

/**
 * The contents of a parachest or arrival vehicle: a [RocketCargo]'s items plus a last slot where fuel canisters fill
 * from [fuel]. Sizes are 3, 21, 39 or 57, one per rocket cargo size; cargo of any other length, empty cargo among it,
 * is padded to the next of them.
 */
class CargoHold(private val changed: () -> Unit = {}, private val viewers: (Int) -> Unit = {}) {
    /** Whether the tank or the items changed since a canister last failed to fill. */
    private var refill = true

    var items: SimpleContainer = container(3)
        private set
    val fuel = object : FluidTank(CAPACITY) {
        override fun onContentsChanged() {
            refill = true
            changed()
        }

        override fun setFluid(stack: FluidStack) {
            if (FluidStack.matches(fluid, stack)) return
            super.setFluid(stack)
            refill = true
            changed()
        }
    }

    val fuelData = object : ContainerData {
        override fun get(index: Int) = fuel.fluidAmount
        override fun set(index: Int, value: Int) {}
        override fun getCount() = 1
    }

    fun load(cargo: RocketCargo) {
        items = container(validSize(cargo.items.size + 1))
        refill = true
        cargo.items.forEachIndexed { slot, stack -> items.setItem(slot, stack.copy()) }
        fuel.fluid = if (cargo.fuel > 0) FluidStack(SpaceFluids.FUEL.source.get(), cargo.fuel) else FluidStack.EMPTY
    }

    fun copyFrom(other: CargoHold) {
        items = container(other.items.containerSize)
        refill = true
        other.items.items.forEachIndexed { slot, stack -> items.setItem(slot, stack.copy()) }
        fuel.fluid = other.fuel.fluid.copyWithAmount(other.fuel.fluidAmount.coerceAtMost(CAPACITY))
    }

    /** Fills a fuel canister in the last slot from the tank; called every tick, it retries only after something changed. */
    fun fillCanister() {
        if (!refill) return
        val slot = items.containerSize - 1
        val canister = items.getItem(slot)
        if (canister.count != 1 || fuel.isEmpty) return
        val result = FluidUtil.tryFillContainer(canister, fuel, Int.MAX_VALUE, null, true)
        if (result.isSuccess) items.setItem(slot, result.result) else refill = false
    }

    fun save(tag: CompoundTag, registries: HolderLookup.Provider) {
        tag.putInt("Size", items.containerSize)
        ContainerHelper.saveAllItems(tag, items.items, registries)
        tag.put("Fuel", fuel.writeToNBT(registries, CompoundTag()))
    }

    fun load(tag: CompoundTag, registries: HolderLookup.Provider) {
        items = container(validSize(tag.getInt("Size")))
        refill = true
        ContainerHelper.loadAllItems(tag, items.items, registries)
        fuel.readFromNBT(registries, tag.getCompound("Fuel"))
    }

    private fun container(size: Int) = object : SimpleContainer(size) {
        override fun setChanged() {
            super.setChanged()
            refill = true
            changed()
        }

        override fun startOpen(player: Player) = viewers(1)
        override fun stopOpen(player: Player) = viewers(-1)
    }

    companion object {
        const val CAPACITY = 5000

        private fun validSize(size: Int) = 3 + ((size.coerceAtLeast(3) - 3 + 17) / 18) * 18
    }
}

/** Parachest screen: cargo rows, the launch pad and rocket slots, the fuel canister slot and the fuel gauge. */
class CargoMenu(
    id: Int,
    inventory: Inventory,
    val items: Container,
    private val fuel: ContainerData,
    private val valid: (Player) -> Boolean,
) : AbstractContainerMenu(Travel.cargoMenu.get(), id) {
    val size = items.containerSize
    val fuelLevel get() = fuel.get(0)

    init {
        checkContainerDataCount(fuel, 1)
        items.startOpen(inventory.player)
        val rows = (size - 3) / 9
        val shift = (rows - 4) * 18 + 19
        for (row in 0 until rows) for (column in 0..8) addSlot(Slot(items, column + row * 9, 8 + column * 18, 18 + row * 18))
        val y = (if (rows == 0) 24 else 26) + rows * 18
        addSlot(Slot(items, size - 3, 125, y))
        addSlot(Slot(items, size - 2, 143, y))
        addSlot(Slot(items, size - 1, 75, y))
        for (row in 0..2) for (column in 0..8) {
            addSlot(Slot(inventory, 9 + row * 9 + column, 8 + column * 18, (if (rows == 0) 116 else 118) + row * 18 + shift))
        }
        for (column in 0..8) addSlot(Slot(inventory, column, 8 + column * 18, (if (rows == 0) 174 else 176) + shift))
        addDataSlots(fuel)
    }

    override fun stillValid(player: Player) = player.isAlive && valid(player)

    override fun removed(player: Player) {
        super.removed(player)
        items.stopOpen(player)
    }

    override fun quickMoveStack(player: Player, index: Int): ItemStack {
        val slot = slots.getOrNull(index)?.takeIf { it.hasItem() } ?: return ItemStack.EMPTY
        val stack = slot.item
        val original = stack.copy()
        val moved = if (index < size) moveItemStackTo(stack, size, slots.size, true) else moveItemStackTo(stack, 0, size, false)
        if (!moved) return ItemStack.EMPTY
        if (stack.isEmpty) slot.setByPlayer(ItemStack.EMPTY) else slot.setChanged()
        return original
    }

    companion object {
        fun open(player: ServerPlayer, title: Component, hold: CargoHold, valid: (Player) -> Boolean) {
            val level = player.level()
            val items = hold.items
            player.openMenu(SimpleMenuProvider({ id, inventory, _ -> CargoMenu(id, inventory, items, hold.fuelData) {
                it.level() === level && hold.items === items && valid(it)
            } }, title)) {
                it.writeVarInt(hold.items.containerSize)
            }
        }
    }
}
