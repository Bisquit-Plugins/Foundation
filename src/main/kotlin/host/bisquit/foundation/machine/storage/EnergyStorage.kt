package host.bisquit.foundation.machine.storage

import host.bisquit.foundation.energy.EnergyBuffer
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.machine.Face
import host.bisquit.foundation.machine.MachineBlock
import host.bisquit.foundation.machine.MachineBlockEntity
import host.bisquit.foundation.machine.MachineFamily
import host.bisquit.foundation.machine.MachineSlot
import host.bisquit.foundation.machine.holdsEnergy
import net.minecraft.core.BlockPos
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.IntegerProperty
import net.neoforged.neoforge.capabilities.Capabilities
import java.util.function.Supplier

object EnergyStorageMachines : MachineFamily() {
    val MODULE = blockEntity("energy_storage_module", { pos, state -> EnergyStorageBlockEntity(pos, state, cluster = false) })
    val CLUSTER = blockEntity("energy_storage_cluster", { pos, state -> EnergyStorageBlockEntity(pos, state, cluster = true) })
    val MENU = menu<EnergyStorageBlockEntity>("energy_storage_module") {
        slot(0, 33, 24)
        slot(1, 33, 48)
        playerInventory()
    }
}

/** An energy storage block, whose front shows how full it is in [FILL] steps. */
class EnergyStorageBlock(properties: Properties, entity: Supplier<out BlockEntityType<out MachineBlockEntity>>) : MachineBlock(properties, entity) {
    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        super.createBlockStateDefinition(builder)
        builder.add(FILL)
    }

    companion object {
        val FILL: IntegerProperty = IntegerProperty.create("fill", 0, 16)
    }
}

/**
 * The energy storage module, or with [cluster] the tier 2 cluster. Takes power on its right, sends it out on its
 * left, charges the item in slot 0 and drains the one in slot 1. A module drained at full output loses a little extra.
 */
class EnergyStorageBlockEntity(pos: BlockPos, state: BlockState, private val cluster: Boolean) :
    MachineBlockEntity(if (cluster) EnergyStorageMachines.CLUSTER.get() else EnergyStorageMachines.MODULE.get(), pos, state) {
    override val energy = if (cluster) EnergyBuffer(gj(2_500_000), gj(1800)) else EnergyBuffer(gj(500_000), gj(300))
    override val energyInput = Face.RIGHT
    override val energyOutput = Face.LEFT
    override val tier = if (cluster) 2 else 1
    override val inventory = slots(MachineSlot(::holdsEnergy, insert = null, limit = 1), MachineSlot(::holdsEnergy, insert = null, limit = 1))
    override val menuType = EnergyStorageMachines.MENU

    private var lastEnergy by saved(0)

    override fun insertionOrder(stack: ItemStack) =
        if ((stack.getCapability(Capabilities.EnergyStorage.ITEM)?.energyStored ?: 0) > 0) listOf(1, 0) else listOf(0, 1)

    override fun tick() {
        val now = energy.stored
        if (!cluster && lastEnergy - now > energy.maxExtract - 1) energy.stored -= gj(25)
        lastEnergy = now
        charge(0, if (cluster) energy.maxExtract * 5 / 2 else energy.maxExtract)
        discharge(1)
        val fill = ((energy.stored + gj(49)).toLong() * 16 / energy.capacity).toInt().coerceIn(0, 16)
        if (fill != blockState.getValue(EnergyStorageBlock.FILL)) {
            level?.setBlock(worldPosition, blockState.setValue(EnergyStorageBlock.FILL, fill), Block.UPDATE_CLIENTS)
        }
    }
}
