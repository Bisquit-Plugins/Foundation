package host.bisquit.space.energy.wire

import com.mojang.serialization.MapCodec
import host.bisquit.space.energy.TieredEnergy
import host.bisquit.space.energy.gj
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelAccessor
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.PipeBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.block.state.properties.BooleanProperty
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.energy.IEnergyStorage

/** Wire tiers. A network moves at most its weakest wire's [throughput] per tick (1.12 capped other mods' power at 128 EU/t per tier). */
enum class WireTier(val tier: Int, val throughput: Int, val apothem: Float) {
    ALUMINUM(1, gj(840), 0.12f),
    HEAVY(2, gj(1680), 0.2f),
}

/**
 * Aluminum wire. Joins other wires and any block that takes or gives FE on the touching side. A [switchable] wire
 * powered by redstone is [POWERED]: it conducts nothing, which cuts its network in two.
 */
open class WireBlock(val tier: WireTier, val switchable: Boolean, properties: Properties) : PipeBlock(tier.apothem, properties) {
    init {
        registerDefaultState(PROPERTY_BY_DIRECTION.values.fold(stateDefinition.any()) { state, side -> state.setValue(side, false) }.setValue(POWERED, false))
    }

    override fun codec(): MapCodec<WireBlock> = simpleCodec { WireBlock(tier, switchable, it) }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(NORTH, EAST, SOUTH, WEST, UP, DOWN, POWERED)
    }

    override fun getStateForPlacement(context: BlockPlaceContext): BlockState =
        connected(context.level, context.clickedPos, defaultBlockState().setValue(POWERED, switchable && context.level.hasNeighborSignal(context.clickedPos)))

    override fun updateShape(
        state: BlockState, side: Direction, neighbor: BlockState, level: LevelAccessor, pos: BlockPos, neighborPos: BlockPos,
    ): BlockState = state.setValue(PROPERTY_BY_DIRECTION.getValue(side), connects(level, state, neighborPos, neighbor, side))

    override fun neighborChanged(state: BlockState, level: Level, pos: BlockPos, block: Block, fromPos: BlockPos, moving: Boolean) {
        if (!switchable) return
        val powered = level.hasNeighborSignal(pos)
        if (powered != state.getValue(POWERED)) level.setBlock(pos, connected(level, pos, state.setValue(POWERED, powered)), UPDATE_ALL)
    }

    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, oldState: BlockState, moving: Boolean) {
        if (!oldState.`is`(this) || oldState.getValue(POWERED) != state.getValue(POWERED)) networkChanged(level, pos)
    }

    override fun onRemove(state: BlockState, level: Level, pos: BlockPos, newState: BlockState, moving: Boolean) {
        if (!newState.`is`(this)) networkChanged(level, pos)
        super.onRemove(state, level, pos, newState, moving)
    }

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
        else -> (level as? Level)?.getCapability(Capabilities.EnergyStorage.BLOCK, neighborPos, neighbor, null, side.opposite) != null
    }

    companion object {
        val POWERED: BooleanProperty = BlockStateProperties.POWERED

        fun conducts(state: BlockState) = state.block is WireBlock && !state.getValue(POWERED)

        /** The FE capability of the wire at [pos], seen from [side]. Power offered here goes to the whole network. */
        fun energy(level: Level, pos: BlockPos, state: BlockState, side: Direction?): IEnergyStorage? =
            if (level is ServerLevel && conducts(state)) WireEnergy(level, pos, side) else null
    }
}

private class WireEnergy(private val level: ServerLevel, private val pos: BlockPos, private val side: Direction?) : IEnergyStorage, TieredEnergy {
    private val network get() = WireGrid.of(level).networkAt(pos)

    override fun receiveTiered(amount: Int, simulate: Boolean, tier: Int) =
        network?.receive(amount, simulate, tier, side?.let(pos::relative)) ?: 0

    override fun receiveEnergy(toReceive: Int, simulate: Boolean) = receiveTiered(toReceive, simulate, 1)
    override fun extractEnergy(toExtract: Int, simulate: Boolean) = 0
    override fun getEnergyStored() = 0
    override fun getMaxEnergyStored() = network?.tier?.throughput ?: 0
    override fun canExtract() = false
    override fun canReceive() = true
}
