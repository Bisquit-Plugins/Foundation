package host.bisquit.foundation.utility

import host.bisquit.foundation.machine.MachineBlock
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.HolderLookup
import net.minecraft.core.NonNullList
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.world.Container
import net.minecraft.world.ContainerHelper
import net.minecraft.world.Containers
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.ItemInteractionResult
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
import net.minecraft.world.item.crafting.RecipeType
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Rotation
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.phys.BlockHitResult
import net.neoforged.neoforge.items.IItemHandler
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
        if (!level.isClientSide) (level.getBlockEntity(pos) as? MagneticCraftingBlockEntity)?.let { player.openMenu(it, pos) }
        return InteractionResult.sidedSuccess(level.isClientSide)
    }
    override fun useItemOn(stack: ItemStack, state: BlockState, level: Level, pos: BlockPos, player: Player, hand: InteractionHand,
        hit: BlockHitResult): ItemInteractionResult {
        if (!MachineBlock.isWrench(stack)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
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
        return ItemInteractionResult.sidedSuccess(level.isClientSide)
    }
    companion object { val FACING = BlockStateProperties.FACING }
}

/** The remembered matrix controls hopper insertion and extraction, even while no menu is open. */
class MagneticCraftingBlockEntity(pos: BlockPos, state: BlockState) : UtilityBlockEntity(UtilityRegistries.CRAFTING_TABLE.get(), pos, state), MenuProvider {
    val grid = SimpleContainer(9)
    val memory: NonNullList<ItemStack> = NonNullList.withSize(9, ItemStack.EMPTY)
    var buffer: ItemStack = ItemStack.EMPTY
        private set
    private var consuming = false
    private val viewers = mutableSetOf<MagneticCraftingMenu>()

    /** A recipe lookup, hit or miss, valid until its stacks change or the recipe set is replaced. */
    private class Match(val recipes: Collection<*>, val recipe: RecipeHolder<CraftingRecipe>?, val result: ItemStack)
    private var current: Match? = null
    private var remembered: Match? = null

    init {
        grid.addListener {
            current = null
            setChanged()
            if (!consuming) viewers.toList().forEach(MagneticCraftingMenu::updateResult)
        }
    }

    private fun input(stacks: List<ItemStack> = (0 until 9).map(grid::getItem)) = CraftingInput.ofPositioned(3, 3, stacks)
    private fun match(cached: Match?, stacks: List<ItemStack>): Match? {
        val level = level ?: return null
        val recipes = level.recipeManager.recipes
        if (cached?.recipes === recipes) return cached
        val input = input(stacks).input()
        val recipe = level.recipeManager.getRecipeFor(RecipeType.CRAFTING, input, level).orElse(null)
        return Match(recipes, recipe, recipe?.value()?.assemble(input, level.registryAccess()) ?: ItemStack.EMPTY)
    }
    private fun currentMatch() = match(current, (0 until 9).map(grid::getItem)).also { current = it }
    private val currentResult get() = currentMatch()?.result ?: ItemStack.EMPTY
    fun result(): ItemStack = currentResult.copy()
    fun rememberedResult(): ItemStack = match(remembered, memory).also { remembered = it }?.result ?: ItemStack.EMPTY

    private fun matchesMemory() = memory.any { !it.isEmpty } && memory.indices.all { ItemStack.isSameItemSameComponents(memory[it], grid.getItem(it)) }
    private fun overridden() = !currentResult.isEmpty && memory.indices.any { !grid.getItem(it).isEmpty && !ItemStack.isSameItemSameComponents(memory[it],
        grid.getItem(it)) }

    fun transferTargets(stack: ItemStack) = if (overridden() && (0 until 9).any { ItemStack.isSameItemSameComponents(grid.getItem(it), stack) })
        (0 until 9).map(grid::getItem) else memory

    private fun accepts(index: Int, stack: ItemStack): Boolean {
        if (index !in 0..8 || stack.isEmpty) return false
        val targets = if (overridden()) (0 until 9).map(grid::getItem) else memory
        if (targets[index].isEmpty || !ItemStack.isSameItemSameComponents(targets[index], stack)) return false
        val count = grid.getItem(index).count
        return targets.indices.none { it != index && ItemStack.isSameItemSameComponents(targets[it], stack) && grid.getItem(it).count < count }
    }

