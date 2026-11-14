package host.bisquit.foundation.machine.compressor

import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.admin.ChallengeRecipes
import host.bisquit.foundation.energy.EnergyBuffer
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.machine.Face
import host.bisquit.foundation.machine.MachineBlockEntity
import host.bisquit.foundation.machine.MachineFamily
import host.bisquit.foundation.machine.MachineInventory
import host.bisquit.foundation.machine.MachineSlot
import host.bisquit.foundation.machine.batterySlot
import host.bisquit.foundation.machine.inputSlot
import host.bisquit.foundation.machine.outputSlot
import host.bisquit.foundation.recipe.recipesOf
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.CraftingInput
import net.minecraft.world.item.crafting.Ingredient
import net.minecraft.world.item.crafting.RecipeManager
import net.minecraft.world.item.crafting.RecipeType
import net.minecraft.world.level.block.state.BlockState

object Compressors : MachineFamily() {
    val COMPRESSING = recipeType<CompressingRecipe>("compressing")
    val SHAPED = recipeSerializer("compressing_shaped", ShapedCompressingRecipe.CODEC, ShapedCompressingRecipe.STREAM_CODEC)
    val SHAPELESS = recipeSerializer("compressing_shapeless", ShapelessCompressingRecipe.CODEC, ShapelessCompressingRecipe.STREAM_CODEC)

    val COMPRESSOR = blockEntity("compressor", ::CompressorBlockEntity)
    val ELECTRIC_COMPRESSOR = blockEntity("electric_compressor", ::ElectricCompressorBlockEntity)
    val COMPRESSOR_MENU = menu<CompressorBlockEntity>("compressor") {
        slot(0, 55, 75)
        grid(2, 19, 18)
        slot(1, 138, 38)
        playerInventory(110)
    }
    val ELECTRIC_COMPRESSOR_MENU = menu<ElectricCompressorBlockEntity>("electric_compressor") {
        slot(0, 55, 75)
        grid(3, 19, 18)
        slot(1, 138, 30)
        slot(2, 138, 48)
        playerInventory(117)
    }

    const val PROCESS_TIME = 200
}

/**
 * The 3x3 compressing grid of a compressor, slots [first] to [first] + 8 of its inventory. Players may put anything
 * in; automation only tops up the items already laid out, or with nothing to make, adds compressing ingredients.
 */
class CompressingGrid(private val machine: MachineBlockEntity, private val first: Int) {
    val slots = first until first + 9
    private val inventory: MachineInventory get() = checkNotNull(machine.inventory)
    private val recipes = RecipeManager.createCheck(Compressors.COMPRESSING.get())
    private var cached: ItemStack? = null
    private var cachedRecipes: RecipeManager? = null
    private var automation: List<Int>? = null
    private var ingredients: Ingredients? = null

    /** Which items some compressing recipe takes, for one set of loaded recipes. */
    private class Ingredients(val recipes: RecipeManager, val all: List<Ingredient>) {
        val byItem = HashMap<Item, Boolean>()
    }

    fun slotRules() = List(9) { MachineSlot(insert = { stack -> accepts(first + it, stack) }) }

    /** The grid slots automation may fill: one per distinct item, so inserted items spread over the recipe's layout. */
    fun automationSlots(electric: Boolean): List<Int> = automation ?: groupSlots(electric).also { automation = it }

    private fun groupSlots(electric: Boolean): List<Int> {
        val removed = mutableSetOf<Int>()
        for (slot in slots) {
            if (slot in removed || inventory[slot].isEmpty) continue
            val matching = slots.filter { it > slot && it !in removed && ItemStack.isSameItem(inventory[slot], inventory[it]) }
            if (electric) {
                val group = listOf(slot) + matching
                val lowest = group.minBy { inventory[it].count }
                removed += group.filter { it != lowest }
            } else {
                val other = matching.firstOrNull() ?: continue
                removed += if (inventory[other].count >= inventory[slot].count) other else slot
            }
        }
        return listOf(0) + slots.filter { it !in removed }
    }

    fun changed(slot: Int) {
        if (slot in slots) {
            cached = null
            automation = null
        }
    }

    /** What the grid makes now, or empty. */
    fun result(): ItemStack {
        val manager = machine.level?.recipeManager
        if (manager !== cachedRecipes) {
            cachedRecipes = manager
            cached = null
        }
        return cached ?: find().also { cached = it }
    }

    /** Uses up one of every item in the grid, leaving containers such as empty buckets behind. */
    fun consume() {
        for (slot in slots) {
            val stack = inventory[slot]
            if (stack.isEmpty) continue
            val remainder = stack.craftingRemainingItem
            inventory[slot] = if (stack.count == 1 && !remainder.isEmpty) remainder else stack.copyWithCount(stack.count - 1)
        }
    }

    private fun find(): ItemStack {
        val level = machine.level ?: return ItemStack.EMPTY
        val input = CraftingInput.of(3, 3, slots.map { inventory[it] })
        ChallengeRecipes.find(input, level).takeUnless(ItemStack::isEmpty)?.let { return it }
        return recipes.getRecipeFor(input, level).map { it.value().assemble(input, level.registryAccess()) }.orElse(ItemStack.EMPTY)
    }

