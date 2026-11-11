package host.bisquit.space.fixture

import host.bisquit.space.energy.EnergyBuffer
import host.bisquit.space.energy.gj
import host.bisquit.space.core.registry.ModSounds
import host.bisquit.space.machine.*
import host.bisquit.space.machine.compressor.CompressingGrid
import net.minecraft.core.BlockPos
import net.minecraft.sounds.SoundSource
import net.minecraft.world.level.block.state.BlockState

object FixtureMachines : MachineFamily() {
    val COMPRESSOR = blockEntity("advanced_compressor", ::AdvancedCompressor)
    val DISH = blockEntity("communications_dish", ::DishBlockEntity)
    val COMPRESSOR_MENU = menu<AdvancedCompressor>("advanced_compressor") {
        slot(0, 55, 75)
        grid(3, 19, 18)
        slot(1, 138, 30)
        slot(2, 138, 48)
        playerInventory(117)
    }
}

/** The advanced compressor uses the same twelve slots and power as the electric tier, with a 120-tick base cycle. */
class AdvancedCompressor(pos: BlockPos, state: BlockState) : MachineBlockEntity(FixtureMachines.COMPRESSOR.get(), pos, state) {
    private val grid = CompressingGrid(this, 3)
    override val energy = EnergyBuffer(gj(16000), gj(75))
    override val energyInput = Face.LEFT
    override val energyUsage get() = energy.maxExtract
    override val batterySlot = 0
    override val tier = 3
    override val inventory = slots(batterySlot(), outputSlot(), outputSlot(), *grid.slotRules().toTypedArray())
    override val menuType = FixtureMachines.COMPRESSOR_MENU
    var progress by saved(0)
    var processTime by saved(120 / 3)

    override fun inventoryChanged(slot: Int) = grid.changed(slot)
    override fun shouldUseEnergy() = progress > 0

    override fun tick() {
        val result = grid.result()
        if (!hasEnoughEnergyToRun || result.isEmpty || OUTPUTS.none { inventory.fits(listOf(it), result) }) {
            progress = 0
            return
        }
        processTime = 120 / (1 + energy.poweredByTier * 2)
        if (++progress < processTime) return
        progress = 0
        level?.let { it.playSound(null, worldPosition, ModSounds.PLAYER_UNLOCKCHEST.get(), SoundSource.BLOCKS, 0.23f, it.random.nextFloat() * 0.1f + 9.5f) }
        for (slot in OUTPUTS.sortedBy { inventory[it].count }) {
            val output = grid.result()
            if (output.isEmpty || !inventory.fits(listOf(slot), output)) continue
            inventory.output(listOf(slot), output)
            grid.consume()
        }
    }

    private companion object { val OUTPUTS = listOf(1, 2) }
}
