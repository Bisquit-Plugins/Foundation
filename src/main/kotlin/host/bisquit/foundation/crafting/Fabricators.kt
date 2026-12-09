package host.bisquit.foundation.crafting

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.energy.EnergyBuffer
import host.bisquit.foundation.energy.TieredEnergy
import host.bisquit.foundation.energy.TieredSource
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.machine.Face
import host.bisquit.foundation.machine.MachineBlockEntity
import host.bisquit.foundation.machine.MachineFamily
import host.bisquit.foundation.machine.MachineMenu
import host.bisquit.foundation.machine.MachineSlot
import host.bisquit.foundation.machine.batterySlot
import host.bisquit.foundation.machine.inputSlot
import host.bisquit.foundation.machine.outputSlot
import host.bisquit.foundation.space.celestialBody
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.Containers
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import host.bisquit.foundation.recipe.recipesOf
import net.minecraft.world.item.crafting.RecipeManager
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.energy.IEnergyStorage
import net.neoforged.neoforge.items.IItemHandler

object Fabricators : MachineFamily() {
    val RECIPES = recipeType<CircuitFabricatingRecipe>("circuit_fabricating")
    val SERIALIZER = recipeSerializer("circuit_fabricating", CircuitFabricatingRecipe.CODEC, CircuitFabricatingRecipe.STREAM_CODEC)
    val BASIC = blockEntity("circuit_fabricator", { pos, state -> CircuitFabricatorBlockEntity(pos, state, false) })
    val ADVANCED = blockEntity("advanced_circuit_fabricator", { pos, state -> CircuitFabricatorBlockEntity(pos, state, true) })
    val BASIC_MENU = menu<CircuitFabricatorBlockEntity>("circuit_fabricator") { fabricatorSlots() }
    val ADVANCED_MENU = menu<CircuitFabricatorBlockEntity>("advanced_circuit_fabricator") { fabricatorSlots() }

    private fun MachineMenu<CircuitFabricatorBlockEntity>.fabricatorSlots() {
        slot(0, 6, 69)
        slot(1, 15, 17)
        slot(2, 74, 46)
        slot(3, 74, 64)
        slot(4, 122, 46)
        slot(5, 145, 20)
        slot(6, 152, 86)
        if (machine.advanced) repeat(4) { slot(7 + it, 177, 18 + 21 * it) }
        playerInventory(if (machine.advanced) 127 else 110)
    }
}

