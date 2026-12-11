package host.bisquit.foundation.machine.furnace

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.energy.EnergyBuffer
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.machine.Face
import host.bisquit.foundation.machine.MachineBlockEntity
import host.bisquit.foundation.machine.MachineFamily
import host.bisquit.foundation.machine.MachineMenu
import host.bisquit.foundation.machine.MachineSlot
import host.bisquit.foundation.machine.batterySlot
import host.bisquit.foundation.machine.holdsEnergy
import host.bisquit.foundation.machine.outputSlot
import com.mojang.serialization.Codec
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.util.Mth
import net.minecraft.world.entity.ExperienceOrb
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.crafting.AbstractCookingRecipe
import net.minecraft.world.item.crafting.Recipe
import net.minecraft.world.item.crafting.RecipeManager
import net.minecraft.world.item.crafting.RecipeType
import net.minecraft.world.item.crafting.SingleRecipeInput
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.neoforged.neoforge.common.Tags
import net.neoforged.neoforge.event.EventHooks

object Furnaces : MachineFamily() {
    val ELECTRIC_FURNACE = blockEntity("electric_furnace", { pos, state -> ElectricFurnaceBlockEntity(pos, state, arc = false) })
    val ARC_FURNACE = blockEntity("electric_arc_furnace", { pos, state -> ElectricFurnaceBlockEntity(pos, state, arc = true) })
    val ELECTRIC_FURNACE_MENU = menu<ElectricFurnaceBlockEntity>("electric_furnace") { furnaceSlots() }
    val ARC_FURNACE_MENU = menu<ElectricFurnaceBlockEntity>("electric_arc_furnace") {
        furnaceSlots()
    }

    private fun MachineMenu<ElectricFurnaceBlockEntity>.furnaceSlots() {
        slot(0, 8, 49)
        slot(1, 56, 25)
        slot(2, 109, 25) { player, stack -> machine.takeOutput(player, stack) }
        if (machine.arc) slot(3, 127, 25) { player, stack -> machine.takeOutput(player, stack) }
        playerInventory()
    }
}

/**
 * Smelts with vanilla smelting recipes on power from its left side, 50% faster than a furnace. The [arc] furnace is
 * tier 2: twice as fast again on tier 2 power, and it doubles ingots from ores and raw metal. Both turn burnable
 * wooden things that have no smelting recipe into carbon fragments.
 */
