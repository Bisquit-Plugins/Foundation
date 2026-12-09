package host.bisquit.foundation.utility

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.redstone.Orientation
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.minecraft.world.phys.AABB

/** A cube arc lamp for the top of a post. It lights the ground around and below it; a redstone signal turns it off. */
class CubeArcLampBlock(properties: Properties) : UtilityBlock(properties, UtilityRegistries.CUBE_ARC_LAMP) {
    init { registerDefaultState(stateDefinition.any().setValue(POWERED, false)) }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) { builder.add(POWERED) }
    override fun getStateForPlacement(context: BlockPlaceContext): BlockState =
        defaultBlockState().setValue(POWERED, context.level.hasNeighborSignal(context.clickedPos))

    override fun neighborChanged(state: BlockState, level: Level, pos: BlockPos, block: Block, orientation: Orientation?, moving: Boolean) {
        if (level.isClientSide) return
        level.setBlock(pos, state.setValue(POWERED, level.hasNeighborSignal(pos)), UPDATE_CLIENTS)
        (level.getBlockEntity(pos) as? CubeArcLampBlockEntity)?.requestLight()
    }

    companion object {
        val POWERED = BlockStateProperties.POWERED
    }
}

/** Floods the air around and below the lamp, up to [REACH] steps away, lighting the cells next to surfaces. */
class CubeArcLampBlockEntity(pos: BlockPos, state: BlockState) : UtilityBlockEntity(UtilityRegistries.CUBE_ARC_LAMP.get(), pos, state) {
    private var lightRequested = true
    private val lights = BrightAir()
    private val enabled get() = !blockState.getValue(CubeArcLampBlock.POWERED)

    override fun tick() {
        val level = level ?: return
        if (level.isClientSide) return
        if (lightRequested || refreshDue(level, worldPosition)) updateLight()
        if (enabled && level.random.nextInt(20) == 0) scareMobs(level, AABB(worldPosition).inflate(REACH.toDouble()), worldPosition, 28, 11, 1.3)
    }

    /** Neighbour updates coalesce into one refresh on the next tick. */
    fun requestLight() { lightRequested = true }

    private fun updateLight() {
        val level = level ?: return
        lightRequested = false
        if (!enabled) {
            if (lights.clear(level)) setChanged()
            return
        }
        val origin = worldPosition
        val seen = mutableSetOf(origin)
        val lit = mutableSetOf<BlockPos>()
        var layer = listOf(origin)
        repeat(REACH) {
            val next = mutableListOf<BlockPos>()
            for (pos in layer) for (direction in Direction.entries) {
                val neighbor = pos.relative(direction)
                if (!level.hasChunkAt(neighbor) || level.isOutsideBuildHeight(neighbor)) continue
                val state = level.getBlockState(neighbor)
                if (!state.isAir && !BrightAir.isAir(state)) {
                    if (pos != origin) lit.add(pos)
                } else if (neighbor.y <= origin.y && seen.add(neighbor)) next.add(neighbor)
            }
            layer = next
        }
        if (lights.replace(level, lit)) setChanged()
    }

    override fun broken() { level?.let(lights::clear) }
    override fun saveAdditional(output: ValueOutput) {
        super.saveAdditional(output)
        lights.save(output)
    }
    override fun loadAdditional(input: ValueInput) {
        super.loadAdditional(input)
        lights.load(input)
    }

    companion object {
        const val REACH = 14
    }
}
