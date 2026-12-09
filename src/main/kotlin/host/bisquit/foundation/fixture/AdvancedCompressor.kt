package host.bisquit.foundation.fixture

import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.core.registry.ModSounds
import host.bisquit.foundation.energy.EnergyBuffer
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.machine.*
import host.bisquit.foundation.machine.compressor.CompressingGrid
import host.bisquit.foundation.machine.compressor.Compressors
import host.bisquit.foundation.machine.compressor.ShapedCompressingRecipe
import host.bisquit.foundation.machine.compressor.ShapelessCompressingRecipe
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundSource
import net.minecraft.world.Containers
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.state.BlockState
import kotlin.jvm.optionals.getOrNull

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

/**
 * The advanced compressor uses the same twelve slots and power as the electric tier, with a 120-tick base cycle. Automation
 * takes outputs from below and fills the battery and grid from every other side, spreading repeated ingredients evenly.
 */
class AdvancedCompressor(pos: BlockPos, state: BlockState) : MachineBlockEntity(FixtureMachines.COMPRESSOR.get(), pos, state) {
    private val grid = CompressingGrid(this, 3)
    override val energy = EnergyBuffer(gj(16000), gj(if (AdminConfig.hardMode.get()) 90 else 75))
    override val energyInput = Face.LEFT
    override val energyUsage get() = energy.maxExtract
    override val batterySlot = 0
    override val tier = 3
    override val inventory = slots(batterySlot(), outputSlot(), outputSlot(),
        *List(9) { index -> MachineSlot(insert = { acceptsInput(index, it) && evenlyFilled(index + 3) }) }.toTypedArray())
    override val menuType = FixtureMachines.COMPRESSOR_MENU
    var progress by saved(0)
    var processTime by saved(120 / 3)

    override fun automationSlots(side: Direction?) = when (side) {
        null -> inventory.indices
        Direction.DOWN -> OUTPUTS
        else -> INPUTS
    }

    override fun inventoryChanged(slot: Int) = grid.changed(slot)
    override fun shouldUseEnergy() = progress > 0

    override fun tick() {
        if (!hasEnoughEnergyToRun || !canCompress()) {
            progress = 0
            return
        }
        processTime = 120 / (1 + energy.poweredByTier * 2)
        if (++progress < processTime) return
        progress = 0
        level?.let { it.playSound(null, worldPosition, ModSounds.PLAYER_UNLOCKCHEST.get(), SoundSource.BLOCKS, 0.23f, it.random.nextFloat() * 0.1f + 9.5f) }
        for (slot in OUTPUTS.sortedBy { inventory[it].count }) {
            val output = grid.result()
            if (!canCompress()) continue
            val remaining = inventory.output(listOf(slot), output)
            if (!remaining.isEmpty) level?.let { Containers.dropItemStack(it, worldPosition.x.toDouble(), worldPosition.y.toDouble(),
                worldPosition.z.toDouble(), remaining) }
            grid.consume()
        }
    }

    private fun canCompress(): Boolean {
        val result = grid.result()
        if (result.isEmpty || OUTPUTS.any { !inventory[it].isEmpty && !ItemStack.isSameItem(inventory[it], result) }) return false
        return OUTPUTS.minOf { inventory[it].count } + result.count <= minOf(64, result.maxStackSize)
    }

    /** No other grid slot holds fewer of the item already in [slot], so automation tops up the emptiest one first. */
    private fun evenlyFilled(slot: Int): Boolean =
        GRID.none { it != slot && ItemStack.isSameItem(inventory[it], inventory[slot]) && inventory[it].count < inventory[slot].count }

    private fun acceptsInput(index: Int, stack: ItemStack): Boolean {
        if (!grid.result().isEmpty) return !inventory[index + 3].isEmpty && ItemStack.isSameItem(inventory[index + 3], stack)
        val world = level as? ServerLevel ?: return false
        for (holder in world.recipeAccess().recipeMap().byType(Compressors.COMPRESSING.get())) {
            when (val recipe = holder.value()) {
                is ShapedCompressingRecipe -> {
                    val cells = recipe.pattern.ingredients()
                    fun takes(cell: Int) = cells.getOrNull(cell)?.getOrNull()?.test(stack) == true
                    if (!takes(index)) continue
                    val other = cells.indices.firstOrNull { it != index && takes(it) } ?: return true
                    val current = inventory[index + 3]
                    val paired = inventory[other + 3]
                    return current.isEmpty || !paired.isEmpty && current.count < paired.count
                }
                is ShapelessCompressingRecipe -> {
                    val matches = recipe.ingredients.count { it.test(stack) }
                    if (matches == 0) continue
                    if (matches == 1) return true
                    val filled = GRID.count { !inventory[it].isEmpty && ItemStack.isSameItem(inventory[it], stack) }
                    return if (filled < matches) inventory[index + 3].isEmpty else world.random.nextInt(matches) == 0
                }
            }
        }
        return false
    }

    private companion object {
        val OUTPUTS = listOf(1, 2)
        val GRID = 3..11
        val INPUTS = listOf(0) + GRID
    }
}
