package host.bisquit.foundation.utility

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.content.core.blocks.SpaceGlassBlock
import host.bisquit.foundation.core.registry.ModSounds
import host.bisquit.foundation.crafting.Workbenches
import host.bisquit.foundation.energy.EnergyBuffer
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.fixture.VacuumGlassBlock
import host.bisquit.foundation.machine.Face
import host.bisquit.foundation.machine.MachineBlockEntity
import host.bisquit.foundation.machine.MachineFamily
import host.bisquit.foundation.machine.MachineSlot
import host.bisquit.foundation.machine.batterySlot
import host.bisquit.foundation.machine.holdsEnergy
import host.bisquit.foundation.machine.inputSlot
import java.util.Collections
import java.util.WeakHashMap
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.HolderGetter
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.sounds.SoundSource
import net.minecraft.util.RandomSource
import net.minecraft.world.Containers
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.BlockItem
import net.minecraft.core.component.DataComponents
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.component.FireworkExplosion
import net.minecraft.world.item.crafting.CraftingInput
import net.minecraft.world.item.crafting.Ingredient
import net.minecraft.world.item.crafting.RecipeType
import net.minecraft.world.item.crafting.ShapedRecipe
import net.minecraft.world.item.crafting.ShapelessRecipe
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState

object UtilityMachines : MachineFamily() {
    val DECONSTRUCTOR = blockEntity("deconstructor", ::DeconstructorBlockEntity)
    val PAINTER = blockEntity("chromatic_applicator", ::PainterBlockEntity)
    val DECONSTRUCTOR_MENU = menu<DeconstructorBlockEntity>("deconstructor") {
        slot(0, 55, 75)
        slot(1, 26, 36)
        grid(2, 112, 18)
        playerInventory(117)
    }
    val PAINTER_MENU = menu<PainterBlockEntity>("chromatic_applicator") {
        slot(0, 40, 25)
        slot(1, 122, 25)
        playerInventory(104)
    }
}

/** Recovers the material whitelist recursively, with a separate 75% roll for each recovered unit. */
class DeconstructorBlockEntity(pos: BlockPos, state: BlockState) : MachineBlockEntity(UtilityMachines.DECONSTRUCTOR.get(), pos, state) {
    override val energy = EnergyBuffer(gj(16000), gj(if (AdminConfig.hardMode.get()) 90 else 75))
    override val energyInput = Face.LEFT
    override val energyUsage get() = energy.maxExtract
    override val batterySlot = 0
    override val tier = 2
    override val inventory = slots(batterySlot(), inputSlot(), *Array(9) { MachineSlot(insert = null, extract = true) })
    override val menuType = UtilityMachines.DECONSTRUCTOR_MENU
    override fun insertionOrder(stack: ItemStack) = listOf(if (holdsEnergy(stack)) 0 else 1)
    override fun automationSlots(side: Direction?) = when (side) {
        null -> inventory.indices
        Direction.DOWN -> (2..10).toList()
        else -> listOf(1)
    }
    var progress by saved(0)

    override fun shouldUseEnergy() = progress > 0
    override fun tick() {
        if (!hasEnoughEnergyToRun || inventory[1].isEmpty) { progress = 0; return }
        progress++
        val level = level ?: return
        if (progress * 5 % PROCESS_TIME == 5) {
            level.playSound(null, worldPosition, ModSounds.BLOCK_DECONSTRUCTOR.get(), SoundSource.BLOCKS, 0.25f, level.random.nextFloat() * 0.04f + 0.38f)
        }
        if (progress < PROCESS_TIME) return
        progress = 0
        for (stack in rollSalvage(salvage(inventory[1]), level.random)) {
            val remaining = inventory.output(2..10, stack)
            if (!remaining.isEmpty) Containers.dropItemStack(level, worldPosition.x.toDouble(), worldPosition.y.toDouble(), worldPosition.z.toDouble(),
                remaining)
        }
        inventory.take(1)
    }

    internal fun rollSalvage(materials: List<ItemStack>, random: RandomSource): List<ItemStack> = materials.mapNotNull { stack ->
        val count = (0 until stack.count).count { random.nextFloat() < SALVAGE_CHANCE }
        if (count == 0) null else stack.copyWithCount(count)
    }

    fun salvage(input: ItemStack): List<ItemStack> {
        val recipes = (level as? ServerLevel)?.recipeAccess()?.recipeMap() ?: return emptyList()
        fun makes(result: ItemStack, stack: ItemStack) =
            result.count == 1 && ItemStack.isSameItem(result, stack) && result.damageValue == stack.damageValue
        fun ingredients(stack: ItemStack): List<Ingredient> {
            recipes.byType(Workbenches.RECIPES.get()).firstOrNull { makes(it.value().result, stack) }?.let { return it.value().ingredients }
            return recipes.byType(RecipeType.CRAFTING).map { it.value() }.firstOrNull {
                (it is ShapedRecipe || it is ShapelessRecipe) && makes(it.assemble(CraftingInput.EMPTY), stack)
            }?.placementInfo()?.ingredients().orEmpty()
        }
        fun collect(stack: ItemStack, previous: ItemStack?, depth: Int): List<ItemStack> {
            if (depth > 10 || stack.isEmpty) return emptyList()
            if (isSalvage(stack)) return listOf(stack.copy())
            return ingredients(stack).mapNotNull { ingredient -> ingredient.items().findFirst().map(::ItemStack).orElse(null) }
                .filter { previous == null || !ItemStack.matches(it, previous) }
                .flatMap { collect(it, stack, depth + 1) }
        }
        return collect(input.copyWithCount(1), null, 0).groupBy { it.item }.values.map { stacks -> stacks.first().copyWithCount(stacks.sumOf { it.count }) }
    }

