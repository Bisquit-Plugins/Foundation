package host.bisquit.foundation.oxygen

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.energy.EnergyBuffer
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.fluid.CanisterItem
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.machine.Face
import host.bisquit.foundation.machine.MachineBlockEntity
import host.bisquit.foundation.machine.MachineFamily
import host.bisquit.foundation.machine.MachineSlot
import host.bisquit.foundation.machine.gui
import host.bisquit.foundation.machine.holdsEnergy
import host.bisquit.foundation.player.GearSlot
import host.bisquit.foundation.space.Atmosphere
import host.bisquit.foundation.survival.Protection
import net.minecraft.core.BlockPos
import net.minecraft.core.HolderLookup
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.server.level.ServerLevel
import net.minecraft.tags.BlockTags
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.CropBlock
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction

object OxygenMachines : MachineFamily() {
    val COLLECTOR = blockEntity("oxygen_collector", ::OxygenCollector)
    val COMPRESSOR = blockEntity("oxygen_compressor", { pos, state -> OxygenProcessor(pos, state, false) })
    val DECOMPRESSOR = blockEntity("oxygen_decompressor", { pos, state -> OxygenProcessor(pos, state, true) })
    val STORAGE = blockEntity("oxygen_storage_module", { pos, state -> OxygenStorage(pos, state, false) })
    val ADVANCED_STORAGE = blockEntity("advanced_oxygen_storage_module", { pos, state -> OxygenStorage(pos, state, true) })
    val DISTRIBUTOR = blockEntity("oxygen_distributor", ::OxygenDistributor)
    val SEALER = blockEntity("oxygen_sealer", ::OxygenSealer)
    val AIR_LOCK = blockEntity("air_lock_controller", ::AirLockController)

    val COLLECTOR_MENU = menu<OxygenCollector>("oxygen_collector") { slot(0, 32, 22); playerInventory(99) }
    val PROCESSOR_MENU = menu<OxygenProcessor>("oxygen_compressor") {
        slot(0, 133, 66)
        slot(1, if (machine.decompress) 32 else 47, 22)
        if (!machine.decompress) slot(2, 17, 22)
        playerInventory(99)
    }
    val STORAGE_MENU = menu<OxygenStorage>("oxygen_storage_module") { slot(0, 17, 22); playerInventory(if (machine.advanced) 97 else 84) }
    val DISTRIBUTOR_MENU = menu<OxygenDistributor>("oxygen_distributor") { slot(0, 47, 22); slot(1, 17, 22); playerInventory(99) }
    val SEALER_MENU = menu<OxygenSealer>("oxygen_sealer") { slot(0, 33, 22); slot(1, 10, 22); slot(2, 56, 22); playerInventory(119) }
    val AIR_LOCK_MENU = menu<AirLockController>("air_lock_controller") {}
}

/** Oxygen is measured in mB, with the same units used by tank-item durability. */
abstract class OxygenMachine(type: BlockEntityType<*>, pos: BlockPos, state: BlockState, capacity: Int) : MachineBlockEntity(type, pos, state) {
    final override val fluidTank = tank(capacity) { it.fluid.isSame(SpaceFluids.OXYGEN.source.get()) }
    override val fluidInputs = setOf(Face.RIGHT)
    val oxygen get() = fluidTank.fluidAmount

    protected fun addOxygen(amount: Int) = fluidTank.fill(FluidStack(SpaceFluids.OXYGEN.source, amount), FluidAction.EXECUTE)
    protected fun useOxygen(amount: Int) = fluidTank.drain(amount, FluidAction.EXECUTE).amount

    protected fun supply(slot: Int, rate: Int) {
        val inventory = inventory ?: return
        val stack = inventory[slot]
        val amount = minOf(rate, fluidTank.space)
        if (amount <= 0 || stack.isEmpty) return
        if (stack.`is`(Protection.INFINITE_OXYGEN)) {
            addOxygen(amount)
            return
        }
        val handler = stack.getCapability(Capabilities.FluidHandler.ITEM) ?: return
        val liquid = handler.drain(FluidStack(SpaceFluids.LIQUID_OXYGEN.source, (amount * LOX_RATIO).toInt()), FluidAction.EXECUTE)
        if (!liquid.isEmpty) {
            addOxygen((liquid.amount / LOX_RATIO).toInt())
            inventory[slot] = handler.container
        }
    }

