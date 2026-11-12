package host.bisquit.space.oxygen

import host.bisquit.space.BisquitSpace
import host.bisquit.space.energy.EnergyBuffer
import host.bisquit.space.energy.gj
import host.bisquit.space.machine.Face
import host.bisquit.space.machine.MachineSlot
import host.bisquit.space.machine.batterySlot
import host.bisquit.space.machine.gui
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.level.block.state.BlockState

class OxygenSealer(pos: BlockPos, state: BlockState) : OxygenMachine(OxygenMachines.SEALER.get(), pos, state, 10000) {
    override val energy = EnergyBuffer(gj(32000), gj(20), gj(25))
    override val energyInput = Face.LEFT
    override val energyUsage get() = gj(if (thermal) 20 else 5)
    override val batterySlot = 0
    override val redstoneControl = false
    override val inventory = slots(oxygenBatterySlot(), supplySlot(),
        MachineSlot({ BuiltInRegistries.ITEM.getKey(it.item) == BisquitSpace.id("ambient_thermal_controller") }, insert = null, limit = 1))
    override val menuType = OxygenMachines.SEALER_MENU

    override fun automationSlots(side: Direction?) = listOf(0, 1)
    var sealed by saved(false)
    var checking by saved(true)
    var cooldown by saved(126)
    var roomSize by saved(0)
    var ventBlocked by saved(false)
    val oxygenUse get() = if (sealed) 2 else 12
    val thermal get() = !inventory[2].isEmpty && !disabled
    val available get() = !isRemoved && !disabled && hasEnoughEnergyToRun && oxygen >= oxygenUse && !ventBlocked
    internal var room: SealedRoom? = null
    var leakTrace = emptyList<BlockPos>()
        internal set

    override fun shouldUseEnergy() = !disabled && oxygen > oxygenUse

    override fun beforeTick() {
        supply(1, 30)
        energy.maxReceive = gj(if (thermal) 50 else 25)
    }

    override fun tick() {
        val world = level ?: return
        ventBlocked = SealableBlocks.seals(world, blockPos.above(), Direction.DOWN)
        if (hasEnoughEnergyToRun && !disabled) useOxygen(oxygenUse)
        RoomSealing.update(this)
    }

    fun oxygenStatus() = when {
        ventBlocked -> gui("oxygen.vent_blocked")
        disabled -> gui("oxygen.disabled")
        energy.stored < energyUsage -> gui("status.missing_power")
        oxygen < oxygenUse -> gui("oxygen.missing_oxygen")
        checking -> gui("oxygen.checking")
        sealed -> gui("oxygen.sealed")
        cooldown > 0 && roomSize == 0 -> gui("oxygen.check_pending")
        else -> gui("oxygen.unsealed")
    }

    override fun onLoad() {
        super.onLoad()
        RoomSealing.add(this)
    }

    override fun setRemoved() {
        RoomSealing.remove(this)
        super.setRemoved()
    }

    override fun onChunkUnloaded() {
        RoomSealing.remove(this)
        super.onChunkUnloaded()
    }

    companion object { const val BLOCK_BUDGET = 1250 }
}
