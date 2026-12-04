package host.bisquit.foundation.machine

import net.minecraft.core.BlockPos
import net.minecraft.world.Containers
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.items.IItemHandler
import net.neoforged.neoforge.items.ItemStackHandler

/**
 * How one machine slot behaves. [mayPlace] is what a player may put in (also what shift-click routes here);
 * [insert] is what automation may push in, null for nothing; [extract] lets automation pull items out.
 */
class MachineSlot(
    val mayPlace: (ItemStack) -> Boolean = { true },
    val insert: ((ItemStack) -> Boolean)? = mayPlace,
    val extract: Boolean = false,
    val limit: Int = 64,
    val canExtract: (ItemStack) -> Boolean = { extract },
)

fun inputSlot(accepts: (ItemStack) -> Boolean = { true }) = MachineSlot(accepts)

/** Filled by the machine only; players and automation take from it. */
fun outputSlot() = MachineSlot(mayPlace = { false }, insert = null, extract = true)

/** Takes anything that stores FE, to charge or power the machine. */
fun batterySlot(limit: Int = 64) = MachineSlot(::holdsEnergy, limit = limit)

fun holdsEnergy(stack: ItemStack) = stack.getCapability(Capabilities.EnergyStorage.ITEM) != null

/** A machine's items. Slot rules come from [rules]; [changed] runs after any slot changes. */
class MachineInventory(val rules: List<MachineSlot>, private val changed: (Int) -> Unit) : ItemStackHandler(rules.size) {
    /** Every slot index, in order. */
    val indices = rules.indices.toList()

    /** Whether automation may put anything in or take anything out. */
    val automatable = rules.any { it.insert != null || it.extract }

    override fun isItemValid(slot: Int, stack: ItemStack) = rules[slot].mayPlace(stack)
    override fun getSlotLimit(slot: Int) = rules[slot].limit
    public override fun onContentsChanged(slot: Int) = changed(slot)

    operator fun get(slot: Int): ItemStack = getStackInSlot(slot)
    operator fun set(slot: Int, stack: ItemStack) = setStackInSlot(slot, stack)

    /** Puts [stack] into [targets] in order, ignoring player rules, and returns what did not fit. */
    fun output(targets: Iterable<Int>, stack: ItemStack, simulate: Boolean = false): ItemStack {
        val left = stack.copy()
        for (slot in targets) {
            if (left.isEmpty) break
            val current = this[slot]
            val room = minOf(getSlotLimit(slot), left.maxStackSize) - current.count
            if (room <= 0 || !current.isEmpty && !ItemStack.isSameItemSameComponents(current, left)) continue
            val moved = minOf(room, left.count)
            if (!simulate) this[slot] = left.copyWithCount(current.count + moved)
            left.shrink(moved)
        }
        return left
    }

    fun fits(targets: Iterable<Int>, stack: ItemStack): Boolean {
        var left = stack.count
        if (left <= 0) return true
        for (slot in targets) {
            val current = this[slot]
            val room = minOf(getSlotLimit(slot), stack.maxStackSize) - current.count
            if (room <= 0 || !current.isEmpty && !ItemStack.isSameItemSameComponents(current, stack)) continue
            left -= room
            if (left <= 0) return true
        }
        return false
    }

    fun dropAll(level: Level, pos: BlockPos) {
        for (slot in rules.indices) Containers.dropItemStack(level, pos.x.toDouble(), pos.y.toDouble(), pos.z.toDouble(), this[slot])
    }

    fun automation(slots: () -> List<Int>): IItemHandler = object : IItemHandler {
        override fun getSlots() = slots().size
        override fun getStackInSlot(slot: Int) = automation.getStackInSlot(slots()[slot])
        override fun getSlotLimit(slot: Int) = automation.getSlotLimit(slots()[slot])
        override fun isItemValid(slot: Int, stack: ItemStack) = automation.isItemValid(slots()[slot], stack)
        override fun insertItem(slot: Int, stack: ItemStack, simulate: Boolean) = automation.insertItem(slots()[slot], stack, simulate)
        override fun extractItem(slot: Int, amount: Int, simulate: Boolean) = automation.extractItem(slots()[slot], amount, simulate)
    }

    /** Slot rules shared by every automation view. */
    val automation: IItemHandler = object : IItemHandler {
        override fun getSlots() = rules.size
        override fun getStackInSlot(slot: Int) = this@MachineInventory[slot]
        override fun getSlotLimit(slot: Int) = this@MachineInventory.getSlotLimit(slot)
        override fun isItemValid(slot: Int, stack: ItemStack) = rules[slot].insert?.invoke(stack) == true

        override fun insertItem(slot: Int, stack: ItemStack, simulate: Boolean): ItemStack =
            if (isItemValid(slot, stack)) this@MachineInventory.insertItem(slot, stack, simulate) else stack

        override fun extractItem(slot: Int, amount: Int, simulate: Boolean): ItemStack =
            if (rules[slot].canExtract(this@MachineInventory[slot])) this@MachineInventory.extractItem(slot, amount, simulate) else ItemStack.EMPTY
    }
}
