package host.bisquit.foundation.utility

import host.bisquit.foundation.machine.MachineBlock
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.HolderGetter
import net.minecraft.core.NonNullList
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtOps
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.Container
import net.minecraft.world.ContainerHelper
import net.minecraft.world.Containers
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.MenuProvider
import net.minecraft.world.SimpleContainer
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.ResultContainer
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.item.crafting.CraftingInput
import net.minecraft.world.item.crafting.CraftingRecipe
import net.minecraft.world.item.crafting.RecipeHolder
import net.minecraft.world.item.crafting.RecipeMap
import net.minecraft.world.item.crafting.RecipeType
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Rotation
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.util.Prediction
import net.neoforged.neoforge.transfer.ResourceHandler
import net.neoforged.neoforge.transfer.TransferPreconditions
import net.neoforged.neoforge.transfer.item.ItemResource
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal
import net.neoforged.neoforge.transfer.transaction.TransactionContext
import kotlin.math.abs

class MagneticCraftingBlock(properties: Properties) : UtilityBlock(properties, UtilityRegistries.CRAFTING_TABLE) {
    init { registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP)) }
    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) { builder.add(FACING) }
    override fun getStateForPlacement(context: BlockPlaceContext): BlockState {
        val player = context.player ?: return defaultBlockState()
        val pos = context.clickedPos
        val facing = if (abs(player.x - pos.x) < 3 && abs(player.z - pos.z) < 3) {
            when {
                player.eyeY - pos.y > 2 -> Direction.UP
                pos.y - player.eyeY > 1 -> Direction.DOWN
                else -> context.horizontalDirection.opposite
            }
        } else context.horizontalDirection.opposite
        return defaultBlockState().setValue(FACING, facing)
    }
    override fun rotate(state: BlockState, rotation: Rotation) = state.setValue(FACING, rotation.rotate(state.getValue(FACING)))
    override fun useWithoutItem(state: BlockState, level: Level, pos: BlockPos, player: Player, hit: BlockHitResult): InteractionResult {
        if (!level.isClientSide) (level.getBlockEntity(pos) as? MagneticCraftingBlockEntity)?.let(player::openMenu)
        return InteractionResult.SUCCESS
    }
    override fun useItemOn(stack: ItemStack, state: BlockState, level: Level, pos: BlockPos, player: Player, hand: InteractionHand,
        hit: BlockHitResult): InteractionResult {
        if (!MachineBlock.isWrench(stack)) return InteractionResult.TRY_WITH_EMPTY_HAND
        if (!level.isClientSide) {
            val facing = state.getValue(FACING)
            val next = when (facing) {
                Direction.DOWN -> Direction.UP
                Direction.UP -> Direction.NORTH
                Direction.WEST -> Direction.DOWN
                else -> facing.clockWise
            }
            level.setBlockAndUpdate(pos, state.setValue(FACING, next))
        }
        return InteractionResult.SUCCESS
    }
    companion object { val FACING = BlockStateProperties.FACING }
}

/**
 * The remembered matrix controls hopper insertion and extraction, even while no menu is open. Recipes live on the
 * server, so the client only knows the remembered result the server last sent.
 */
