package host.bisquit.foundation.content.asteroids

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.util.RandomSource
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.ScheduledTickAccess
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Mirror
import net.minecraft.world.level.block.NetherWartBlock
import net.minecraft.world.level.block.Rotation
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.VoxelShape

internal class WalkwayBlock(properties: Properties, private val connectsDown: Boolean = false) : Block(properties) {
    init {
        registerDefaultState(CONNECTIONS.fold(stateDefinition.any()) { state, property -> state.setValue(property, false) })
    }
    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) { CONNECTIONS.forEach { builder.add(it) } }
    private fun connected(level: BlockGetter, pos: BlockPos, direction: Direction): Boolean {
        if (direction == Direction.DOWN && !connectsDown) return false
        val neighbor = pos.relative(direction)
        val state = level.getBlockState(neighbor)
        return state.block is WalkwayBlock || state.isFaceSturdy(level, neighbor, direction.opposite)
    }
    override fun getStateForPlacement(context: BlockPlaceContext): BlockState =
        DIRECTIONS.zip(CONNECTIONS).fold(defaultBlockState()) { state, (direction, property) ->
            state.setValue(property, connected(context.level, context.clickedPos, direction))
        }
    override fun updateShape(state: BlockState, level: LevelReader, ticks: ScheduledTickAccess, pos: BlockPos, direction: Direction,
        neighborPos: BlockPos, neighborState: BlockState, random: RandomSource): BlockState {
        val index = DIRECTIONS.indexOf(direction)
        return if (index < 0) state else state.setValue(CONNECTIONS[index], connected(level, pos, direction))
    }
    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape =
        if (state.getValue(BlockStateProperties.DOWN)) FULL else RAISED
    override fun rotate(state: BlockState, rotation: Rotation): BlockState =
        Direction.Plane.HORIZONTAL.fold(state) { result, direction ->
            result.setValue(CONNECTIONS[DIRECTIONS.indexOf(rotation.rotate(direction))], state.getValue(CONNECTIONS[DIRECTIONS.indexOf(direction)]))
        }
    override fun mirror(state: BlockState, mirror: Mirror): BlockState =
        Direction.Plane.HORIZONTAL.fold(state) { result, direction ->
            result.setValue(CONNECTIONS[DIRECTIONS.indexOf(mirror.mirror(direction))], state.getValue(CONNECTIONS[DIRECTIONS.indexOf(direction)]))
        }
    companion object {
        private val FULL = box(0.0, 0.0, 0.0, 16.0, 16.0, 16.0)
        private val RAISED = box(0.0, 5.12, 0.0, 16.0, 16.0, 16.0)
        private val DIRECTIONS = listOf(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.DOWN)
        private val CONNECTIONS = listOf(BlockStateProperties.NORTH, BlockStateProperties.EAST, BlockStateProperties.SOUTH, BlockStateProperties.WEST,
            BlockStateProperties.DOWN)
    }
}

internal class SpaceWartBlock(properties: Properties) : NetherWartBlock(properties) {
    override fun isRandomlyTicking(state: BlockState) = false
}
