package host.bisquit.foundation.gsmachine

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.energy.EnergyBuffer
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.machine.*
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.crafting.RecipeManager
import net.minecraft.world.level.block.state.BlockState
import java.util.concurrent.ConcurrentHashMap

private val items = ConcurrentHashMap<String, Item>()

/** The mod's item [id], remembered once registered since upgrade and slot checks ask every tick. */
internal fun item(id: String): Item = items[id] ?: BuiltInRegistries.ITEM.getValue(Foundation.id(id)).also { if (it !== Items.AIR) items[id] = it }
internal fun ItemStack.isItem(id: String) = !isEmpty && item === item(id)
internal fun machinePower(normal: Int, hard: Int) = gj(if (AdminConfig.hardMode.get()) hard else normal)

internal fun upgradeSlot() = MachineSlot({ stack -> UPGRADES.any(stack::isItem) }, insert = null, limit = 1)
private val UPGRADES = listOf("module_expander", "module_stabiliser", "module_speed", "module_energy")

/** Two menus put the hotbar 57 pixels below the main inventory rather than the kit's usual 58. */
internal fun MachineMenu<*>.hotbarAt(y: Int) {
    for (index in slots.size - 9 until slots.size) {
        val old = slots[index]
        slots[index] = Slot(playerInventory, old.containerSlot, old.x, y, Slot.Section.HOTBAR).apply { this.index = index }
    }
}

/** Uses up one item of [slot], leaving its crafting remainder (an empty bucket, a bottle) when it was the last. */
internal fun MachineInventory.consumeOne(slot: Int) {
    val stack = this[slot]
    if (stack.isEmpty) return
    val remainder = stack.craftingRemainder
    this[slot] = if (stack.count == 1 && remainder != null) remainder.create() else stack.copyWithCount(stack.count - 1)
}

object GsProcessing : MachineFamily() {
    val ASSEMBLER = blockEntity("assembly_machine", { pos, state -> AssemblyBlockEntity(pos, state, false) })
    val ROCKET = blockEntity("advanced_rocket_assembler", { pos, state -> AssemblyBlockEntity(pos, state, true) })
    val RECYCLER = blockEntity("universal_recycler", ::RecyclerBlockEntity)
    val ASSEMBLER_MENU = menu<AssemblyBlockEntity>("assembly_machine") {
        slot(0, 77, 83)
        repeat(4) { slot(2 + it, 178, 18 + 21 * it) }
        grid(6, 19, 18)
        slot(1, 138, 36)
        playerInventory(129)
    }
    val ROCKET_MENU = menu<AssemblyBlockEntity>("advanced_rocket_assembler") {
        slot(0, 183, 142)
        repeat(4) { slot(3 + it, 207, 11 + 21 * it) }
        slot(1, 174, 87)
        val positions = listOf(40 to 25, 40 to 55, 40 to 85, 40 to 110, 16 to 90, 64 to 90, 16 to 120, 64 to 120, 100 to 35,
            130 to 35, 151 to 35, 172 to 35)
        positions.forEachIndexed { index, (x, y) -> slot(9 + index, x, y) }
        playerInventory(178, 24)
        hotbarAt(235)
    }
    val RECYCLER_MENU = menu<RecyclerBlockEntity>("universal_recycler") {
        slot(0, 79, 91)
        repeat(4) { slot(5 + it, 179, 18 + 21 * it) }
        slot(1, 20, 45)
        slot(2, 148, 19)
        slot(3, 105, 35)
        slot(4, 105, 56)
        playerInventory(137)
    }
}

