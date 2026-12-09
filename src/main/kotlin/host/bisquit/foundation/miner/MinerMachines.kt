package host.bisquit.foundation.miner

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.machine.MachineFamily
import host.bisquit.foundation.power.PowerPartBlockEntity
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.entity.BlockEntityType
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.registries.DeferredRegister

object MinerMachines : MachineFamily() {
    val types = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Foundation.ID)
    @Suppress("TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS")
    val BASE = types.register("miner_base") { ->
        BlockEntityType.Builder.of(::MinerBase, BuiltInRegistries.BLOCK.getValue(Foundation.id("miner_base_full"))).build(null)
    }
    val MENU = menu<MinerBase>("miner_base") {
        slot(0, 230, 108)
        grid(1, 8, 18, 12, 6)
        playerInventory(139)
    }

    fun base(level: Level, pos: BlockPos): MinerBase? = when (val entity = level.getBlockEntity(pos)) {
        is MinerBase -> entity
        is PowerPartBlockEntity -> entity.main?.takeIf(level::hasChunkAt)?.let { level.getBlockEntity(it) as? MinerBase }
        else -> null
    }

    /** The docking face is closed to pipes; the seven multiblock parts share their master's ports. */
    fun registerDockCapabilities(event: RegisterCapabilitiesEvent) {
        val blocks = arrayOf("miner_base_full", "multiblock_part").map { BuiltInRegistries.BLOCK.getValue(Foundation.id(it)) }.toTypedArray()
        event.registerBlock(Capabilities.EnergyStorage.BLOCK, { level, pos, _, _, side ->
            base(level, pos)?.takeIf { it.complete }?.let { if (side == null || side == it.facing.opposite) it.energy.input else null }
        }, *blocks)
        event.registerBlock(Capabilities.ItemHandler.BLOCK, { level, pos, _, _, side ->
            base(level, pos)?.takeIf { it.complete && side != it.facing }?.inventory?.automation
        }, *blocks)
    }
}
