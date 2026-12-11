package host.bisquit.foundation.dungeon

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.sounds.SoundEvents
import net.minecraft.util.RandomSource
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.ScheduledTickAccess
import net.minecraft.world.level.block.ChestBlock
import net.minecraft.world.level.block.sounds.BlockSoundSets
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.ChestType
import net.minecraft.world.level.material.MapColor
import net.minecraft.world.phys.BlockHitResult

class DungeonChestBlock(val tier: DungeonTier) : ChestBlock(
    { DungeonFeature.CHEST.get() }, SoundEvents.CHEST_OPEN, SoundEvents.CHEST_CLOSE,
    Properties.of().mapColor(MapColor.STONE).strength(100000f, 100000f).sound(BlockSoundSets.STONE).noOcclusion(),
) {
    override fun newBlockEntity(pos: BlockPos, state: BlockState) = DungeonChestBlockEntity(pos, state)

    override fun getStateForPlacement(context: BlockPlaceContext): BlockState = super.getStateForPlacement(context).setValue(TYPE, ChestType.SINGLE)
    override fun updateShape(state: BlockState, level: LevelReader, ticks: ScheduledTickAccess, pos: BlockPos, side: Direction,
        neighborPos: BlockPos, neighbor: BlockState, random: RandomSource) =
        super.updateShape(state, level, ticks, pos, side, neighborPos, neighbor, random).setValue(TYPE, ChestType.SINGLE)

    override fun getDestroyProgress(state: BlockState, player: Player, level: BlockGetter, pos: BlockPos) = 0f

    override fun useItemOn(stack: ItemStack, state: BlockState, level: Level, pos: BlockPos, player: Player, hand: InteractionHand,
        hit: BlockHitResult): InteractionResult {
        val chest = level.getBlockEntity(pos) as? DungeonChestBlockEntity ?: return InteractionResult.FAIL
        if (!level.isClientSide && chest.tryUnlock(player, stack)) super.useWithoutItem(state, level, pos, player, hit)
        return InteractionResult.SUCCESS
    }

    override fun useWithoutItem(state: BlockState, level: Level, pos: BlockPos, player: Player, hit: BlockHitResult): InteractionResult {
        val chest = level.getBlockEntity(pos) as? DungeonChestBlockEntity ?: return InteractionResult.PASS
        if (!level.isClientSide && !chest.tryUnlock(player, ItemStack.EMPTY)) return InteractionResult.CONSUME
        return super.useWithoutItem(state, level, pos, player, hit)
    }
}
