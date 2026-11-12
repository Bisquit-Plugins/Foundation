package host.bisquit.foundation.display

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.ItemInteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.EntityBlock
import net.minecraft.world.level.block.Rotation
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityTicker
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.block.state.properties.BooleanProperty
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.shapes.CollisionContext
import host.bisquit.foundation.machine.MachineBlock
import host.bisquit.foundation.oxygen.PartialSealableBlock

class DisplayBlock(properties: Properties) : Block(properties), EntityBlock, PartialSealableBlock {
    init {
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH)
            .setValue(UP, false).setValue(DOWN, false).setValue(LEFT, false).setValue(RIGHT, false))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(FACING, UP, DOWN, LEFT, RIGHT)
    }

    override fun getStateForPlacement(context: BlockPlaceContext) = defaultBlockState().setValue(FACING, context.horizontalDirection.opposite)

    override fun isSealed(level: BlockGetter, pos: BlockPos, state: BlockState, face: Direction) = true

    override fun rotate(state: BlockState, rotation: Rotation) = state.setValue(FACING, rotation.rotate(state.getValue(FACING)))
    override fun newBlockEntity(pos: BlockPos, state: BlockState) = DisplayBlockEntity(pos, state)

    override fun <T : BlockEntity> getTicker(level: Level, state: BlockState, type: BlockEntityType<T>): BlockEntityTicker<T>? =
        if (level.isClientSide || type !== DisplayFeature.SCREEN.get()) null
        else BlockEntityTicker { _, _, _, entity -> (entity as? DisplayBlockEntity)?.tick() }

    override fun useWithoutItem(state: BlockState, level: Level, pos: BlockPos, player: Player, hit: BlockHitResult): InteractionResult {
        if (!level.isClientSide) (level.getBlockEntity(pos) as? DisplayBlockEntity)?.changeChannel()
        return InteractionResult.sidedSuccess(level.isClientSide)
    }

    override fun useItemOn(stack: ItemStack, state: BlockState, level: Level, pos: BlockPos, player: Player, hand: InteractionHand,
        hit: BlockHitResult): ItemInteractionResult {
        if (!MachineBlock.isWrench(stack)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
        if (!level.isClientSide) {
            val facing = state.getValue(FACING)
            level.setBlock(pos, defaultBlockState().setValue(FACING, if (facing.axis.isHorizontal) facing.clockWise else Direction.NORTH), Block.UPDATE_ALL)
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide)
    }

    override fun neighborChanged(state: BlockState, level: Level, pos: BlockPos, block: Block, from: BlockPos, moving: Boolean) {
        if (!level.isClientSide) (level.getBlockEntity(pos) as? DisplayBlockEntity)?.refreshConnections()
    }

    override fun onRemove(state: BlockState, level: Level, pos: BlockPos, next: BlockState, moving: Boolean) {
        if (!level.isClientSide && (!state.`is`(next.block) || state.getValue(FACING) != next.getValue(FACING)))
            (level.getBlockEntity(pos) as? DisplayBlockEntity)?.breakScreen()
        super.onRemove(state, level, pos, next, moving)
    }

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) = SHAPES.getValue(state.getValue(FACING))

    companion object {
        val FACING = BlockStateProperties.FACING
        val UP = BlockStateProperties.UP
        val DOWN = BlockStateProperties.DOWN
        val LEFT = BooleanProperty.create("left")
        val RIGHT = BooleanProperty.create("right")
        private const val FRONT = 0.094 * 16
        private const val BACK = 16 - FRONT
        private val SHAPES = mapOf(
            Direction.DOWN to box(0.0, 0.0, 0.0, 16.0, BACK, 16.0),
            Direction.UP to box(0.0, FRONT, 0.0, 16.0, 16.0, 16.0),
            Direction.NORTH to box(0.0, 0.0, FRONT, 16.0, 16.0, 16.0),
            Direction.SOUTH to box(0.0, 0.0, 0.0, 16.0, 16.0, BACK),
            Direction.WEST to box(FRONT, 0.0, 0.0, 16.0, 16.0, 16.0),
            Direction.EAST to box(0.0, 0.0, 0.0, BACK, 16.0, 16.0),
        )
    }
}
