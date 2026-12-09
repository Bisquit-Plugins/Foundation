package host.bisquit.foundation.gsmachine

import host.bisquit.foundation.content.gs.blocks.ActivePadBlock
import host.bisquit.foundation.content.gs.blocks.StorageModuleBlock
import host.bisquit.foundation.energy.EnergyBuffer
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.machine.*
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.AABB
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.transfer.ResourceHandler
import net.neoforged.neoforge.transfer.access.ItemAccess
import net.neoforged.neoforge.transfer.item.ItemResource
import net.neoforged.neoforge.transfer.item.PlayerInventoryWrapper

object GsUtility : MachineFamily() {
    val STORAGE = blockEntity("modern_storage_module", ::ModernStorageBlockEntity)
    val PAD = blockEntity("energy_pad", ::EnergyPadBlockEntity)
    val STORAGE_MENU = menu<ModernStorageBlockEntity>("modern_storage_module") {
        slot(0, 23, 24)
        slot(1, 23, 48)
        playerInventory(99)
        hotbarAt(156)
    }
}

class ModernStorageBlockEntity(pos: BlockPos, state: BlockState) : MachineBlockEntity(GsUtility.STORAGE.get(), pos, state) {
    override val energy = EnergyBuffer(gj(5_500_000), gj(2000))
    override val energyInput = Face.LEFT
    override val energyOutput = Face.RIGHT
    override val inventory = slots(MachineSlot(::holdsEnergy, insert = null, limit = 1), MachineSlot(::holdsEnergy, insert = null, limit = 1))
    override val menuType = GsUtility.STORAGE_MENU

    override fun tick() {
        charge(0, energy.maxExtract)
        discharge(1)
        val fill = ((energy.stored + gj(49)).toLong() * 16 / energy.capacity).toInt().coerceIn(0, 16)
        if (fill != blockState.getValue(StorageModuleBlock.FILL)) {
            level?.setBlock(worldPosition, blockState.setValue(StorageModuleBlock.FILL, fill), Block.UPDATE_CLIENTS)
        }
    }
}

/** Charges one armor item and one carried item per player, charging 350 gJ for a 200 gJ machine draw per item. */
class EnergyPadBlockEntity(pos: BlockPos, state: BlockState) : MachineBlockEntity(GsUtility.PAD.get(), pos, state) {
    override val energy = EnergyBuffer(gj(15000), 0, gj(500))
    override val energyInput = Face.BOTTOM
    override val inventory = slots(MachineSlot(insert = null))

    fun chargeStanding(entity: LivingEntity): Boolean {
        if (entity !is Player || disabled || redstoneOff || energy.stored <= gj(200)) return false
        val inventory = PlayerInventoryWrapper.of(entity)
        var charged = chargeFirst(inventory.armorSlots)
        charged = chargeFirst(inventory.mainSlots) || charged
        return charged
    }

    private fun chargeFirst(slots: ResourceHandler<ItemResource>): Boolean {
        for (index in 0 until slots.size()) {
            if (slots.getResource(index).isEmpty) continue
            val receiver = ItemAccess.forHandlerIndexStrict(slots, index).getCapability(Capabilities.Energy.ITEM) ?: continue
            if (transact { receiver.insert(gj(350), it) } <= 0) continue
            energy.stored -= gj(200)
            return true
        }
        return false
    }

    override fun tick() {
        val level = level ?: return
        var active = false
        if (!disabled && energy.stored > 0 && !redstoneOff) for (entity in level.getEntitiesOfClass(Player::class.java, AABB(worldPosition))) {
            active = true
            chargeStanding(entity)
        }
        if (active != blockState.getValue(ActivePadBlock.ACTIVE)) {
            level.setBlock(worldPosition, blockState.setValue(ActivePadBlock.ACTIVE, active), Block.UPDATE_CLIENTS)
        }
    }
}
