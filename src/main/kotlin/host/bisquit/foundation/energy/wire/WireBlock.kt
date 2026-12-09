package host.bisquit.foundation.energy.wire

import host.bisquit.foundation.energy.TieredEnergy
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.RandomSource
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.ScheduledTickAccess
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.PipeBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.block.state.properties.BooleanProperty
import net.minecraft.world.level.redstone.Orientation
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.transfer.energy.EnergyHandler
import net.neoforged.neoforge.transfer.transaction.TransactionContext

/** The weakest wire limits the delivered power tier, not the amount transferred. [thickness] is in pixels. */
enum class WireTier(val tier: Int, val thickness: Float) {
    ALUMINUM(1, 3.84f),
    HEAVY(2, 6.4f),
}

/**
 * Aluminum wire. Joins other wires and any block that takes or gives FE on the touching side. A [switchable] wire
 * powered by redstone is [POWERED]: it conducts nothing, which cuts its network in two.
 */
open class WireBlock(val tier: WireTier, val switchable: Boolean, properties: Properties) : PipeBlock(tier.thickness, properties) {
    init {
        registerDefaultState(PROPERTY_BY_DIRECTION.values.fold(stateDefinition.any()) { state, side -> state.setValue(side, false) }.setValue(POWERED, false))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(NORTH, EAST, SOUTH, WEST, UP, DOWN, POWERED)
    }

    override fun getStateForPlacement(context: BlockPlaceContext): BlockState =
        connected(context.level, context.clickedPos, defaultBlockState().setValue(POWERED, switchable && context.level.hasNeighborSignal(context.clickedPos)))

    override fun updateShape(
        state: BlockState, level: LevelReader, ticks: ScheduledTickAccess, pos: BlockPos, side: Direction, neighborPos: BlockPos,
        neighbor: BlockState, random: RandomSource,
    ): BlockState = state.setValue(PROPERTY_BY_DIRECTION.getValue(side), connects(level, state, neighborPos, neighbor, side))

    override fun neighborChanged(state: BlockState, level: Level, pos: BlockPos, block: Block, orientation: Orientation?, moving: Boolean) {
        if (!switchable) return
        val powered = level.hasNeighborSignal(pos)
        if (powered != state.getValue(POWERED)) level.setBlock(pos, connected(level, pos, state.setValue(POWERED, powered)), UPDATE_ALL)
    }

    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, oldState: BlockState, moving: Boolean) {
        if (!oldState.`is`(this) || oldState.getValue(POWERED) != state.getValue(POWERED)) networkChanged(level, pos)
    }

    override fun affectNeighborsAfterRemoval(state: BlockState, level: ServerLevel, pos: BlockPos, moving: Boolean) = networkChanged(level, pos)

    private fun networkChanged(level: Level, pos: BlockPos) {
        if (level is ServerLevel) WireGrid.of(level).changed(pos)
        level.invalidateCapabilities(pos)
    }

    private fun connected(level: BlockGetter, pos: BlockPos, state: BlockState) = Direction.entries.fold(state) { result, side ->
        val neighborPos = pos.relative(side)
        result.setValue(PROPERTY_BY_DIRECTION.getValue(side), connects(level, result, neighborPos, level.getBlockState(neighborPos), side))
    }

    private fun connects(level: BlockGetter, state: BlockState, neighborPos: BlockPos, neighbor: BlockState, side: Direction) = when {
        state.getValue(POWERED) -> false
        neighbor.block is WireBlock -> !neighbor.getValue(POWERED)
        else -> (level as? Level)?.getCapability(Capabilities.Energy.BLOCK, neighborPos, neighbor, null, side.opposite) != null
    }

    companion object {
        val POWERED: BooleanProperty = BlockStateProperties.POWERED

        fun conducts(state: BlockState) = state.block is WireBlock && !state.getValue(POWERED)

        /** The FE capability of the wire at [pos], seen from [side]. Power offered here goes to the whole network. */
        fun energy(level: Level, pos: BlockPos, state: BlockState, side: Direction?): EnergyHandler? =
            if (level is ServerLevel && conducts(state)) WireEnergy(level, pos, side) else null
    }
}

private class WireEnergy(private val level: ServerLevel, private val pos: BlockPos, private val side: Direction?) : EnergyHandler, TieredEnergy {
    private val network get() = WireGrid.of(level).networkAt(pos)

    override fun insertTiered(amount: Int, tier: Int, transaction: TransactionContext) =
        network?.receive(amount, tier, side?.let(pos::relative), transaction) ?: 0

    override fun insert(amount: Int, transaction: TransactionContext) = insertTiered(amount, 1, transaction)
    override fun extract(amount: Int, transaction: TransactionContext) = 0
    override fun getAmountAsLong() = 0L
    override fun getCapacityAsLong() = if (network != null) Int.MAX_VALUE.toLong() else 0L
}
