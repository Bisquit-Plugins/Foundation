package host.bisquit.foundation.utility

import host.bisquit.foundation.core.block.FacingBlock
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.util.RandomSource
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.RepeaterBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.block.state.properties.BooleanProperty
import net.minecraft.world.level.storage.loot.LootParams
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.Shapes

class ConcealedRedstoneBlock(properties: Properties) : Block(properties) {
    private var emitting = true

    init { registerDefaultState(stateDefinition.any().setValue(POWER, 0)) }
    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) { builder.add(POWER) }
    override fun isSignalSource(state: BlockState) = emitting
    override fun getSignal(state: BlockState, level: BlockGetter, pos: BlockPos, side: Direction) = if (emitting) state.getValue(POWER) else 0
    override fun getDirectSignal(state: BlockState, level: BlockGetter, pos: BlockPos, side: Direction) = getSignal(state, level, pos, side)
    override fun canConnectRedstone(state: BlockState, level: BlockGetter, pos: BlockPos, side: Direction?) = true
    override fun getLightBlock(state: BlockState, level: BlockGetter, pos: BlockPos) = 0

    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, old: BlockState, moving: Boolean) {
        if (!old.`is`(this)) update(level, pos)
    }
    override fun neighborChanged(state: BlockState, level: Level, pos: BlockPos, block: Block, from: BlockPos, moving: Boolean) = update(level, pos)
    override fun onRemove(state: BlockState, level: Level, pos: BlockPos, newState: BlockState, moving: Boolean) {
        super.onRemove(state, level, pos, newState, moving)
        if (!newState.`is`(this) && !level.isClientSide) notify(level, pos)
    }

    private fun update(level: Level, pos: BlockPos) {
        if (level.isClientSide || !level.getBlockState(pos).`is`(this)) return
        emitting = false
        val direct = try { level.getBestNeighborSignal(pos) } finally { emitting = true }
        var neighbors = 0
        fun strength(at: BlockPos) {
            val state = level.getBlockState(at)
            if (state.`is`(this)) neighbors = maxOf(neighbors, state.getValue(POWER))
        }
        for (direction in Direction.Plane.HORIZONTAL) {
            val next = pos.relative(direction)
            strength(next)
            if (level.getBlockState(next).isRedstoneConductor(level, next)) {
                if (!level.getBlockState(pos.above()).isRedstoneConductor(level, pos.above())) strength(next.above())
            } else strength(next.below())
        }
        val power = maxOf(direct, neighbors - 1, 0)
        val state = level.getBlockState(pos)
        if (state.getValue(POWER) != power) {
            level.setBlock(pos, state.setValue(POWER, power), UPDATE_CLIENTS)
            notify(level, pos)
        }
    }

    private fun notify(level: Level, pos: BlockPos) {
        level.updateNeighborsAt(pos, this)
        Direction.entries.forEach { level.updateNeighborsAt(pos.relative(it), this) }
    }

    companion object { val POWER = BlockStateProperties.POWER }
}

class ConcealedRepeaterBlock(properties: Properties) : RepeaterBlock(properties) {
    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) = Shapes.block()
    override fun canSurvive(state: BlockState, level: LevelReader, pos: BlockPos) = true
    override fun canSurviveOn(level: LevelReader, pos: BlockPos, state: BlockState) = true
    override fun getLightBlock(state: BlockState, level: BlockGetter, pos: BlockPos) = 0
    override fun animateTick(state: BlockState, level: Level, pos: BlockPos, random: RandomSource) {}
}

class PlayerDetectorBlock(properties: Properties) : UtilityBlock(properties, UtilityRegistries.DETECTOR) {
    init { registerDefaultState(stateDefinition.any().setValue(FacingBlock.FACING, Direction.NORTH).setValue(MOON, false).setValue(DETECTED, false)) }
    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) { builder.add(FacingBlock.FACING, MOON, DETECTED) }
    override fun getStateForPlacement(context: BlockPlaceContext) = defaultBlockState().setValue(FacingBlock.FACING, context.horizontalDirection.opposite)
    override fun isSignalSource(state: BlockState) = true
    override fun getSignal(state: BlockState, level: BlockGetter, pos: BlockPos, side: Direction) =
        if (!state.getValue(DETECTED) && (level !is Level || level.getDirectSignalTo(pos) == 0)) 15 else 0
    override fun getLightBlock(state: BlockState, level: BlockGetter, pos: BlockPos) = 0
    override fun getDrops(state: BlockState, params: LootParams.Builder) = emptyList<ItemStack>()

    companion object {
        val MOON = BooleanProperty.create("moon")
        val DETECTED = BooleanProperty.create("detected")
    }
}

class PlayerDetectorBlockEntity(pos: BlockPos, state: BlockState) : UtilityBlockEntity(UtilityRegistries.DETECTOR.get(), pos, state) {
    private var ticks = 24

    override fun tick() {
        val level = level ?: return
        if (level.isClientSide || ++ticks < 25) return
        ticks = 0
        val p = worldPosition
        val hysteresis = if (blockState.getValue(PlayerDetectorBlock.DETECTED)) 3.0 else 0.0
        val area = when (blockState.getValue(FacingBlock.FACING)) {
            Direction.NORTH -> AABB(p.x - 6.5, p.y - 6.0, p.z - 14.0, p.x + 7.5, p.y + 2.0, p.z.toDouble())
            Direction.SOUTH -> AABB(p.x - 6.5, p.y - 6.0, p.z + 1.0, p.x + 7.5, p.y + 2.0, p.z + 15.0)
            Direction.EAST -> AABB(p.x + 1.0, p.y - 6.0, p.z - 6.5, p.x + 15.0, p.y + 2.0, p.z + 7.5)
            else -> AABB(p.x - 14.0, p.y - 6.0, p.z - 6.5, p.x.toDouble(), p.y + 2.0, p.z + 7.5)
        }.inflate(hysteresis)
        val detected = level.getEntitiesOfClass(Player::class.java, area).any { !it.isSpectator }
        if (blockState.getValue(PlayerDetectorBlock.DETECTED) != detected) {
            level.setBlockAndUpdate(p, blockState.setValue(PlayerDetectorBlock.DETECTED, detected))
            level.updateNeighborsAt(p, blockState.block)
        }
    }
}
