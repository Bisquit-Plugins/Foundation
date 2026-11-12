package host.bisquit.foundation.player

import net.minecraft.core.HolderLookup
import net.minecraft.core.component.DataComponents
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.Tag
import net.minecraft.world.SimpleContainer
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.neoforged.bus.api.Event
import net.neoforged.neoforge.attachment.IAttachmentHolder
import net.neoforged.neoforge.attachment.IAttachmentSerializer
import net.neoforged.neoforge.common.NeoForge

/** Mutable stacks follow the vanilla container contract. In-place edits are detected on the next player tick. */
class GearInventory internal constructor(private val owner: Player? = null) : SimpleContainer(GearSlot.entries.size) {
    private var previous = GearSlot.entries.map { ItemStack.EMPTY }
    private var loading = false

    operator fun get(slot: GearSlot): ItemStack = getItem(slot.ordinal)

    operator fun set(slot: GearSlot, stack: ItemStack) = setItem(slot.ordinal, stack)

    override fun getMaxStackSize() = 1

    override fun canPlaceItem(index: Int, stack: ItemStack) = GearSlot.entries[index].accepts(stack)

    override fun setItem(index: Int, stack: ItemStack) {
        require(stack.isEmpty || canPlaceItem(index, stack)) { "Invalid item for gear slot ${GearSlot.entries[index]}" }
        super.setItem(index, stack)
    }

    override fun setChanged() {
        super.setChanged()
        if (!loading) detectChanges()
    }

    internal fun detectChanges() {
        val changes = GearSlot.entries.filter { !ItemStack.matches(previous[it.ordinal], this[it]) }
        if (changes.isEmpty()) return
        val events = owner?.let { player ->
            changes.map { GearSlotChangedEvent(player, it, previous[it.ordinal].copy(), this[it].copy()) }
        }.orEmpty()
        val wearOnly = changes.all { worn(previous[it.ordinal]) == worn(this[it]) }
        previous = GearSlot.entries.map { this[it].copy() }
        if (owner != null && !owner.level().isClientSide) {
            events.forEach { NeoForge.EVENT_BUS.post(it) }
            PlayerGear.sync(owner, trackers = !wearOnly)
        }
    }

    /** The stack as other players see it: oxygen use and recharging change only its damage. */
    private fun worn(stack: ItemStack) = stack.copy().apply { remove(DataComponents.DAMAGE) }.let { it.item to it.componentsPatch }

    private fun load(tag: CompoundTag, provider: HolderLookup.Provider) {
        loading = true
        val items = tag.getList("Items", Tag.TAG_COMPOUND.toInt())
        for (i in 0 until items.size) {
            val entry = items.getCompound(i)
            val index = entry.getByte("Slot").toInt()
            if (index in GearSlot.entries.indices) {
                super.setItem(index, ItemStack.parseOptional(provider, entry.getCompound("Stack")))
            }
        }
        previous = GearSlot.entries.map { this[it].copy() }
        loading = false
    }

    internal object Serializer : IAttachmentSerializer<CompoundTag, GearInventory> {
        override fun write(attachment: GearInventory, provider: HolderLookup.Provider) = CompoundTag().apply {
            put("Items", ListTag().apply {
                GearSlot.entries.forEach { slot ->
                    val stack = attachment[slot]
                    if (!stack.isEmpty) add(CompoundTag().apply {
                        putByte("Slot", slot.ordinal.toByte())
                        put("Stack", stack.saveOptional(provider))
                    })
                }
            })
        }

        override fun read(holder: IAttachmentHolder, tag: CompoundTag, provider: HolderLookup.Provider) =
            GearInventory(holder as? Player).apply { load(tag, provider) }
    }
}

/** Posted on the server game bus after a slot changes; both stacks are independent copies. */
class GearSlotChangedEvent internal constructor(
    val player: Player,
    val slot: GearSlot,
    val previous: ItemStack,
    val current: ItemStack,
) : Event()