    fun consume(player: Player? = null): Boolean {
        val level = level ?: return false
        val recipe = currentMatch()?.recipe ?: return false
        val positioned = input()
        val input = positioned.input()
        val output = recipe.value().assemble(input, level.registryAccess())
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
                    player != null -> if (!player.inventory.add(remainder)) player.drop(remainder, false)
                    else -> Block.popResource(level, worldPosition.above(), remainder)
                }
            }
            if (player != null) {
                output.onCraftedBy(level, player, output.count)
                player.awardRecipes(listOf(recipe))
            }
        } finally { consuming = false }
        sync()
        viewers.toList().forEach(MagneticCraftingMenu::updateResult)
        return true
    }

    val automation: IItemHandler = object : IItemHandler {
        override fun getSlots() = 10
        override fun getSlotLimit(slot: Int) = 64
        override fun getStackInSlot(slot: Int): ItemStack = if (slot < 9) grid.getItem(slot) else if (!buffer.isEmpty) buffer else currentResult
        override fun isItemValid(slot: Int, stack: ItemStack) = accepts(slot, stack)
        override fun insertItem(slot: Int, stack: ItemStack, simulate: Boolean): ItemStack {
            if (!accepts(slot, stack)) return stack
            val current = grid.getItem(slot)
            if (!current.isEmpty && !ItemStack.isSameItemSameComponents(current, stack)) return stack
            val count = minOf(stack.count, stack.maxStackSize - current.count)
            if (count <= 0) return stack
            if (!simulate) grid.setItem(slot, stack.copyWithCount(current.count + count))
            return stack.copyWithCount(stack.count - count)
        }
        override fun extractItem(slot: Int, amount: Int, simulate: Boolean): ItemStack {
            if (slot != 9 || amount <= 0 || buffer.isEmpty && !matchesMemory()) return ItemStack.EMPTY
            val output = getStackInSlot(9).copy()
            if (output.isEmpty) return ItemStack.EMPTY
            val taken = output.split(minOf(amount, output.count))
            if (!simulate) {
                if (buffer.isEmpty && !consume()) return ItemStack.EMPTY
                buffer = output
                setChanged()
            }
            return taken
        }
    }

    fun watch(menu: MagneticCraftingMenu) { viewers.add(menu) }
    fun unwatch(menu: MagneticCraftingMenu) { viewers.remove(menu) }
    override fun getDisplayName() = blockState.block.name
    override fun createMenu(id: Int, inventory: Inventory, player: Player) = MagneticCraftingMenu(id, inventory, this)
    override fun broken() {
        val level = level ?: return
        for (i in 0 until 9) Containers.dropItemStack(level, worldPosition.x.toDouble(), worldPosition.y.toDouble(), worldPosition.z.toDouble(),
            grid.removeItemNoUpdate(i))
        Containers.dropItemStack(level, worldPosition.x.toDouble(), worldPosition.y.toDouble(), worldPosition.z.toDouble(), buffer)
        buffer = ItemStack.EMPTY
    }
    override fun saveAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.saveAdditional(tag, registries)
        val items = NonNullList.withSize(18, ItemStack.EMPTY)
        for (i in 0 until 9) { items[i] = grid.getItem(i); items[i + 9] = memory[i] }
        ContainerHelper.saveAllItems(tag, items, registries)
        tag.put("Buffer", buffer.saveOptional(registries))
    }
    override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.loadAdditional(tag, registries)
        val items = NonNullList.withSize(18, ItemStack.EMPTY)
        ContainerHelper.loadAllItems(tag, items, registries)
        consuming = true
        try { for (i in 0 until 9) { grid.setItem(i, items[i]); memory[i] = items[i + 9] } } finally { consuming = false }
        remembered = null
        buffer = ItemStack.parseOptional(registries, tag.getCompound("Buffer"))
    }
}

class MagneticCraftingMenu(id: Int, val inventory: Inventory,
    val table: MagneticCraftingBlockEntity) : AbstractContainerMenu(UtilityRegistries.CRAFTING_MENU.get(), id) {
    private val result = ResultContainer()
    init {
        addSlot(object : Slot(result, 0, 124, 33) {
            override fun mayPlace(stack: ItemStack) = false
            override fun onTake(player: Player, stack: ItemStack) { if (!player.level().isClientSide) table.consume(player) }
        })
        for (y in 0 until 3) for (x in 0 until 3) addSlot(Slot(table.grid, x + y * 3, 30 + x * 18, 17 + y * 18))
        for (y in 0 until 3) for (x in 0 until 9) addSlot(Slot(inventory, 9 + x + y * 9, 8 + x * 18, 84 + y * 18))
        for (x in 0 until 9) addSlot(Slot(inventory, x, 8 + x * 18, 142))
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
        if (index == 0 && !stack.isEmpty) player.drop(stack, false)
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