    private fun accepts(slot: Int, stack: ItemStack): Boolean {
        if (!result().isEmpty) return ItemStack.isSameItemSameComponents(inventory[slot], stack)
        val manager = machine.level?.recipeManager ?: return false
        val known = ingredients?.takeIf { it.recipes === manager }
            ?: Ingredients(manager, manager.recipesOf(Compressors.COMPRESSING.get()).flatMap { it.value().ingredients }).also { ingredients = it }
        val simple = stack.componentsPatch.isEmpty
        if (simple) known.byItem[stack.item]?.let { return it }
        return known.all.any { it.test(stack) }.also { if (simple) known.byItem[stack.item] = it }
    }
}

/** The fuel compressor: burns furnace fuel and makes one result every 10 seconds. */
class CompressorBlockEntity(pos: BlockPos, state: BlockState) : MachineBlockEntity(Compressors.COMPRESSOR.get(), pos, state) {
    private val grid = CompressingGrid(this, 2)
    override val inventory = slots(inputSlot { it.getBurnTime(RecipeType.SMELTING) > 0 }, outputSlot(), *grid.slotRules().toTypedArray())
    override val menuType = Compressors.COMPRESSOR_MENU

    override fun automationSlots(side: Direction?) = if (side == Direction.DOWN) OUTPUT else grid.automationSlots(electric = false)

    var progress by saved(0)
    var burnTime by saved(0)
    var burnDuration by saved(0)

    override fun inventoryChanged(slot: Int) = grid.changed(slot)

    override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.loadAdditional(tag, registries)
        grid.changed(grid.slots.first)
    }

    override fun tick() {
        if (burnTime > 0) burnTime--
        val canCompress = canCompress()
        if (burnTime == 0 && canCompress) burnFuel()
        if (burnTime > 0 && canCompress) {
            progress++
            if (progress % 40 == 0 && progress > Compressors.PROCESS_TIME / 2) {
                level?.let { it.playSound(null, worldPosition, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.3f, it.random.nextFloat() * 0.1f + 0.9f) }
            }
            if (progress >= Compressors.PROCESS_TIME) {
                progress = 0
                inventory.output(OUTPUT, grid.result())
                grid.consume()
            }
        } else {
            progress = 0
        }
    }

    private fun burnFuel() {
        val fuel = inventory[0]
        val time = fuel.getBurnTime(RecipeType.SMELTING)
        if (time <= 0) return
        burnTime = time
        burnDuration = time
        val remainder = fuel.craftingRemainingItem
        inventory[0] = if (fuel.count == 1 && !remainder.isEmpty) remainder else fuel.copyWithCount(fuel.count - 1)
    }

    private fun canCompress() = grid.result().let { !it.isEmpty && inventory.fits(OUTPUT, it) }

    private companion object {
        val OUTPUT = listOf(1)
    }
}

/**
 * The electric compressor: tier 2, powered from its left side, with two output slots it fills evenly. Each cycle
 * takes 200 / (1 + 2 × power tier) ticks and compresses once into each output while the grid still holds a recipe.
 */
class ElectricCompressorBlockEntity(pos: BlockPos, state: BlockState) : MachineBlockEntity(Compressors.ELECTRIC_COMPRESSOR.get(), pos, state) {
    private val grid = CompressingGrid(this, 3)
    override val energy = EnergyBuffer(gj(16000), gj(if (AdminConfig.hardMode.get()) 90 else 75))
    override val energyInput = Face.LEFT
    override val energyUsage get() = energy.maxExtract
    override val batterySlot = 0
    override val tier = 2
    override val inventory = slots(batterySlot(), outputSlot(), outputSlot(), *grid.slotRules().toTypedArray())
    override val menuType = Compressors.ELECTRIC_COMPRESSOR_MENU

    override fun automationSlots(side: Direction?) = if (side == Direction.DOWN) OUTPUTS else grid.automationSlots(electric = true)

    var progress by saved(0)
    var processTime by saved(Compressors.PROCESS_TIME / 3)

    override fun inventoryChanged(slot: Int) = grid.changed(slot)

    override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.loadAdditional(tag, registries)
        grid.changed(grid.slots.first)
    }

    override fun shouldUseEnergy() = progress > 0

    override fun tick() {
        if (!hasEnoughEnergyToRun || !canCompress()) {
            progress = 0
            return
        }
        progress++
        processTime = Compressors.PROCESS_TIME / (1 + energy.poweredByTier * 2)
        if (progress < processTime) return
        progress = 0
        level?.let { it.playSound(null, worldPosition, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.12f, it.random.nextFloat() * 0.1f + 0.5f) }
        for (slot in OUTPUTS.sortedBy { inventory[it].count }) {
            val result = grid.result()
            if (result.isEmpty || !inventory.fits(listOf(slot), result)) continue
            inventory.output(listOf(slot), result)
            grid.consume()
        }
    }

    private fun canCompress() = grid.result().let { result ->
        !result.isEmpty && OUTPUTS.all { inventory[it].isEmpty || ItemStack.isSameItem(inventory[it], result) } &&
            OUTPUTS.any { inventory.fits(listOf(it), result) }
    }

    private companion object {
        val OUTPUTS = listOf(1, 2)
    }
}