class AssemblyBlockEntity(pos: BlockPos, state: BlockState, val rocket: Boolean) :
    MachineBlockEntity(if (rocket) GsProcessing.ROCKET.get() else GsProcessing.ASSEMBLER.get(), pos, state) {
    override val energy = EnergyBuffer(gj(16000), machinePower(75, 90))
    override val energyInput = Face.LEFT
    override val batterySlot = 0
    private val upgradeStart = if (rocket) 3 else 2
    val inputSlots = if (rocket) 9..20 else 6..14
    override val inventory = slots(
        *List(if (rocket) 23 else 15) { index ->
            when {
                index == 0 -> batterySlot()
                index == 1 -> outputSlot()
                index in upgradeStart until upgradeStart + 4 -> upgradeSlot()
                index in inputSlots -> if (rocket) rocketSlot(index - 9) else inputSlot()
                else -> MachineSlot(insert = null)
            }
        }.toTypedArray(),
    )
    override val menuType = if (rocket) GsProcessing.ROCKET_MENU else GsProcessing.ASSEMBLER_MENU
    var progress by saved(0)
    var processTime by saved(if (rocket) (3600 * AdminConfig.rocketAssemblyTimeFactor.get()).toInt() else 200)
    private val recipes = RecipeManager.createCheck(if (rocket) GsRecipes.ROCKET_ASSEMBLING.get() else GsRecipes.ASSEMBLING.get())
    private val speed get() = (upgradeStart until upgradeStart + 4).count { inventory[it].isItem("module_speed") }
    private val efficiency get() = (upgradeStart until upgradeStart + 4).count { inventory[it].isItem("module_energy") }
    override val energyUsage get() = machinePower(75 + 35 * speed - 15 * efficiency, 90 + 40 * speed - 20 * efficiency)

    private val memo = RecipeMemo<AssemblyRecipe>()

    fun recipe(): AssemblyRecipe? {
        val level = level as? ServerLevel ?: return null
        val inputs = inputSlots.map { inventory[it] }
        return memo.get(level, inputs) { match(level, inputs) }
    }

    private fun match(level: ServerLevel, inputs: List<ItemStack>): AssemblyRecipe? {
        val pair = inputs.filterNot(ItemStack::isEmpty)
        if (!rocket && pair.size == 2 && pair.all { it.count == 1 && it.isDamageableItem } && ItemStack.isSameItem(pair[0], pair[1])) {
            val first = pair[0]
            val remaining = first.maxDamage - first.damageValue + pair[1].maxDamage - pair[1].damageValue + first.maxDamage * 5 / 100
            val repaired = ItemStack(first.item).apply { damageValue = (maxDamage - remaining).coerceAtLeast(0) }
            return AssemblyRecipe(emptyList(), false, net.minecraft.world.item.ItemStackTemplate.fromNonEmptyStack(repaired), false)
        }
        return recipes.getRecipeFor(MachineInput(inputs), level).orElse(null)?.value()
    }
    private fun canProcess() = !disabled && recipe()?.let { inventory.fits(OUTPUT, it.result) } == true
    override fun shouldUseEnergy() = progress > 0 && canProcess()

    override fun tick() {
        if (!canProcess()) {
            progress = 0
            return
        }
        if (!hasEnoughEnergyToRun) return
        energy.maxExtract = energyUsage
        processTime = if (rocket) (3600 * AdminConfig.rocketAssemblyTimeFactor.get()).toInt() else 400 / (1 + energy.poweredByTier)
        progress += (if (rocket) 5 else 1) * (1 + speed)
        if (progress < processTime) return
        val recipe = recipe() ?: return
        inventory.output(OUTPUT, recipe.result)
        inputSlots.forEach(inventory::consumeOne)
        progress = 0
        level?.let { it.playSound(null, worldPosition, if (rocket) SoundEvents.METAL.placeSound().orElseThrow().value() else SoundEvents.ANVIL_LAND,
            SoundSource.BLOCKS, 0.3f, it.random.nextFloat() * 0.1f + 0.9f) }
    }

    override fun automationSlots(side: Direction?) = if (side == Direction.DOWN) OUTPUT else if (rocket) ROCKET_INPUTS else ASSEMBLER_INPUTS

    private fun rocketSlot(index: Int) = MachineSlot({ stack ->
        when (index) {
            in 0..7 -> {
                val part = listOf("cone", "body", "body", "engine", "booster", "booster", "stabiliser", "stabiliser")[index]
                (3..7).any { stack.isItem("rocket_${part}_tier_$it") }
            }
            8 -> listOf("license_t4", "license_t5", "license_t6").any(stack::isItem)
            else -> stack.`is`(Items.CHEST)
        }
    }, limit = 1)

    private companion object {
        val OUTPUT = listOf(1)
        val ASSEMBLER_INPUTS = listOf(0) + (6..10)
        val ROCKET_INPUTS = listOf(0, 9, 10)
    }
}

class RecyclerBlockEntity(pos: BlockPos, state: BlockState) : MachineBlockEntity(GsProcessing.RECYCLER.get(), pos, state) {
    override val energy = EnergyBuffer(gj(20000), machinePower(75, 90))
    override val energyInput = Face.LEFT
    override val batterySlot = 0
    override val inventory = slots(batterySlot(), inputSlot(), containerSlot(), outputSlot(), MachineSlot({ false }, insert = null),
        *Array(4) { upgradeSlot() }, MachineSlot({ false }, insert = null))
    override val menuType = GsProcessing.RECYCLER_MENU
    override val fluidTank = tank(3000)
    override val fluidOutputs = setOf(Face.RIGHT)
    var progress by saved(0)
    val processTime = 130
    private val speed get() = (5..8).count { inventory[it].isItem("module_speed") }
    private val efficiency get() = (5..8).count { inventory[it].isItem("module_energy") }
    override val energyUsage get() = machinePower(75 + 55 * speed - 15 * efficiency, 90 + 60 * speed - 20 * efficiency)
    private val recipes = RecipeManager.createCheck(GsRecipes.RECYCLING.get())

    private val memo = RecipeMemo<RecyclingRecipe>()

    fun recipe(): RecyclingRecipe? {
        val level = level as? ServerLevel ?: return null
        val inputs = listOf(inventory[1])
        return memo.get(level, inputs) { recipes.getRecipeFor(MachineInput(inputs), level).orElse(null)?.value() }
    }
    private fun canProcess() = !disabled && recipe()?.let { recipe ->
        recipe.outputs.withIndex().all { (i, output) -> inventory.fits(listOf(3 + i), output.stack) } &&
            (recipe.fluid.amount <= 0 || fluidTank.room(recipe.fluid.stack()) == recipe.fluid.amount)
    } == true
    override fun shouldUseEnergy() = canProcess()

    override fun tick() {
        inventory.transferContainer(2, fluidTank, false)
        if (!canProcess()) {
            progress = 0
            return
        }
        if (!hasEnoughEnergyToRun) return
        energy.maxExtract = energyUsage
        progress += 1 + speed
        if (progress < processTime) return
        val recipe = recipe() ?: return
        val random = level?.random ?: return
        var primaryProduced = true
        recipe.outputs.forEachIndexed { index, output ->
            val produced = primaryProduced && (output.chance == 100 || random.nextInt(100) <= output.chance)
            if (produced) inventory.output(listOf(3 + index), output.stack)
            if (index == 0) primaryProduced = produced
        }
        inventory.take(1, recipe.count)
        if (recipe.fluid.amount > 0) fluidTank.fill(recipe.fluid.stack())
        progress = 0
    }

    override fun automationSlots(side: Direction?) = AUTOMATION

    private companion object {
        val AUTOMATION = listOf(0, 1, 3, 4)
    }
}
