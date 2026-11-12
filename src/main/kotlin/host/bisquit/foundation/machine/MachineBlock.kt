package host.bisquit.foundation.machine

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.block.FacingBlock
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceLocation
import net.minecraft.tags.TagKey
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.ItemInteractionResult
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.EntityBlock
import net.minecraft.world.level.block.Rotation
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityTicker
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.BlockHitResult
import java.util.function.Supplier

/**
 * The block of a machine: faces the player when placed, opens the machine's menu, turns a quarter clockwise when hit
 * with a wrench, and drops its contents when broken. [entity] is the block entity type from a [MachineFamily].
 */
open class MachineBlock(properties: Properties, private val entity: Supplier<out BlockEntityType<out MachineBlockEntity>>) :
    FacingBlock(properties), EntityBlock {
    override fun newBlockEntity(pos: BlockPos, state: BlockState): BlockEntity? = entity.get().create(pos, state)

    override fun <T : BlockEntity> getTicker(level: Level, state: BlockState, type: BlockEntityType<T>): BlockEntityTicker<T>? =
        if (level.isClientSide || type !== entity.get()) null
        else BlockEntityTicker { _, _, _, machine -> (machine as? MachineBlockEntity)?.serverTick() }

    override fun useWithoutItem(state: BlockState, level: Level, pos: BlockPos, player: Player, hit: BlockHitResult): InteractionResult {
        val machine = level.getBlockEntity(pos) as? MachineBlockEntity
        if (machine?.menuType == null) return InteractionResult.PASS
        if (!level.isClientSide) player.openMenu(machine, pos)
        return InteractionResult.sidedSuccess(level.isClientSide)
    }

    override fun useItemOn(
        stack: ItemStack, state: BlockState, level: Level, pos: BlockPos, player: Player, hand: InteractionHand, hit: BlockHitResult,
    ): ItemInteractionResult {
        if (!isWrench(stack)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
        if (!level.isClientSide) {
            if (player.isShiftKeyDown) (level.getBlockEntity(pos) as? MachineBlockEntity)?.cyclePowerSides()
            else level.setBlockAndUpdate(pos, state.rotate(Rotation.CLOCKWISE_90))
            stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand))
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide)
    }

    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, oldState: BlockState, moving: Boolean) {
        if (oldState.`is`(this) && oldState.getValue(FACING) != state.getValue(FACING)) level.invalidateCapabilities(pos)
    }

    override fun onRemove(state: BlockState, level: Level, pos: BlockPos, newState: BlockState, moving: Boolean) {
        if (!state.`is`(newState.block)) (level.getBlockEntity(pos) as? MachineBlockEntity)?.dropInventory(level, pos)
        super.onRemove(state, level, pos, newState, moving)
    }

    companion object {
        private val WRENCHES: TagKey<Item> = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "tools/wrench"))
        private val STANDARD_WRENCH = Foundation.id("standard_wrench")

        fun isWrench(stack: ItemStack) = stack.`is`(WRENCHES) || BuiltInRegistries.ITEM.getKey(stack.item) == STANDARD_WRENCH
    }
}
