package host.bisquit.foundation.machine

import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.StringTag
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.Container
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.ClickType
import net.minecraft.world.inventory.DataSlot
import net.minecraft.world.inventory.MenuType
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.items.SlotItemHandler
import net.neoforged.neoforge.network.PacketDistributor
import net.neoforged.neoforge.registries.DeferredHolder
import kotlin.reflect.KMutableProperty0
import host.bisquit.foundation.beam.LaserTurret
import host.bisquit.foundation.beam.Telepad
import host.bisquit.foundation.logistics.LaunchController
import host.bisquit.foundation.oxygen.AirLockController

/** A menu type for machines of class [T], with the slot [layout] its screen shows. Made by [MachineFamily.menu]. */
class MachineMenuType<T : MachineBlockEntity>(private val machineClass: Class<T>, internal val layout: MachineMenu<T>.() -> Unit) {
    internal lateinit var holder: DeferredHolder<MenuType<*>, MenuType<MachineMenu<T>>>

    fun get(): MenuType<MachineMenu<T>> = holder.get()

    fun open(id: Int, inventory: Inventory, machine: MachineBlockEntity) = MachineMenu(this, id, inventory, machineClass.cast(machine))

    internal fun fromNetwork(id: Int, inventory: Inventory, buffer: RegistryFriendlyByteBuf): MachineMenu<T> {
        val pos = buffer.readBlockPos()
        val machine = requireNotNull(machineClass.cast(inventory.player.level().getBlockEntity(pos))) { "No ${machineClass.simpleName} at $pos" }
        return MachineMenu(this, id, inventory, machine)
    }
}

/**
 * The menu of every machine. Its layout lambda places machine slots and the player inventory; shift-click then moves
 * machine items to the player, and player items into the first machine slots whose [MachineSlot.mayPlace] accepts
 * them. The machine's saved fields, energy and every tank's full fluid stack are synced to the client copy of [machine], which the screen reads.
 */