    companion object {
        private const val LOX_RATIO = 5f / 54f
        fun isTank(stack: ItemStack) = GearSlot.LEFT_TANK.accepts(stack) && stack.isDamageableItem && !stack.`is`(Protection.INFINITE_OXYGEN)
        fun isSupply(stack: ItemStack): Boolean {
            val item = stack.item
            return stack.`is`(Protection.INFINITE_OXYGEN) || item is CanisterItem && item.fluid === SpaceFluids.LIQUID_OXYGEN
        }
        fun supplySlot() = MachineSlot(::isSupply, insert = { isSupply(it) && !emptySupply(it) }, extract = true, limit = 1, canExtract = ::emptySupply)
        private fun emptySupply(stack: ItemStack) = stack.getCapability(Capabilities.FluidHandler.ITEM)?.let { handler ->
            (0 until handler.tanks).all { handler.getFluidInTank(it).isEmpty }
        } == true
        fun oxygenBatterySlot() = MachineSlot(::holdsEnergy,
            insert = { (it.getCapability(Capabilities.EnergyStorage.ITEM)?.energyStored ?: 0) > 0 },
            extract = true, limit = 1,
            canExtract = { it.getCapability(Capabilities.EnergyStorage.ITEM)?.energyStored == 0 })
    }
}

class OxygenCollector(pos: BlockPos, state: BlockState) : OxygenMachine(OxygenMachines.COLLECTOR.get(), pos, state, 6000) {
    override val energy = EnergyBuffer(gj(16000), gj(10))
    override val energyInput = Face.LEFT
    override val energyUsage get() = energy.maxExtract
    override val batterySlot = 0
    override val redstoneControl = false
    override val inventory = slots(MachineSlot(::holdsEnergy, extract = true))
    override val fluidInputs = emptySet<Face>()
    override val fluidOutputs = setOf(Face.RIGHT)
    override val fluidOutputRate = 500
    override val menuType = OxygenMachines.COLLECTOR_MENU
    var collected by saved(0f)
    var areaVisible by saved(false)

    override fun shouldUseEnergy() = oxygen > 0 && fluidTank.space > 0

    override fun tick() {
        val world = level ?: return
        if (world.random.nextInt(10) != 0) return
        if (!hasEnoughEnergyToRun) {
            collected = 0f
            return
        }
        if (fluidTank.space <= 0) return
        val atmosphere = world.environment?.atmosphere
        val amount = if (atmosphere == null || Atmosphere.Gas.OXYGEN in atmosphere.gases) 93 else plantOxygen()
        collected = amount / 10f
        addOxygen(amount)
    }

    internal fun plantOxygen(): Int {
        val world = level as? ServerLevel ?: return 0
        var plants = 0
        forEachLoadedBlock(world, worldPosition.offset(-REACH, -REACH, -REACH), worldPosition.offset(REACH, REACH, REACH), {
            it.`is`(BlockTags.LEAVES) || it.`is`(BlockTags.CROPS) || it.block is CropBlock
        }) { plants++ }
        return (plants * .75f).toInt()
    }

    fun oxygenStatus() = status(gui("status.active"), if (collected == 0f) gui("oxygen.missing_leaves") else null)

    override fun getUpdateTag(registries: HolderLookup.Provider) = super.getUpdateTag(registries).apply { putBoolean("areaVisible", areaVisible) }

    companion object { const val REACH = 5 }
}

