package host.bisquit.foundation.fixture

import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.recipe.recipesOf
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
import net.minecraft.sounds.SoundSource
import net.minecraft.world.Containers
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.neoforge.items.IItemHandler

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
    override val energy = EnergyBuffer(gj(16000), gj(if (AdminConfig.hardMode.get()) 90 else 75))
    override val energyInput = Face.LEFT
    override val energyUsage get() = energy.maxExtract
    override val batterySlot = 0
    override val tier = 3
    override val inventory = slots(batterySlot(), outputSlot(), outputSlot(),
        *List(9) { index -> MachineSlot(insert = { acceptsInput(index, it) }) }.toTypedArray())
    override val menuType = FixtureMachines.COMPRESSOR_MENU
    var progress by saved(0)
    var processTime by saved(120 / 3)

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

    private fun acceptsInput(index: Int, stack: ItemStack): Boolean {
        if (!grid.result().isEmpty) return !inventory[index + 3].isEmpty && ItemStack.isSameItem(inventory[index + 3], stack)
        val world = level ?: return false
        for (holder in world.recipeManager.recipesOf(Compressors.COMPRESSING.get())) {
            val recipe = holder.value()
            val ingredients = recipe.ingredients
            when (recipe) {
                is ShapedCompressingRecipe -> if (ingredients.getOrNull(index)?.test(stack) == true) {
                    val other = ingredients.indices.firstOrNull { it != index && ingredients[it].test(stack) } ?: return true
                    val current = inventory[index + 3]
                    val paired = inventory[other + 3]
                    return current.isEmpty || !paired.isEmpty && current.count < paired.count
                }
                is ShapelessCompressingRecipe -> {
                    val matches = ingredients.count { it.test(stack) }
                    if (matches == 0) continue
                    if (matches == 1) return true
                    val filled = (3..11).count { !inventory[it].isEmpty && ItemStack.isSameItem(inventory[it], stack) }
                    return if (filled < matches) inventory[index + 3].isEmpty else world.random.nextInt(matches) == 0
                }
            }
        }
        return false
    }

    fun sidedItems(side: Direction?): IItemHandler {
        val items = inventory.automation
        if (side == null) return items
        val output = side == Direction.DOWN
        return object : IItemHandler {
            private fun index(slot: Int) = if (output) slot + 1 else if (slot == 0) 0 else slot + 2
            override fun getSlots() = if (output) 2 else 10
            override fun getStackInSlot(slot: Int): ItemStack = items.getStackInSlot(index(slot))
            override fun getSlotLimit(slot: Int) = items.getSlotLimit(index(slot))
            override fun isItemValid(slot: Int, stack: ItemStack) = !output && items.isItemValid(index(slot), stack) &&
                (slot == 0 || (3..11).none { it != index(slot) && ItemStack.isSameItem(inventory[it],
                    inventory[index(slot)]) && inventory[it].count < inventory[index(slot)].count })
            override fun insertItem(slot: Int, stack: ItemStack, simulate: Boolean) =
                if (isItemValid(slot, stack)) items.insertItem(index(slot), stack, simulate) else stack
            override fun extractItem(slot: Int, amount: Int, simulate: Boolean): ItemStack =
                if (output) items.extractItem(index(slot), amount, simulate) else ItemStack.EMPTY
        }
    }

    private companion object { val OUTPUTS = listOf(1, 2) }
}
