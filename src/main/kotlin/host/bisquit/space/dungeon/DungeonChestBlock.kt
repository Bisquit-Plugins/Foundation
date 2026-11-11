package host.bisquit.space.dungeon

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.InteractionHand
import net.minecraft.world.ItemInteractionResult
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelAccessor
import net.minecraft.world.level.block.ChestBlock
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.ChestType
import net.minecraft.world.level.material.MapColor
import net.minecraft.world.phys.BlockHitResult

class DungeonChestBlock(val tier: DungeonTier) : ChestBlock(
    Properties.of().mapColor(MapColor.STONE).strength(100000f, 100000f).sound(SoundType.STONE).noOcclusion(),
    { DungeonFeature.CHEST.get() },
) {
    override fun newBlockEntity(pos: BlockPos, state: BlockState) = DungeonChestBlockEntity(pos, state)

    // Each dungeon chest has its own lock, reward and 27-slot inventory.
    override fun getStateForPlacement(context: BlockPlaceContext) = super.getStateForPlacement(context)?.setValue(TYPE, ChestType.SINGLE)
    override fun updateShape(state: BlockState, side: Direction, neighbor: BlockState, level: LevelAccessor, pos: BlockPos, neighborPos: BlockPos) =
        super.updateShape(state, side, neighbor, level, pos, neighborPos).setValue(TYPE, ChestType.SINGLE)

    override fun getDestroyProgress(state: BlockState, player: Player, level: BlockGetter, pos: BlockPos) =
        if ((level.getBlockEntity(pos) as? DungeonChestBlockEntity)?.locked == true) 0f
        else super.getDestroyProgress(state, player, level, pos)

    override fun useItemOn(stack: ItemStack, state: BlockState, level: Level, pos: BlockPos, player: Player, hand: InteractionHand, hit: BlockHitResult): ItemInteractionResult {
        val chest = level.getBlockEntity(pos) as? DungeonChestBlockEntity ?: return ItemInteractionResult.FAIL
        if (!level.isClientSide && chest.tryUnlock(player, stack)) super.useWithoutItem(state, level, pos, player, hit)
        return ItemInteractionResult.sidedSuccess(level.isClientSide)
    }

    override fun useWithoutItem(state: BlockState, level: Level, pos: BlockPos, player: Player, hit: BlockHitResult): InteractionResult {
        val chest = level.getBlockEntity(pos) as? DungeonChestBlockEntity ?: return InteractionResult.PASS
        if (!level.isClientSide && !chest.tryUnlock(player, ItemStack.EMPTY)) return InteractionResult.CONSUME
        return super.useWithoutItem(state, level, pos, player, hit)
    }
}
