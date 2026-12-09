package host.bisquit.foundation.crafting

import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.util.Prediction
import net.minecraft.world.Container
import net.minecraft.world.SimpleContainer
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.fluid.CanisterItem
import host.bisquit.foundation.race.SpaceRaces

/** One ephemeral crafting matrix for any page. Changing pages or closing drops its remaining ingredients. */
class WorkbenchMenu(id: Int, val playerInventory: Inventory, val pos: BlockPos, val page: SchematicPage) :
    AbstractContainerMenu(CraftingFeature.workbenchMenu.get(), id) {
    private val player get() = playerInventory.player
    val matrix = object : SimpleContainer(page.matrixSize) {
        override fun getMaxStackSize() = if (page.result == null) 64 else 1

        override fun setChanged() {
            super.setChanged()
            slotsChanged(this)
        }
    }
    private val result = SimpleContainer(1)
    private var consuming = false
    private val resultIndex: Int?
    private val playerStart: Int

    init {
        resultIndex = page.result?.let { location ->
            addSlot(object : Slot(result, 0, location.x, location.y) {
                override fun mayPlace(stack: ItemStack) = false
                override fun mayPickup(player: Player) = allowed(player) && (player.level().isClientSide || currentRecipe() != null)
                override fun onTake(player: Player, stack: ItemStack) = consume(player, stack)
            })
            0
        }
        page.slots.forEach { location ->
            addSlot(object : Slot(matrix, location.index, location.x, location.y) {
                override fun mayPlace(stack: ItemStack) = accepts(location.index, stack)
            })
        }
        playerStart = slots.size
        repeat(3) { row -> repeat(9) { column ->
            addSlot(Slot(playerInventory, 9 + column + row * 9, page.inventoryX + column * 18, page.inventoryY + row * 18))
        } }
        repeat(9) { addSlot(Slot(playerInventory, it, page.inventoryX + it * 18, page.hotbarY)) }
        updateResult()
    }

    private fun input() = WorkbenchInput(page.id, List(matrix.containerSize) { matrix.getItem(it) })

    /** Recipes live on the server only; the client leaves matching to it. */
    private val serverLevel get() = player.level() as? ServerLevel

    private fun currentRecipe() =
        serverLevel?.let { level -> level.recipeAccess().getRecipeFor(Workbenches.RECIPES.get(), input(), level).orElse(null)?.value() }

    private fun allowed(player: Player) = UnlockedSchematics.of(player).canOpen(page)

    private fun accepts(index: Int, stack: ItemStack): Boolean {
        if (page.result == null) {
            val id = BuiltInRegistries.ITEM.getKey(stack.item)
            return id.namespace == Foundation.ID &&
                (SchematicPages.all.any { it.schematic == id.path } || id.path == "schematic_port_nuclear_reactor")
        }
        return serverLevel?.recipeAccess()?.recipeMap()?.byType(Workbenches.RECIPES.get())
            ?.any { it.value().page == page.id && it.value().inputs[index]?.test(stack) == true } ?: true
    }

    override fun slotsChanged(container: Container) {
        if (!consuming) updateResult()
        super.slotsChanged(container)
    }

    private fun updateResult() {
        if (!player.level().isClientSide) {
            result.setItem(0, if (allowed(player)) currentRecipe()?.result?.copy() ?: ItemStack.EMPTY else ItemStack.EMPTY)
            broadcastChanges()
        }
    }

    private fun consume(player: Player, stack: ItemStack) {
        if (player.level().isClientSide || !allowed(player)) return
        val recipe = currentRecipe() ?: return
        if (!ItemStack.isSameItemSameComponents(stack, recipe.result)) return
        consuming = true
        for (location in page.slots) {
            val ingredient = matrix.getItem(location.index)
            if (ingredient.isEmpty) continue
            val remainder = if (ingredient.item is CanisterItem) ItemStack.EMPTY else ingredient.craftingRemainder?.create() ?: ItemStack.EMPTY
            matrix.removeItem(location.index, 1)
            if (!remainder.isEmpty && !player.inventory.add(remainder)) {
                if (matrix.getItem(location.index).isEmpty) matrix.setItem(location.index, remainder) else player.drop(remainder, false, Prediction.SERVER_ONLY)
            }
        }
        consuming = false
        stack.onCraftedBy(player, stack.count)
        updateResult()
    }

    override fun quickMoveStack(player: Player, index: Int): ItemStack {
        if (index !in slots.indices || !allowed(player)) return ItemStack.EMPTY
        val slot = slots[index]
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY
        val stack = slot.item
        val original = stack.copy()
        if (index < playerStart) {
            if (!moveItemStackTo(stack, playerStart, slots.size, resultIndex == null)) return ItemStack.EMPTY
        } else {
            for (target in (if (resultIndex == null) 0 else 1) until playerStart) {
                if (slots[target].mayPlace(stack)) moveItemStackTo(stack, target, target + 1, false)
                if (stack.count != original.count) break
            }
            if (stack.count == original.count) {
                val hotbar = slots.size - 9
                if (index < hotbar) moveItemStackTo(stack, hotbar, slots.size, false)
                else moveItemStackTo(stack, playerStart, hotbar, false)
            }
        }
        if (stack.count == original.count) return ItemStack.EMPTY
        if (stack.isEmpty) slot.setByPlayer(ItemStack.EMPTY) else slot.setChanged()
        slot.onTake(player, original.copyWithCount(original.count - stack.count))
        if (index == resultIndex && !stack.isEmpty) player.drop(stack, false, Prediction.SERVER_ONLY)
        return original
    }

    override fun clickMenuButton(player: Player, id: Int): Boolean {
        if (player.level().isClientSide || !player.isAlive || player.isSpectator || player.containerMenu !== this || !stillValid(player)) return false
        if (id == UNLOCK && page == SchematicPages.add) {
            val item = matrix.getItem(0)
            val unlock = SchematicPages.forItem(item) ?: return false
            if (!UnlockedSchematics.unlock(player, unlock)) return false
            if (player is ServerPlayer) SpaceRaces.shareSchematic(player, unlock)
            matrix.removeItem(0, 1)
            return true
        }
        if (id != PREVIOUS && id != NEXT) return false
        val pages = UnlockedSchematics.of(player).available
        if (pages.isEmpty()) return false
        val next = Math.floorMod(pages.indexOf(page) + if (id == NEXT) 1 else -1, pages.size)
        return Workbenches.open(player, pos, pages[next])
    }

    override fun removed(player: Player) {
        super.removed(player)
        if (!player.level().isClientSide) for (index in 0 until matrix.containerSize) {
            val stack = matrix.removeItemNoUpdate(index)
            if (!stack.isEmpty) player.drop(stack, false, Prediction.SERVER_ONLY)
        }
    }

    override fun stillValid(player: Player) = player.isAlive && allowed(player) && player.level().isLoaded(pos) && player.level()
        .getBlockEntity(pos) is WorkbenchBlockEntity &&
        player.distanceToSqr(pos.x + 0.5, pos.y + 0.5, pos.z + 0.5) <= 64.0

    companion object {
        const val PREVIOUS = 0
        const val NEXT = 1
        const val UNLOCK = 2
    }
}
