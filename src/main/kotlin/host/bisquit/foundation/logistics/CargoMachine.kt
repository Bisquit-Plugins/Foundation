package host.bisquit.foundation.logistics

import host.bisquit.foundation.energy.EnergyBuffer
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.machine.Face
import host.bisquit.foundation.machine.MachineBlockEntity
import host.bisquit.foundation.machine.MachineSlot
import host.bisquit.foundation.machine.batterySlot
import host.bisquit.foundation.machine.gui
import host.bisquit.foundation.machine.simulate
import host.bisquit.foundation.machine.transact
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.neoforge.transfer.ResourceHandlerUtil
import net.neoforged.neoforge.transfer.item.ItemResource

/** Moves one cargo item every 15 ticks, or 9 on tier 2 power. Slot zero is the battery. */
class CargoMachine(pos: BlockPos, state: BlockState, val unloading: Boolean) :
    MachineBlockEntity(if (unloading) LogisticsMachines.UNLOADER.get() else LogisticsMachines.LOADER.get(), pos, state) {
    override val inventory = slots(batterySlot(), *Array(14) { MachineSlot(insert = if (unloading) null else { _ -> true }, extract = unloading) })
    override val energy = EnergyBuffer(gj(16000), gj(45), gj(45 * 2.5))
    override val energyUsage get() = energy.maxExtract
    override val energyInput = Face.LEFT
    override val batterySlot = 0
    override val menuType = if (unloading) LogisticsMachines.UNLOADER_MENU else LogisticsMachines.LOADER_MENU
    var locked by saved(false)

    override fun automationSlots(side: Direction?) = when {
        side != null && side == powerInputFace?.of(facing) -> emptyList()
        unloading -> CARGO_SLOTS
        else -> ALL_SLOTS
    }

    override fun isSlotLocked(slot: Int) = locked && slot in 1..14

    override fun dropInventory(level: Level, pos: BlockPos) {
        if (locked) for (slot in 1..14) inventory[slot] = ItemStack.EMPTY
        super.dropInventory(level, pos)
    }

    var cargoState by saved(CargoState.NO_TARGET.ordinal)
        private set
    val state get() = CargoState.entries[cargoState]

    override fun shouldUseEnergy() = !disabled

    private val pads = AdjacentPad()

    /** Target and status are only checked on transfer ticks; the status holds in between. */
    override fun tick() {
        if (ticks % (if (energy.poweredByTier > 1) 9 else 15) != 0L) return
        val target = level?.let { adjacentCargo(it, blockPos, pads) }
        cargoState = when {
            target == null -> CargoState.NO_TARGET
            target.cargo.containerSize == 0 -> CargoState.NO_INVENTORY
            unloading -> unload(target)
            else -> load(target)
        }.ordinal
    }

    private val transferNow get() = !disabled && hasEnoughEnergyToRun

    private fun load(target: CargoVehicle): CargoState {
        val slot = (1..14).firstOrNull { !inventory[it].isEmpty } ?: return if (target.cargoFull) CargoState.TARGET_FULL else CargoState.NO_ITEMS
        val offer = ItemResource.of(inventory[slot])
        val handler = target.handler
        if (simulate { ResourceHandlerUtil.insertStacking(handler, offer, 1, it) } < 1) return CargoState.TARGET_FULL
        if (transferNow) transact { tx -> inventory.extract(slot, offer, ResourceHandlerUtil.insertStacking(handler, offer, 1, tx), tx) }
        return if (target.cargoFull) CargoState.TARGET_FULL else CargoState.ACTIVE
    }

    private fun unload(target: CargoVehicle): CargoState {
        val slot = (0 until target.cargo.containerSize).firstOrNull { !target.cargo.getItem(it).isEmpty } ?: return CargoState.TARGET_EMPTY
        val offer = target.cargo.getItem(slot).copyWithCount(1)
        if (!inventory.fits(1..14, offer)) return CargoState.FULL
        if (transferNow) inventory.output(1..14, target.cargo.removeItem(slot, 1))
        return if (target.cargo.isEmpty) CargoState.TARGET_EMPTY else CargoState.ACTIVE
    }

    /** Also usable by abandoned-base generation to fill the cargo slots. */
    fun addCargo(stack: ItemStack, simulate: Boolean = false) = inventory.output(1..14, stack, simulate)

    fun statusText() = status(gui("status.active"), when (state) {
        CargoState.ACTIVE -> null
        CargoState.NO_TARGET -> logisticsGui(if (unloading) "notargetunload" else "notargetload")
        else -> logisticsGui(state.key)
    })
}

private val CARGO_SLOTS = (1..14).toList()
private val ALL_SLOTS = (0..14).toList()

enum class CargoState(val key: String) {
    ACTIVE("active"), NO_TARGET("notargetload"), NO_INVENTORY("noinvtarget"), NO_ITEMS("noitems"),
    TARGET_FULL("targetfull"), TARGET_EMPTY("targetempty"), FULL("full");
}

internal fun logisticsGui(key: String) = gui("logistics.$key")
