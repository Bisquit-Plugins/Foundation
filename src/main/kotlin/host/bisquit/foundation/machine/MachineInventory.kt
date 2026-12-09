package host.bisquit.foundation.machine

import host.bisquit.foundation.energy.energyHandler
import net.minecraft.core.BlockPos
import net.minecraft.world.Containers
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.storage.ValueInput
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.transfer.ResourceHandler
import net.neoforged.neoforge.transfer.access.ItemAccess
import net.neoforged.neoforge.transfer.energy.EnergyHandler
import net.neoforged.neoforge.transfer.fluid.FluidResource
import net.neoforged.neoforge.transfer.item.ItemResource
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler
import net.neoforged.neoforge.transfer.transaction.TransactionContext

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

fun holdsEnergy(stack: ItemStack) = stack.energyHandler != null

/**
 * A machine's items. Slot rules come from [rules]; [changed] runs after any slot changes.
 *
 * The machine itself reads slots with `inventory[slot]` and changes them with `inventory[slot] = stack`, [take],
 * [output] and [fits], ignoring the rules. Its transactional [insert] and [extract] ignore the rules too; the
 * [automation] views apply them, and are what the item capability exposes.
 */
class MachineInventory(val rules: List<MachineSlot>, private val changed: (Int) -> Unit) : ItemStacksResourceHandler(rules.size) {
    /** Every slot index, in order. */
    val indices = rules.indices.toList()

    /** Whether automation may put anything in or take anything out. */
    val automatable = rules.any { it.insert != null || it.extract }

    override fun getCapacity(index: Int, resource: ItemResource) =
        if (resource.isEmpty) rules[index].limit else minOf(rules[index].limit, resource.maxStackSize)

    override fun onContentsChanged(index: Int, previousContents: ItemStack) = changed(index)

    /** Loads into the existing slots, so a save from a version with another slot count still fits the rules. */
    override fun deserialize(input: ValueInput) {
        input.read(VALUE_IO_KEY, ItemStack.OPTIONAL_CODEC.listOf()).ifPresent { saved ->
            for (slot in indices) stacks[slot] = saved.getOrElse(slot) { ItemStack.EMPTY }
        }
    }

    /** The stack in [slot]. Do not change it in place: assign a new stack instead. */
    operator fun get(slot: Int): ItemStack = stacks[slot]

    operator fun set(slot: Int, stack: ItemStack) = set(slot, ItemResource.of(stack), stack.count)

    /** Removes up to [amount] items from [slot] and returns them. */
    fun take(slot: Int, amount: Int = 1): ItemStack {
        val stack = this[slot]
        val taken = stack.copyWithCount(minOf(amount, stack.count))
        if (!taken.isEmpty) this[slot] = stack.copyWithCount(stack.count - taken.count)
        return taken
    }

    /** Puts [stack] into [targets] in order, ignoring player rules, and returns what did not fit. */
    fun output(targets: Iterable<Int>, stack: ItemStack, simulate: Boolean = false): ItemStack {
        val left = stack.copy()
        for (slot in targets) {
            if (left.isEmpty) break
            val current = this[slot]
            val room = minOf(rules[slot].limit, left.maxStackSize) - current.count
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
            val room = minOf(rules[slot].limit, stack.maxStackSize) - current.count
            if (room <= 0 || !current.isEmpty && !ItemStack.isSameItemSameComponents(current, stack)) continue
            left -= room
            if (left <= 0) return true
        }
        return false
    }

    /** The FE handler of the item in [slot]; energy moved through it changes the item in this slot. */
    fun energyAt(slot: Int): EnergyHandler? = access(slot)?.getCapability(Capabilities.Energy.ITEM)

    /** The fluid handler of the item in [slot], such as a canister or bucket; filling or draining it changes this slot. */
    fun fluidAt(slot: Int): ResourceHandler<FluidResource>? = access(slot)?.getCapability(Capabilities.Fluid.ITEM)

    private fun access(slot: Int) = if (this[slot].isEmpty) null else ItemAccess.forHandlerIndexStrict(this, slot)

    fun dropAll(level: Level, pos: BlockPos) {
        for (slot in rules.indices) Containers.dropItemStack(level, pos.x.toDouble(), pos.y.toDouble(), pos.z.toDouble(), this[slot])
    }

    /** An automation view of the slots [slots] lists, read on every call so the list may change. */
    fun automation(slots: () -> List<Int>): ResourceHandler<ItemResource> = Automation(slots)

    /** Every slot, under the automation rules. */
    val automation: ResourceHandler<ItemResource> = Automation { indices }

    private inner class Automation(private val slots: () -> List<Int>) : ResourceHandler<ItemResource> {
        private fun slot(index: Int) = slots().getOrNull(index)

        override fun size() = slots().size
        override fun getResource(index: Int): ItemResource = slot(index)?.let(this@MachineInventory::getResource) ?: ItemResource.EMPTY
        override fun getAmountAsLong(index: Int) = slot(index)?.let(this@MachineInventory::getAmountAsLong) ?: 0L

        override fun getCapacityAsLong(index: Int, resource: ItemResource): Long {
            val slot = slot(index) ?: return 0L
            return if (resource.isEmpty || isValid(index, resource)) this@MachineInventory.getCapacityAsLong(slot, resource) else 0L
        }

        override fun isValid(index: Int, resource: ItemResource): Boolean {
            val rule = slot(index)?.let(rules::get) ?: return false
            val insert = rule.insert ?: return false
            return resource.test { insert(it) && rule.mayPlace(it) }
        }

        override fun insert(index: Int, resource: ItemResource, amount: Int, transaction: TransactionContext): Int {
            val slot = slot(index) ?: return 0
            return if (isValid(index, resource)) this@MachineInventory.insert(slot, resource, amount, transaction) else 0
        }

        override fun extract(index: Int, resource: ItemResource, amount: Int, transaction: TransactionContext): Int {
            val slot = slot(index) ?: return 0
            return if (rules[slot].canExtract(this@MachineInventory[slot])) this@MachineInventory.extract(slot, resource, amount, transaction) else 0
        }
    }
}