class OxygenStorage(pos: BlockPos, state: BlockState, val advanced: Boolean) :
    OxygenMachine(if (advanced) OxygenMachines.ADVANCED_STORAGE.get() else OxygenMachines.STORAGE.get(), pos, state, if (advanced) 240000 else 60000) {
    private var sideConfiguration by saved(0)
    override val fluidInputs get() = setOf(Face.HORIZONTAL_PAIRS[sideConfiguration].first)
    override val fluidOutputs get() = setOf(Face.HORIZONTAL_PAIRS[sideConfiguration].second)
    override val fluidOutputRate = if (advanced) 600 else 500
    override val inventory = slots(supplySlot())
    override val menuType = OxygenMachines.STORAGE_MENU

    override fun cyclePowerSides() {
        sideConfiguration = (sideConfiguration + 1) % Face.HORIZONTAL_PAIRS.size
        level?.invalidateCapabilities(blockPos)
        level?.sendBlockUpdated(blockPos, blockState, blockState, 2)
    }

    override fun tick() {
        supply(0, 100)
        val fill = (oxygen.toLong() * 16 / (fluidTank.capacity - 40)).toInt().coerceIn(0, 16)
        if (blockState.getValue(OxygenStorageBlock.FILL) != fill) {
            level?.setBlock(worldPosition, blockState.setValue(OxygenStorageBlock.FILL, fill), 2)
        }
    }

}

/** Fills tanks by two units a tick, or with [decompress] recovers one unit a tick. */
class OxygenProcessor(pos: BlockPos, state: BlockState, val decompress: Boolean) :
    OxygenMachine(if (decompress) OxygenMachines.DECOMPRESSOR.get() else OxygenMachines.COMPRESSOR.get(), pos, state, 1200) {
    override val energy = EnergyBuffer(gj(16000), gj(if (decompress) 10 else 15))
    override val energyInput = Face.LEFT
    override val energyUsage get() = energy.maxExtract
    override val batterySlot = 1
    override val inventory = if (decompress) slots(tankSlot(), oxygenBatterySlot()) else slots(tankSlot(), oxygenBatterySlot(), supplySlot())
    override val fluidInputs = if (decompress) emptySet() else setOf(Face.RIGHT)
    override val fluidOutputs = if (decompress) setOf(Face.RIGHT) else emptySet()
    override val fluidOutputRate = if (decompress) 100 else 0
    override val menuType = OxygenMachines.PROCESSOR_MENU

    private fun tankSlot() = MachineSlot(
        mayPlace = { isTank(it) || decompress && it.`is`(Protection.INFINITE_OXYGEN) },
        insert = { if (decompress) isTank(it) && it.damageValue < it.maxDamage else isTank(it) && it.damageValue > 1 },
        extract = true, limit = 1,
        canExtract = { isTank(it) && if (decompress) it.damageValue == it.maxDamage else it.damageValue == 0 },
    )

    private fun canTransfer(): Boolean {
        val stack = inventory[0]
        return if (decompress) fluidTank.space > 0 && (isTank(stack) && stack.damageValue < stack.maxDamage || stack.`is`(Protection.INFINITE_OXYGEN))
        else oxygen > 0 && isTank(stack) && stack.damageValue > 0
    }

    private var usingEnergy = false
    override fun shouldUseEnergy() = usingEnergy

    override fun beforeTick() {
        if (!decompress) supply(2, 40)
    }

    override fun tick() {
        usingEnergy = false
        if (!hasEnoughEnergyToRun || !canTransfer()) return
        usingEnergy = true
        val stack = inventory[0].copy()
        if (decompress) {
            if (!stack.`is`(Protection.INFINITE_OXYGEN)) stack.damageValue += 1
            addOxygen(1)
        } else {
            val transferred = minOf(2, oxygen, stack.damageValue)
            stack.damageValue -= transferred
            useOxygen(transferred)
        }
        inventory[0] = stack
    }

    fun oxygenStatus() = status(gui("status.active"), when {
        inventory[0].isEmpty -> gui("oxygen.missing_tank")
        !decompress && inventory[0].damageValue == 0 -> gui("oxygen.tank_full")
        decompress && !canTransfer() -> gui("oxygen.tank_empty")
        !decompress && oxygen == 0 -> gui("oxygen.missing_oxygen")
        else -> null
    })
}

internal fun oxygenBlock(id: String) = BuiltInRegistries.BLOCK.getValue(Foundation.id(id))
