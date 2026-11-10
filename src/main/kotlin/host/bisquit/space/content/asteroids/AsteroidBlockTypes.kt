package host.bisquit.space.content.asteroids

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.LevelAccessor
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.NetherWartBlock
import net.minecraft.world.level.block.Mirror
import net.minecraft.world.level.block.Rotation
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.VoxelShape

internal class AsteroidShapeBlock(properties: Properties, private val shape: VoxelShape) : Block(properties) {
    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) = shape
}

internal class BeamReceiverBlock(properties: Properties) : Block(properties) {
    init { registerDefaultState(stateDefinition.any().setValue(FACING, Direction.DOWN)) }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) { builder.add(FACING) }
    override fun getStateForPlacement(context: BlockPlaceContext): BlockState =
        defaultBlockState().setValue(FACING, context.clickedFace.opposite)
    override fun rotate(state: BlockState, rotation: Rotation): BlockState = state.setValue(FACING, rotation.rotate(state.getValue(FACING)))
    override fun mirror(state: BlockState, mirror: Mirror): BlockState = state.rotate(mirror.getRotation(state.getValue(FACING)))
    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape = when (state.getValue(FACING)) {
        Direction.UP -> box(4.8, 4.8, 4.8, 11.2, 16.0, 11.2)
        Direction.DOWN -> box(3.2, 0.0, 3.2, 12.8, 6.72, 12.8)
        Direction.NORTH -> box(3.2, 3.2, 0.0, 12.8, 12.8, 6.72)
        Direction.SOUTH -> box(3.2, 3.2, 9.28, 12.8, 12.8, 16.0)
        Direction.WEST -> box(0.0, 3.2, 3.2, 6.72, 12.8, 12.8)
        Direction.EAST -> box(9.28, 3.2, 3.2, 16.0, 12.8, 12.8)
    }

    companion object { val FACING = BlockStateProperties.FACING }
}

internal class TelepadPartBlock(properties: Properties) : Block(properties) {
    init { registerDefaultState(stateDefinition.any().setValue(TOP, false).setValue(CONNECTABLE, false)) }
    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) { builder.add(TOP, CONNECTABLE) }
    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape =
        if (state.getValue(TOP)) box(0.0, 8.8, 0.0, 16.0, 16.0, 16.0) else box(0.0, 0.0, 0.0, 16.0, 3.2, 16.0)
    companion object {
        val TOP = net.minecraft.world.level.block.state.properties.BooleanProperty.create("top")
        val CONNECTABLE = net.minecraft.world.level.block.state.properties.BooleanProperty.create("connectable")
    }
}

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
    override fun updateShape(state: BlockState, direction: Direction, neighborState: BlockState, level: LevelAccessor, pos: BlockPos, neighborPos: BlockPos): BlockState {
        val index = DIRECTIONS.indexOf(direction)
        return if (index < 0) state else state.setValue(CONNECTIONS[index], connected(level, pos, direction))
    }
    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape =
        box(0.0, if (state.getValue(BlockStateProperties.DOWN)) 0.0 else 5.12, 0.0, 16.0, 16.0, 16.0)
    override fun rotate(state: BlockState, rotation: Rotation): BlockState =
        Direction.Plane.HORIZONTAL.fold(state) { result, direction ->
            result.setValue(CONNECTIONS[DIRECTIONS.indexOf(rotation.rotate(direction))], state.getValue(CONNECTIONS[DIRECTIONS.indexOf(direction)]))
        }
    override fun mirror(state: BlockState, mirror: Mirror): BlockState =
        Direction.Plane.HORIZONTAL.fold(state) { result, direction ->
            result.setValue(CONNECTIONS[DIRECTIONS.indexOf(mirror.mirror(direction))], state.getValue(CONNECTIONS[DIRECTIONS.indexOf(direction)]))
        }
    companion object {
        private val DIRECTIONS = listOf(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.DOWN)
        private val CONNECTIONS = listOf(BlockStateProperties.NORTH, BlockStateProperties.EAST, BlockStateProperties.SOUTH, BlockStateProperties.WEST, BlockStateProperties.DOWN)
    }
}

internal class SpaceWartBlock(properties: Properties) : NetherWartBlock(properties) {
    override fun isRandomlyTicking(state: BlockState) = false
}