class ElectricFurnaceBlockEntity(pos: BlockPos, state: BlockState, val arc: Boolean) :
    MachineBlockEntity(if (arc) Furnaces.ARC_FURNACE.get() else Furnaces.ELECTRIC_FURNACE.get(), pos, state) {
    override val energy = if (arc) EnergyBuffer(gj(25000), gj(if (AdminConfig.hardMode.get()) 90 else 60)) else EnergyBuffer(gj(16000),
        gj(if (AdminConfig.hardMode.get()) 60 else 45))
    override val energyInput = Face.LEFT
    override val energyUsage get() = energy.maxExtract
    override val batterySlot = 0
    override val tier = if (arc) 2 else 1
    private val outputs = if (arc) listOf(2, 3) else listOf(2)
    override val inventory = slots(batterySlot(), MachineSlot(insert = { !result(it).isEmpty }), *Array(outputs.size) { outputSlot() })
    override val menuType = if (arc) Furnaces.ARC_FURNACE_MENU else Furnaces.ELECTRIC_FURNACE_MENU

    var progress by saved(0)
    var processTime by saved(if (arc) PROCESS_TIME / 2 else PROCESS_TIME)
    private var processing by saved(false)

    private val smelting = RecipeManager.createCheck(RecipeType.SMELTING)
    private val recipesUsed = mutableMapOf<ResourceKey<Recipe<*>>, Int>()
    private var cached: Cached? = null

    /** The last [result]: it depends only on the input's item and components, and on the loaded recipes. */
    private class Cached(val input: ItemStack, val recipes: RecipeManager, val result: ItemStack)

    override fun insertionOrder(stack: ItemStack) = when {
        holdsEnergy(stack) -> listOf(0)
        !result(stack).isEmpty -> listOf(1)
        else -> emptyList()
    }

    override fun shouldUseEnergy() = canProcess()

    override fun tick() {
        if (!canProcess()) {
            progress = 0
            processing = false
            return
        }
        if (hasEnoughEnergyToRun) {
            if (arc) {
                val nextTime = PROCESS_TIME / 2 / energy.poweredByTier
                if (processing || progress > 0) progress += nextTime - processTime
                processTime = nextTime
            }
            if (!processing && progress == 0) {
                processing = true
                return
            }
            processing = true
            if (++progress >= processTime) {
                (level as? ServerLevel)?.let { smelting.getRecipeFor(SingleRecipeInput(inventory[1]), it).ifPresent { recipe ->
                    recipesUsed.merge(recipe.id(), 1, Int::plus)
                } }
                inventory.output(outputs, result(inventory[1]))
                inventory.take(1)
                progress = 0
                processing = canProcess()
            }
        } else if (progress > 0 && level?.random?.nextInt(4) == 0) {
            progress--
        }
    }

    private fun canProcess() = result(inventory[1]).let { !it.isEmpty && inventory.fits(outputs, it) }

    fun takeOutput(player: Player, stack: ItemStack) {
        if (player !is ServerPlayer) return
        val level = player.level()
        val recipes = recipesUsed.mapNotNull { (id, count) ->
            val recipe = level.recipeAccess().byKey(id).orElse(null) ?: return@mapNotNull null
            val cooking = recipe.value() as? AbstractCookingRecipe ?: return@mapNotNull null
            val exact = count * cooking.experience()
            val amount = Mth.floor(exact) + if (level.random.nextFloat() < Mth.frac(exact)) 1 else 0
            ExperienceOrb.award(level, player.position(), amount)
            recipe
        }
        player.awardRecipes(recipes)
        recipes.forEach { player.triggerRecipeCrafted(it, listOf(inventory[1])) }
        recipesUsed.clear()
        stack.onCraftedBy(player, stack.count)
        EventHooks.firePlayerSmeltedEvent(player, stack, stack.count)
        setChanged()
    }

    override fun saveAdditional(output: ValueOutput) {
        super.saveAdditional(output)
        output.store("RecipesUsed", RECIPES_USED, recipesUsed)
    }

    override fun loadAdditional(input: ValueInput) {
        super.loadAdditional(input)
        input.read("RecipesUsed", RECIPES_USED).ifPresent {
            recipesUsed.clear()
            recipesUsed += it
        }
    }

    private fun result(input: ItemStack): ItemStack {
        val level = level as? ServerLevel ?: return ItemStack.EMPTY
        if (input.isEmpty) return ItemStack.EMPTY
        cached?.takeIf { it.recipes === level.recipeAccess() && ItemStack.isSameItemSameComponents(it.input, input) }?.let { return it.result }
        return smelt(input, level).also { cached = Cached(input.copyWithCount(1), level.recipeAccess(), it) }
    }

    private fun smelt(input: ItemStack, level: ServerLevel): ItemStack {
        val recipeInput = SingleRecipeInput(input)
        val smelted = smelting.getRecipeFor(recipeInput, level).map { it.value().assemble(recipeInput) }.orElse(ItemStack.EMPTY)
        return when {
            smelted.isEmpty -> if (fuelTime(input) in 200 until 400) CARBON.defaultInstance else ItemStack.EMPTY
            arc && doubles(input, smelted) -> smelted.copyWithCount(smelted.count * 2)
            else -> smelted
        }
    }

    private fun doubles(input: ItemStack, result: ItemStack): Boolean {
        val name = BuiltInRegistries.ITEM.getKey(input.item).path
        val fromOre = input.`is`(Tags.BlockItems.ORES.item()) || input.`is`(Tags.Items.RAW_MATERIALS) || listOf("ore", "raw", "shard").any { it in name }
        return fromOre && (result.`is`(Tags.Items.INGOTS) || result.`is`(Items.QUARTZ))
    }

    companion object {
        const val PROCESS_TIME = 130
        private val RECIPES_USED: Codec<Map<ResourceKey<Recipe<*>>, Int>> = Codec.unboundedMap(Recipe.KEY_CODEC, Codec.INT)
        private val CARBON get() = BuiltInRegistries.ITEM.getValue(Foundation.id("carbon_fragments"))
    }
}