class MagneticCraftingBlockEntity(pos: BlockPos, state: BlockState) : UtilityBlockEntity(UtilityRegistries.CRAFTING_TABLE.get(), pos, state),
    MenuProvider {
    val grid = object : SimpleContainer(9) {
        override fun setChanged() {
            super.setChanged()
            gridChanged()
        }
    }
    val memory: NonNullList<ItemStack> = NonNullList.withSize(9, ItemStack.EMPTY)
    var buffer: ItemStack = ItemStack.EMPTY
        private set

    /** The remembered result and whether there is a memory, as the client shows them beside the grid. */
    var shownMemory: ItemStack = ItemStack.EMPTY
        private set
    var remembers = false
        private set
    private var consuming = false
    private val viewers = mutableSetOf<MagneticCraftingMenu>()
    private val drops = mutableListOf<ItemStack>()

    /** A recipe lookup, hit or miss, valid until its stacks change or the recipe set is replaced. */
    private class Match(val recipes: RecipeMap, val recipe: RecipeHolder<CraftingRecipe>?, val result: ItemStack)
    private var current: Match? = null
    private var remembered: Match? = null

    private fun gridChanged() {
        current = null
        setChanged()
        if (!consuming && !journal.isInTransaction) viewers.toList().forEach(MagneticCraftingMenu::updateResult)
    }

    private fun input(stacks: List<ItemStack> = grid.items) = CraftingInput.ofPositioned(3, 3, stacks)
    private fun match(cached: Match?, stacks: List<ItemStack>): Match? {
        val level = level as? ServerLevel ?: return null
        val recipes = level.recipeAccess().recipeMap()
        if (cached?.recipes === recipes) return cached
        val input = input(stacks).input()
        val recipe = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level).orElse(null)
        return Match(recipes, recipe, recipe?.value()?.assemble(input) ?: ItemStack.EMPTY)
    }
    private fun currentMatch() = match(current, grid.items).also { current = it }
    private val currentResult get() = currentMatch()?.result ?: ItemStack.EMPTY
    fun result(): ItemStack = currentResult.copy()
    fun rememberedResult(): ItemStack = match(remembered, memory).also { remembered = it }?.result ?: ItemStack.EMPTY

    private fun matchesMemory() = memory.any { !it.isEmpty } && memory.indices.all { ItemStack.isSameItemSameComponents(memory[it], grid.getItem(it)) }
    private fun overridden() = !currentResult.isEmpty && memory.indices.any { !grid.getItem(it).isEmpty && !ItemStack.isSameItemSameComponents(memory[it],
        grid.getItem(it)) }

    fun transferTargets(stack: ItemStack): List<ItemStack> =
        if (overridden() && (0 until 9).any { ItemStack.isSameItemSameComponents(grid.getItem(it), stack) }) grid.items else memory

    private fun accepts(index: Int, stack: ItemStack): Boolean {
        if (index !in 0..8 || stack.isEmpty) return false
        val targets = if (overridden()) grid.items else memory
        if (targets[index].isEmpty || !ItemStack.isSameItemSameComponents(targets[index], stack)) return false
        val count = grid.getItem(index).count
        return targets.indices.none { it != index && ItemStack.isSameItemSameComponents(targets[it], stack) && grid.getItem(it).count < count }
    }

    /** Crafts once from the grid. Without a [player], remainders that do not fit back are dropped above the table. */
    fun consume(player: Player? = null): Boolean {
        val level = level ?: return false
        val recipe = currentMatch()?.recipe ?: return false
        val positioned = input()
        val input = positioned.input()
        val output = recipe.value().assemble(input)
        if (output.isEmpty) return false
        for (slot in memory.indices) memory[slot] = grid.getItem(slot).copyWithCount(1)
        remembered = null
        val remainders = recipe.value().getRemainingItems(input)
        consuming = true
        try {
            for (y in 0 until input.height()) for (x in 0 until input.width()) {
                val slot = x + positioned.left() + (y + positioned.top()) * 3
                grid.removeItem(slot, 1)
                val remainder = remainders[x + y * input.width()]
                if (remainder.isEmpty) continue
                val current = grid.getItem(slot)
                when {
                    current.isEmpty -> grid.setItem(slot, remainder)
                    ItemStack.isSameItemSameComponents(current, remainder) && current.count + remainder.count <= current.maxStackSize -> {
                        current.grow(remainder.count)
                        grid.setChanged()
                    }
                    player != null -> if (!player.inventory.add(remainder)) player.drop(remainder, false, Prediction.SERVER_ONLY)
                    else -> drops += remainder
                }
            }
            if (player != null) {
                output.onCraftedBy(player, output.count)
                player.awardRecipes(listOf(recipe))
            }
        } finally { consuming = false }
        if (!journal.isInTransaction) crafted(level)
        return true
    }

    /** What follows a committed craft: the dropped remainders, the client's remembered result and open menus. */
    private fun crafted(level: Level) {
        drops.forEach { Block.popResource(level, worldPosition.above(), it) }
        drops.clear()
        rememberChanged()
        sync()
        viewers.toList().forEach(MagneticCraftingMenu::updateResult)
    }

    private class Snapshot(val grid: List<ItemStack>, val memory: List<ItemStack>, val buffer: ItemStack, val drops: List<ItemStack>)

    /** Lets hopper insertion and crafting extraction roll back with their transaction. */
    private val journal = object : SnapshotJournal<Snapshot>() {
        override fun createSnapshot() = Snapshot(grid.items.map(ItemStack::copy), memory.map(ItemStack::copy), buffer.copy(), drops.toList())

        override fun revertToSnapshot(snapshot: Snapshot) {
            consuming = true
            try { snapshot.grid.forEachIndexed { slot, stack -> grid.setItem(slot, stack) } } finally { consuming = false }
            snapshot.memory.forEachIndexed { slot, stack -> memory[slot] = stack }
            buffer = snapshot.buffer
            drops.clear()
            drops += snapshot.drops
            remembered = null
        }

        override fun onRootCommit(originalState: Snapshot) {
            setChanged()
            level?.let(::crafted)
        }
    }

    val automation: ResourceHandler<ItemResource> = object : ResourceHandler<ItemResource> {
        private fun stack(index: Int): ItemStack = if (index < 9) grid.getItem(index) else if (!buffer.isEmpty) buffer else currentResult
        override fun size() = 10
        override fun getResource(index: Int): ItemResource = ItemResource.of(stack(index))
        override fun getAmountAsLong(index: Int) = stack(index).count.toLong()
        override fun getCapacityAsLong(index: Int, resource: ItemResource) = 64L
        override fun isValid(index: Int, resource: ItemResource) = accepts(index, resource.toStack())

        override fun insert(index: Int, resource: ItemResource, amount: Int, transaction: TransactionContext): Int {
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount)
            if (!accepts(index, resource.toStack(amount))) return 0
            val current = grid.getItem(index)
            if (!current.isEmpty && !resource.matches(current)) return 0
            val count = minOf(amount, resource.maxStackSize - current.count)
            if (count <= 0) return 0
            journal.updateSnapshots(transaction)
            grid.setItem(index, resource.toStack(current.count + count))
            return count
        }

        override fun extract(index: Int, resource: ItemResource, amount: Int, transaction: TransactionContext): Int {
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount)
            if (index != 9 || buffer.isEmpty && !matchesMemory()) return 0
            val output = stack(9).copy()
            if (output.isEmpty || !resource.matches(output)) return 0
            journal.updateSnapshots(transaction)
            if (buffer.isEmpty && !consume()) return 0
            val taken = minOf(amount, output.count)
            buffer = output.copyWithCount(output.count - taken)
            return taken
        }
    }

    fun watch(menu: MagneticCraftingMenu) { viewers.add(menu) }
    fun unwatch(menu: MagneticCraftingMenu) { viewers.remove(menu) }
    override fun getDisplayName() = blockState.block.name
    override fun createMenu(id: Int, inventory: Inventory, player: Player) = MagneticCraftingMenu(id, inventory, this)
    override fun writeClientSideData(menu: AbstractContainerMenu, buffer: RegistryFriendlyByteBuf) { buffer.writeBlockPos(blockPos) }
    override fun broken() {
        val level = level ?: return
        for (i in 0 until 9) Containers.dropItemStack(level, worldPosition.x.toDouble(), worldPosition.y.toDouble(), worldPosition.z.toDouble(),
            grid.removeItemNoUpdate(i))
        Containers.dropItemStack(level, worldPosition.x.toDouble(), worldPosition.y.toDouble(), worldPosition.z.toDouble(), buffer)
        buffer = ItemStack.EMPTY
    }

    private fun rememberChanged() {
        shownMemory = rememberedResult()
        remembers = memory.any { !it.isEmpty }
    }

    override fun onLoad() {
        super.onLoad()
        if (level is ServerLevel) rememberChanged()
    }

    override fun getUpdateTag(registries: HolderGetter.Provider) = CompoundTag().apply {
        store("Memory", ItemStack.OPTIONAL_CODEC, registries.createSerializationContext(NbtOps.INSTANCE), shownMemory)
        putBoolean("Remembers", remembers)
    }

    override fun saveAdditional(output: ValueOutput) {
        super.saveAdditional(output)
        val items = NonNullList.withSize(18, ItemStack.EMPTY)
        for (i in 0 until 9) { items[i] = grid.getItem(i); items[i + 9] = memory[i] }
        ContainerHelper.saveAllItems(output, items)
        output.store("Buffer", ItemStack.OPTIONAL_CODEC, buffer)
    }
    override fun loadAdditional(input: ValueInput) {
        super.loadAdditional(input)
        input.read("Memory", ItemStack.OPTIONAL_CODEC).ifPresent { shownMemory = it }
        remembers = input.getBooleanOr("Remembers", remembers)
        if (input.read("Buffer", ItemStack.OPTIONAL_CODEC).isEmpty) return
        val items = NonNullList.withSize(18, ItemStack.EMPTY)
        ContainerHelper.loadAllItems(input, items)
        consuming = true
        try { for (i in 0 until 9) { grid.setItem(i, items[i]); memory[i] = items[i + 9] } } finally { consuming = false }
        remembered = null
        buffer = input.read("Buffer", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY)
    }
}