class MachineMenu<T : MachineBlockEntity>(type: MachineMenuType<T>, id: Int, val playerInventory: Inventory, val machine: T) :
    AbstractContainerMenu(type.get(), id) {
    private val machineSlots = mutableListOf<Int>()
    private var playerSlots = IntRange.EMPTY
    private val lastFluids = mutableMapOf<Int, FluidStack>()
    private var lastConfiguration: CompoundTag? = null
    private var configurationRevision = -1

    init {
        type.layout(this)
        machine.fields.forEach { track(it::bits) }
        machine.energy?.let { track(it::stored) }
    }

    fun slot(index: Int, x: Int, y: Int, taken: ((Player, ItemStack) -> Unit)? = null) {
        machineSlots += slots.size
        val inventory = checkNotNull(machine.inventory) { "${machine.javaClass.simpleName} has no inventory" }
        addSlot(object : SlotItemHandler(inventory, index, x, y) {
            override fun setChanged() = inventory.onContentsChanged(index)
            override fun mayPlace(stack: ItemStack) = !machine.isSlotLocked(index) && super.mayPlace(stack)
            override fun mayPickup(player: Player) = !machine.isSlotLocked(index) && super.mayPickup(player)

            override fun onTake(player: Player, stack: ItemStack) {
                taken?.invoke(player, stack)
                super.onTake(player, stack)
            }
        })
    }

    /** A grid of machine slots, numbered row by row from [first]. */
    fun grid(first: Int, x: Int, y: Int, columns: Int = 3, rows: Int = 3) {
        for (row in 0 until rows) for (column in 0 until columns) slot(first + row * columns + column, x + column * 18, y + row * 18)
    }

    /** The player's inventory with its top-left slot at ([x], [y]) and the hotbar 58 pixels lower. */
    fun playerInventory(y: Int = 84, x: Int = 8) {
        val start = slots.size
        for (row in 0 until 3) for (column in 0 until 9) addSlot(Slot(playerInventory, column + row * 9 + 9, x + column * 18, y + row * 18))
        for (column in 0 until 9) addSlot(Slot(playerInventory, column, x + column * 18, y + 58))
        playerSlots = start until slots.size
    }

    /** Syncs an int to the client as two 16-bit data slots. */
    fun track(property: KMutableProperty0<Int>) {
        var received = 0
        addDataSlot(object : DataSlot() {
            override fun get() = property.get() and 0xFFFF
            override fun set(value: Int) {
                received = received and 0xFFFF.inv() or (value and 0xFFFF)
                property.set(received)
            }
        })
        addDataSlot(object : DataSlot() {
            override fun get() = property.get() ushr 16
            override fun set(value: Int) {
                received = received and 0xFFFF or (value shl 16)
                property.set(received)
            }
        })
    }

    override fun quickMoveStack(player: Player, index: Int): ItemStack {
        val slot = slots.getOrNull(index) ?: return ItemStack.EMPTY
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY
        val stack = slot.item
        val original = stack.copy()
        if (index in machineSlots) {
            moveItemStackTo(stack, playerSlots.first, playerSlots.last + 1, true)
        } else {
            val order = machine.insertionOrder(stack)
            for (target in machineSlots.filter { slots[it].slotIndex in order }.sortedBy { order.indexOf(slots[it].slotIndex) }) {
                if (stack.isEmpty) break
                if (slots[target].mayPlace(stack)) {
                    val offered = stack.copyWithCount(minOf(stack.count, machine.insertionLimit(slots[target].slotIndex, stack)))
                    val before = offered.count
                    moveItemStackTo(offered, target, target + 1, false)
                    stack.shrink(before - offered.count)
                }
            }
            if (stack.count == original.count) {
                val hotbar = playerSlots.last - 8
                if (index < hotbar) moveItemStackTo(stack, hotbar, playerSlots.last + 1, false)
                else moveItemStackTo(stack, playerSlots.first, hotbar, false)
            }
        }
        if (stack.count == original.count) return ItemStack.EMPTY
        if (stack.isEmpty) slot.setByPlayer(ItemStack.EMPTY) else slot.setChanged()
        slot.onTake(player, original.copyWithCount(original.count - stack.count))
        return original
    }

    override fun clicked(slotId: Int, button: Int, clickType: ClickType, player: Player) {
        if (slotId in machineSlots && machine.isSlotLocked(slots[slotId].slotIndex)) return
        super.clicked(slotId, button, clickType, player)
    }

    override fun stillValid(player: Player) = player.isAlive && machine.level === player.level() &&
        player.level().isLoaded(machine.blockPos) && Container.stillValidBlockEntity(machine, player)

    override fun broadcastChanges() {
        super.broadcastChanges()
        val player = playerInventory.player as? ServerPlayer ?: return
        if (configurationRevision != machine.revision) {
            configurationRevision = machine.revision
            val configuration = machine.menuConfigurationTag()
            if (configuration != lastConfiguration) {
                lastConfiguration = configuration
                if (!configuration.isEmpty) player.connection.send(ClientboundBlockEntityDataPacket.create(machine) { _, _ -> configuration })
            }
        }
        machine.fluidPorts.forEachIndexed { index, port ->
            val fluid = port.tank.fluid
            if (lastFluids[index]?.let { FluidStack.matches(it, fluid) } != true) {
                lastFluids[index] = fluid.copy()
                PacketDistributor.sendToPlayer(player, MachineTankPayload(containerId, index, fluid.copy()))
            }
        }
    }

    override fun clickMenuButton(player: Player, id: Int): Boolean {
        if (player.level().isClientSide || !player.isAlive || player.isSpectator || player.containerMenu !== this ||
            !stillValid(player)) return false
        if (id != DISABLE_BUTTON) return machine.pressButton(id)
        when (machine) {
            is Telepad -> if (!machine.canConfigure(player)) return false
            is LaserTurret -> if (!machine.canConfigure(player)) return false
            is LaunchController -> if (!machine.canConfigure(player)) return false
            is AirLockController -> if (machine.owner.isNotEmpty() && machine.owner != player.gameProfile.name) return false
        }
        machine.toggleDisabled()
        return true
    }

    companion object {
        const val DISABLE_BUTTON = 0
    }
}

/** Non-numeric configuration is only needed by the player viewing this machine's menu. */
internal fun MachineBlockEntity.menuConfigurationTag() = CompoundTag().apply {
    when (val machine = this@menuConfigurationTag) {
        is Telepad -> if (machine.owner != null) putUUID("Owner", requireNotNull(machine.owner)) else putIntArray("Owner", intArrayOf())
        is LaserTurret -> {
            if (machine.owner != null) putUUID("Owner", requireNotNull(machine.owner)) else putIntArray("Owner", intArrayOf())
            putString("OwnerName", machine.ownerName)
            put("Players", ListTag().apply { machine.players.forEach { add(StringTag.valueOf(it)) } })
            put("Entities", ListTag().apply { machine.entities.forEach { add(StringTag.valueOf(it.toString())) } })
        }
        is LaunchController -> putString("OwnerName", machine.ownerName)
        is AirLockController -> {
            putString("Owner", machine.owner)
            putString("Player", machine.playerToOpenFor)
        }
    }
}