    companion object {
        const val PROCESS_TIME = 250
        const val SALVAGE_CHANCE = 0.75f
        private val MATERIALS = setOf("tier_3_heavy_duty_plate", "compressed_titanium", "titanium_ingot", "heavy_duty_plate_tier_2", "compressed_desh",
            "desh_ingot",
            "steel_pole", "heavy_plating", "compressed_meteoric_iron", "meteoric_iron_ingot", "compressed_steel", "compressed_bronze", "compressed_copper",
            "compressed_tin", "compressed_aluminum", "compressed_iron", "copper_ingot", "tin_ingot", "aluminum_ingot").map { Foundation.id(it) }.toSet()
        fun isSalvage(stack: ItemStack) = stack.`is`(Items.IRON_INGOT) || stack.`is`(Items.GOLD_INGOT) || stack.`is`(Items.GOLD_NUGGET) ||
            stack.`is`(Items.DIAMOND) || BuiltInRegistries.ITEM.getKey(stack.item) in MATERIALS
    }
}

/** The painter has no power or automation. Its color samples and paint targets are reusable. */
class PainterBlockEntity(pos: BlockPos, state: BlockState) : MachineBlockEntity(UtilityMachines.PAINTER.get(), pos, state) {
    override val inventory = slots(MachineSlot(insert = null), MachineSlot(insert = null))
    override val menuType = UtilityMachines.PAINTER_MENU
    override fun insertionOrder(stack: ItemStack) = if (glassType(stack) != null ||
        (stack.item as? BlockItem)?.block?.let(::isLightingPanel) == true) listOf(1) else emptyList()
    override fun insertionLimit(slot: Int, stack: ItemStack) = if (inventory[slot].isEmpty) 1 else 0
    var color by saved(0xFFFFFF)
    var glass by saved(-1)
    var clearGlass by saved(-1)
    var strongGlass by saved(-1)

    fun button(index: Int, player: Player? = null) {
        when (index) {
            0 -> paint(player)
            1 -> sample(inventory[0])?.let { color = mix(color, it) }
            2 -> color = 0xFFFFFF
            else -> return
        }
        setChanged()
        level?.sendBlockUpdated(worldPosition, blockState, blockState, Block.UPDATE_CLIENTS)
    }

    private fun sample(stack: ItemStack): Int? = stack.get(DataComponents.DYE)?.let(FireworkExplosion::defaultFireworkTint)
        ?: (stack.item as? BlockItem)?.let { item -> level?.let { item.block.defaultBlockState().getMapColor(it, worldPosition).col } }

    private fun paint(player: Player?) {
        val target = inventory[1]
        val type = glassType(target)
        val panel = (target.item as? BlockItem)?.block?.let(::isLightingPanel) == true
        if (type == null && !panel) return
        val paint = lighten(color)
        if (panel && player != null) player.setData(UtilityFeature.panelColor, paint)
        when (type) {
            0 -> glass = paint
            1 -> clearGlass = paint
            2 -> strongGlass = paint
        }
        inventory[1] = target
    }

    fun glassColor(type: Int) = when (type) { 0 -> glass; 1 -> clearGlass; else -> strongGlass }

    override fun onLoad() {
        super.onLoad()
        level?.let { loaded.getOrPut(it) { mutableSetOf() }.add(this) }
    }
    override fun setRemoved() { level?.let { loaded[it]?.remove(this) }; super.setRemoved() }
    override fun getUpdateTag(registries: HolderGetter.Provider) = super.getUpdateTag(registries).apply {
        putInt("glass", glass)
        putInt("clearGlass", clearGlass)
        putInt("strongGlass", strongGlass)
    }

    companion object {
        const val RANGE = 96
        /** Client and server levels register from their own threads, so the map is synchronized; each level's set stays on its thread. */
        private val loaded = Collections.synchronizedMap(WeakHashMap<Level, MutableSet<PainterBlockEntity>>())

        /** Painters hold their level, so the weak key alone never frees an unloaded level's entry. */
        fun unload(level: Level) { loaded.remove(level) }

        /** Called every player tick on the server and once per client tick for glass tints; a plain scan of the level's few painters. */
        fun nearest(level: Level, pos: BlockPos): PainterBlockEntity? {
            var best: PainterBlockEntity? = null
            var bestDistance = (RANGE * RANGE).toDouble()
            for (painter in loaded[level] ?: return null) {
                if (painter.isRemoved) continue
                val distance = painter.blockPos.distSqr(pos)
                if (distance < bestDistance) { best = painter; bestDistance = distance }
            }
            return best
        }

        fun glassType(stack: ItemStack): Int? = (stack.item as? BlockItem)?.block?.let(::glassType)
        fun glassType(block: Block): Int? {
            if (block !is SpaceGlassBlock && block !is VacuumGlassBlock) return null
            return when {
                "strong" in BuiltInRegistries.BLOCK.getKey(block).path -> 2
                "clear" in BuiltInRegistries.BLOCK.getKey(block).path -> 1
                else -> 0
            }
        }

        fun isLightingPanel(block: Block) = BuiltInRegistries.BLOCK.getKey(block).let { it.namespace == Foundation.ID && it.path.endsWith("lighting_panel") }

        fun mix(a: Int, b: Int) = ((a shr 16 and 255) + (b shr 16 and 255)) / 2 shl 16 or
            (((a shr 8 and 255) + (b shr 8 and 255)) / 2 shl 8) or (((a and 255) + (b and 255)) / 2)

        fun lighten(color: Int) = minOf(255, ((color shr 16 and 255) * 1.03f).toInt()) shl 16 or
            (minOf(255, ((color shr 8 and 255) * 1.03f).toInt()) shl 8) or minOf(255, ((color and 255) * 1.03f).toInt())
    }
}