class MagneticCraftingMenu(id: Int, val inventory: Inventory,
    val table: MagneticCraftingBlockEntity) : AbstractContainerMenu(UtilityRegistries.CRAFTING_MENU.get(), id) {
    private val result = ResultContainer()
    init {
        addSlot(object : Slot(result, 0, 124, 33, Slot.Section.RESULT) {
            override fun mayPlace(stack: ItemStack) = false
            override fun onTake(player: Player, stack: ItemStack) { if (!player.level().isClientSide) table.consume(player) }
        })
        for (y in 0 until 3) for (x in 0 until 3) addSlot(Slot(table.grid, x + y * 3, 30 + x * 18, 17 + y * 18, Slot.Section.INPUT))
        addStandardInventorySlots(inventory, 8, 84)
        table.watch(this)
        updateResult()
    }

    fun updateResult() {
        if (!inventory.player.level().isClientSide) {
            result.setItem(0, table.result())
            broadcastChanges()
        }
    }

    override fun quickMoveStack(player: Player, index: Int): ItemStack {
        if (index !in slots.indices) return ItemStack.EMPTY
        val slot = slots[index]
        val stack = slot.item
        if (stack.isEmpty) return ItemStack.EMPTY
        val original = stack.copy()
        if (index < 10) {
            if (!moveItemStackTo(stack, 10, 46, index == 0)) return ItemStack.EMPTY
        } else {
            val targets = table.transferTargets(stack)
            while (!stack.isEmpty) {
                val target = targets.indices.filter { ItemStack.isSameItemSameComponents(targets[it],
                    stack) && table.grid.getItem(it).count < stack.maxStackSize }
                    .minByOrNull { table.grid.getItem(it).count } ?: break
                if (!moveItemStackTo(stack.copyWithCount(1), target + 1, target + 2, false)) break
                stack.shrink(1)
            }
            if (stack.count == original.count) {
                if (index < 37) moveItemStackTo(stack, 37, 46, false) else moveItemStackTo(stack, 10, 37, false)
            }
        }
        if (stack.count == original.count) return ItemStack.EMPTY
        if (stack.isEmpty) slot.setByPlayer(ItemStack.EMPTY) else slot.setChanged()
        slot.onTake(player, original.copyWithCount(original.count - stack.count))
        if (index == 0 && !stack.isEmpty) player.drop(stack, false, Prediction.SERVER_ONLY)
        return original
    }

    override fun canTakeItemForPickAll(stack: ItemStack, slot: Slot) = slot.container !== result && super.canTakeItemForPickAll(stack, slot)
    override fun removed(player: Player) { table.unwatch(this); super.removed(player) }
    override fun stillValid(player: Player) = player.isAlive && table.level === player.level() &&
        player.level().isLoaded(table.blockPos) && Container.stillValidBlockEntity(table, player)

    companion object {
        fun fromNetwork(id: Int, inventory: Inventory, buffer: RegistryFriendlyByteBuf) = MagneticCraftingMenu(id, inventory,
            requireNotNull(inventory.player.level().getBlockEntity(buffer.readBlockPos()) as? MagneticCraftingBlockEntity))
    }
}