/** Both fabricators use the same five-input recipes. The advanced model accepts four speed or energy modules. */
class CircuitFabricatorBlockEntity(pos: BlockPos, state: BlockState, val advanced: Boolean) :
    MachineBlockEntity(if (advanced) Fabricators.ADVANCED.get() else Fabricators.BASIC.get(), pos, state) {
    override val energy = EnergyBuffer(gj(16000), gj(if (AdminConfig.hardMode.get()) 40 else 20),
        gj(if (advanced) { if (AdminConfig.hardMode.get()) 625 else 537.5 } else if (AdminConfig.hardMode.get()) 100 else 50))
    override val energyInput = Face.LEFT
    override val batterySlot: Int? = if (advanced) null else 0
    override val menuType = if (advanced) Fabricators.ADVANCED_MENU else Fabricators.BASIC_MENU
    override val inventory = slots(
        batterySlot(), *Array(5) { index -> inputSlot { accepts(index, it) } }, outputSlot(),
        *Array(if (advanced) 4 else 0) { MachineSlot(::isUpgrade, insert = null, limit = 1) },
    )
    var progress by saved(0)
    var processTime by saved(300)
    var drawGj by saved(if (AdminConfig.hardMode.get()) 40 else 20)
        private set
    val powerUsage get() = gj(drawGj)
    override val energyUsage get() = if (advanced) 0 else powerUsage
    private val recipes = RecipeManager.createCheck(Fabricators.RECIPES.get())
    private var matchedInputs = emptyList<ItemStack>()
    private var matchedRecipes: Collection<*>? = null
    private var matched: CircuitFabricatingRecipe? = null

    override fun shouldUseEnergy() = progress > 0

    /** Matching reads only each input's item and components, so the last match or miss holds until one of those changes. */
    private fun recipe(level: Level): CircuitFabricatingRecipe? {
        val source = level.recipeManager.recipes
        if (source === matchedRecipes && (1..5).all { ItemStack.isSameItemSameComponents(inventory[it], matchedInputs[it - 1]) }) return matched
        val inputs = (1..5).map { inventory[it] }
        matched = recipes.getRecipeFor(CircuitInput(inputs), level).orElse(null)?.value()
        matchedInputs = inputs.map { it.copyWithCount(1) }
        matchedRecipes = source
        return matched
    }

    override fun tick() {
        val level = level ?: return
        val powered = if (advanced) updatePower() else hasEnoughEnergyToRun
        val recipe = if (powered) recipe(level) else null
        if (recipe == null || !inventory.fits(OUTPUT, recipe.result)) {
            progress = 0
            return
        }
        val speed = upgrades(SPEED_MODULE)
        if (advanced) drawGj = if (AdminConfig.hardMode.get()) 90 + 40 * speed - 20 * upgrades(ENERGY_MODULE)
            else 75 + 35 * speed - 15 * upgrades(ENERGY_MODULE)
        processTime = 300 * 2 / (1 + energy.poweredByTier)
        progress += if (advanced) 2 + speed else 1
        if (progress < processTime) return
        progress = 0
        val result = recipe.result.copy()
        if (level.celestialBody?.value()?.environment?.zeroGravity == true) {
            result.count = when (BuiltInRegistries.ITEM.getKey(result.item).path) {
                "basic_wafer" -> 5
                "solar_wafer" -> 15
                in BASIC_ITEMS -> result.count * 2
                else -> result.count
            }
        }
        val excess = inventory.output(OUTPUT, result)
        if (!excess.isEmpty) Containers.dropItemStack(level, worldPosition.x.toDouble(), worldPosition.y.toDouble(), worldPosition.z.toDouble(), excess)
        (1..5).forEach { inventory.extractItem(it, 1, false) }
        level.playSound(null, worldPosition, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.3f, level.random.nextFloat() * 0.1f + 0.9f)
    }

    private fun accepts(index: Int, stack: ItemStack) = level?.recipeManager?.recipesOf(Fabricators.RECIPES.get())
        ?.any { it.value().inputs[index].test(stack) } == true

    private fun upgrades(module: Item) = if (advanced) (7..10).count { inventory[it].`is`(module) } else 0

    /** The upgrade-dependent draw also changes the battery and cable receive limit. The kit's buffer limits are fixed. */
    private fun updatePower(): Boolean {
        inventory[0].getCapability(Capabilities.EnergyStorage.ITEM)?.let { battery ->
            energy.receiveTiered(battery.extractEnergy(minOf(energy.space, gj(drawGj * 2.5)), false), false, (battery as? TieredSource)?.energyTier ?: 1)
        }
        val powered = energy.stored > powerUsage && !redstoneOff
        if (powered && progress > 0) energy.stored -= powerUsage
        else if (ticks % 10 == 0L) energy.stored -= gj(5)
        return powered
    }

    fun powerFor(side: Direction?): IEnergyStorage? {
        val storage = energyFor(side) ?: return null
        if (!advanced) return storage
        return object : IEnergyStorage by storage, TieredEnergy {
            override fun receiveEnergy(amount: Int, simulate: Boolean) = receiveTiered(amount, simulate, 1)
            override fun receiveTiered(amount: Int, simulate: Boolean, tier: Int) =
                energy.receiveTiered(minOf(amount, gj(drawGj * 2.5)), simulate, tier)
        }
    }

    fun sidedItems(side: Direction?): IItemHandler = object : IItemHandler {
        override fun getSlots() = inventory.slots
        override fun getStackInSlot(slot: Int) = inventory[slot]
        override fun getSlotLimit(slot: Int) = inventory.getSlotLimit(slot)
        override fun isItemValid(slot: Int, stack: ItemStack): Boolean {
            if (side == Direction.DOWN || slot > 5) return false
            val silicon = if (inventory[2].count > inventory[3].count) 3 else 2
            return (slot !in 2..3 || slot == silicon) && inventory.isItemValid(slot, stack)
        }
        override fun insertItem(slot: Int, stack: ItemStack, simulate: Boolean): ItemStack =
            if (isItemValid(slot, stack)) inventory.insertItem(slot, stack, simulate) else stack
        override fun extractItem(slot: Int, amount: Int, simulate: Boolean): ItemStack =
            if (slot == 6) inventory.extractItem(slot, amount, simulate) else ItemStack.EMPTY
    }

    private companion object {
        val OUTPUT = listOf(6)
        val BASIC_ITEMS = setOf("basic_wafer", "advanced_wafer", "solar_wafer")
        val SPEED_MODULE: Item by lazy { BuiltInRegistries.ITEM.getValue(Foundation.id("module_speed")) }
        val ENERGY_MODULE: Item by lazy { BuiltInRegistries.ITEM.getValue(Foundation.id("module_energy")) }
        fun isUpgrade(stack: ItemStack) = !stack.isEmpty && (stack.`is`(SPEED_MODULE) || stack.`is`(ENERGY_MODULE))
    }
}
