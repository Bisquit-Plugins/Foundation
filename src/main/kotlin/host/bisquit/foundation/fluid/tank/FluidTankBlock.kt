package host.bisquit.foundation.fluid.tank

import host.bisquit.foundation.fluid.fluidHandler
import host.bisquit.foundation.fluid.pipe.FluidPipes
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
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
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.EntityBlock
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityTicker
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.block.state.properties.BooleanProperty
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.shapes.CollisionContext
import net.neoforged.neoforge.transfer.fluid.FluidUtil

class FluidTankBlock(properties: Properties) : Block(properties), EntityBlock {
    init {
        registerDefaultState(stateDefinition.any().setValue(UP, false).setValue(DOWN, false))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(UP, DOWN)
    }

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) = SHAPE
    override fun getStateForPlacement(context: BlockPlaceContext): BlockState = defaultBlockState()
        .setValue(UP, context.level.getBlockState(context.clickedPos.above()).block is FluidTankBlock)
        .setValue(DOWN, context.level.getBlockState(context.clickedPos.below()).block is FluidTankBlock)

    override fun updateShape(state: BlockState, level: LevelReader, ticks: ScheduledTickAccess, pos: BlockPos, side: Direction,
        neighborPos: BlockPos, neighbor: BlockState, random: RandomSource): BlockState {
        if (side.axis == Direction.Axis.Y) (level.getBlockEntity(pos) as? FluidTankBlockEntity)?.columnChanged()
        return when (side) {
            Direction.UP -> state.setValue(UP, neighbor.block is FluidTankBlock)
            Direction.DOWN -> state.setValue(DOWN, neighbor.block is FluidTankBlock)
            else -> state
        }
    }

    override fun newBlockEntity(pos: BlockPos, state: BlockState) = FluidTankBlockEntity(pos, state)
    override fun <T : BlockEntity> getTicker(level: Level, state: BlockState, type: BlockEntityType<T>): BlockEntityTicker<T>? =
        if (level.isClientSide || type != FluidPipes.TANK.get()) null
        else BlockEntityTicker { _, _, _, tank -> (tank as? FluidTankBlockEntity)?.tick() }

    override fun getLightEmission(state: BlockState, level: BlockGetter, pos: BlockPos): Int =
        (level.getBlockEntity(pos) as? FluidTankBlockEntity)?.contents?.let(FluidTankBlockEntity::light) ?: 0

    override fun affectNeighborsAfterRemoval(state: BlockState, level: ServerLevel, pos: BlockPos, movedByPiston: Boolean) =
        level.updateNeighbourForOutputSignal(pos, this)

    override fun useItemOn(stack: ItemStack, state: BlockState, level: Level, pos: BlockPos, player: Player, hand: InteractionHand,
        hit: BlockHitResult): InteractionResult {
        if (hand == InteractionHand.OFF_HAND || stack.fluidHandler == null) return InteractionResult.TRY_WITH_EMPTY_HAND
        if (level.isClientSide) return InteractionResult.SUCCESS
        val tank = level.getBlockEntity(pos) as? FluidTankBlockEntity ?: return InteractionResult.TRY_WITH_EMPTY_HAND
        return if (FluidUtil.interactWithFluidHandler(player, hand, pos, tank, null)) InteractionResult.CONSUME else InteractionResult.TRY_WITH_EMPTY_HAND
    }

    companion object {
        val UP: BooleanProperty = BlockStateProperties.UP
        val DOWN: BooleanProperty = BlockStateProperties.DOWN
        private val SHAPE = box(0.8, 0.0, 0.8, 15.2, 16.0, 15.2)
    }
}
