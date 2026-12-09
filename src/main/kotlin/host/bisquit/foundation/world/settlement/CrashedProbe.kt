package host.bisquit.foundation.world.settlement

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.block.FacingBlock
import host.bisquit.foundation.machine.holdsEnergy
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.HolderLookup
import net.minecraft.core.NonNullList
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceKey
import net.minecraft.util.RandomSource
import net.minecraft.world.Container
import net.minecraft.world.ContainerHelper
import net.minecraft.world.Containers
import net.minecraft.world.InteractionResult
import net.minecraft.world.SimpleContainer
import net.minecraft.world.WorldlyContainer
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.EntityBlock
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.material.MapColor
import net.minecraft.world.phys.BlockHitResult

class CrashedProbeBlock : FacingBlock(Properties.of().mapColor(MapColor.METAL).strength(4.5f, 0.5f)
    .sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()), EntityBlock {
    override fun newBlockEntity(pos: BlockPos, state: BlockState) = CrashedProbeBlockEntity(pos, state)
    override fun useWithoutItem(state: BlockState, level: Level, pos: BlockPos, player: Player, hit: BlockHitResult): InteractionResult {
        if (!level.isClientSide) (level.getBlockEntity(pos) as? CrashedProbeBlockEntity)?.let(player::openMenu)
        return InteractionResult.sidedSuccess(level.isClientSide)
    }
    override fun onRemove(state: BlockState, level: Level, pos: BlockPos, replacement: BlockState, moving: Boolean) {
        if (!state.`is`(replacement.block)) {
            val probe = level.getBlockEntity(pos) as? CrashedProbeBlockEntity
            if (probe != null) {
                Containers.dropContents(level, pos, probe)
                if (probe.dropCore && !level.isClientSide)
                    popResource(level, pos, ItemStack(BuiltInRegistries.ITEM.getValue(Foundation.id("radioisotope_core"))))
            }
        }
        super.onRemove(state, level, pos, replacement, moving)
    }
    override fun animateTick(state: BlockState, level: Level, pos: BlockPos, random: RandomSource) {
        level.addParticle(ParticleTypes.SMOKE, pos.x + 0.65, pos.y + 1.0, pos.z + 0.9, 0.0, 0.0, 0.0)
        level.addParticle(ParticleTypes.SMOKE, pos.x + 0.2, pos.y + 1.0, pos.z + 0.2, 0.0, 0.0, 0.0)
        level.addParticle(ParticleTypes.SMOKE, pos.x + 1.0, pos.y + 0.25, pos.z + 0.5, 0.0, 0.0, 0.0)
    }
}

class CrashedProbeBlockEntity(pos: BlockPos, state: BlockState) : RandomizableContainerBlockEntity(Settlements.PROBE.get(), pos, state), WorldlyContainer {
    private var contents = NonNullList.withSize(6, ItemStack.EMPTY)
    var dropCore = false
    override fun getContainerSize() = 6
    override fun getDefaultName() = Component.translatable("container.foundation.crashed_probe")
    override fun getItems() = contents
    override fun setItems(items: NonNullList<ItemStack>) { contents = items }
    override fun createMenu(id: Int, inventory: Inventory) = CrashedProbeMenu(id, inventory, this)
    override fun getSlotsForFace(side: Direction) = intArrayOf()
    override fun canPlaceItemThroughFace(slot: Int, stack: ItemStack, side: Direction?) = false
    override fun canTakeItemThroughFace(slot: Int, stack: ItemStack, side: Direction) = false
    override fun saveAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.saveAdditional(tag, registries)
        tag.putBoolean("DropCore", dropCore)
        if (!trySaveLootTable(tag)) ContainerHelper.saveAllItems(tag, contents, registries)
    }
    override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.loadAdditional(tag, registries)
        dropCore = tag.getBoolean("DropCore")
        contents = NonNullList.withSize(6, ItemStack.EMPTY)
        if (!tryLoadLootTable(tag)) ContainerHelper.loadAllItems(tag, contents, registries)
    }
    companion object { val LOOT = ResourceKey.create(Registries.LOOT_TABLE, Foundation.id("chests/crashed_probe")) }
}

class CrashedProbeMenu(id: Int, inventory: Inventory, private val container: Container = SimpleContainer(6)) :
    AbstractContainerMenu(Settlements.PROBE_MENU.get(), id) {
    init {
        checkContainerSize(container, 6)
        container.startOpen(inventory.player)
        for (i in 0..5) addSlot(Slot(container, i, 35 + i * 18, 18))
        for (row in 0..2) for (column in 0..8) addSlot(Slot(inventory, column + row * 9 + 9, 8 + column * 18, 52 + row * 18))
        for (i in 0..8) addSlot(Slot(inventory, i, 8 + i * 18, 110))
    }
    override fun stillValid(player: Player) = player.isAlive &&
        (container !is CrashedProbeBlockEntity || container.level === player.level() && player.level().isLoaded(container.blockPos)) &&
        container.stillValid(player)
    override fun removed(player: Player) { super.removed(player); container.stopOpen(player) }
    override fun quickMoveStack(player: Player, index: Int): ItemStack {
        val slot = slots.getOrNull(index) ?: return ItemStack.EMPTY
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY
        val stack = slot.item
        val copy = stack.copy()
        val moved = when {
            index == 0 -> moveItemStackTo(stack, 6, 42, true)
            holdsEnergy(stack) -> moveItemStackTo(stack, 0, 1, false)
            index < 33 -> moveItemStackTo(stack, 33, 42, false)
            else -> moveItemStackTo(stack, 6, 33, false)
        }
        if (!moved || stack.count == copy.count) return ItemStack.EMPTY
        if (stack.isEmpty) slot.setByPlayer(ItemStack.EMPTY) else slot.setChanged()
        slot.onTake(player, stack)
        return copy
    }
}
