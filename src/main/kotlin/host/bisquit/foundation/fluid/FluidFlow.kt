package host.bisquit.foundation.fluid

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.material.Fluid
import net.minecraft.world.level.material.FluidState
import net.minecraft.world.level.material.Fluids
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.fluids.BaseFlowingFluid

class FluidSource(properties: BaseFlowingFluid.Properties) : BaseFlowingFluid.Source(properties) {
    override fun canBeReplacedWith(state: FluidState, level: BlockGetter, pos: BlockPos, fluid: Fluid, direction: Direction) = false
}

class FluidFlowing(properties: BaseFlowingFluid.Properties) : BaseFlowingFluid.Flowing(properties) {
    override fun canBeReplacedWith(state: FluidState, level: BlockGetter, pos: BlockPos, fluid: Fluid, direction: Direction) = false
}

/** Gas ticks never enter the downward liquid algorithm. Finite gas moves its existing quanta. */
class GasFluid(properties: Properties, private val sourceState: Boolean, private val quanta: Int, private val finite: Boolean) : BaseFlowingFluid(properties) {
    init { registerDefaultState(stateDefinition.any().setValue(LEVEL, if (sourceState) 8 else 7).setValue(FALLING, false)) }

    override fun createFluidStateDefinition(builder: StateDefinition.Builder<Fluid, FluidState>) {
        super.createFluidStateDefinition(builder)
        builder.add(LEVEL)
    }

    override fun isSource(state: FluidState) = sourceState
    override fun getAmount(state: FluidState) = if (sourceState) 8 else state.getValue(LEVEL)
    override fun canConvertToSource(state: FluidState, level: Level, pos: BlockPos) = false
    override fun canBeReplacedWith(state: FluidState, level: BlockGetter, pos: BlockPos, fluid: Fluid, direction: Direction) =
        !state.isSource && isSame(fluid)

    override fun getFlow(level: BlockGetter, pos: BlockPos, state: FluidState): Vec3 = Vec3.ZERO

    override fun tick(level: Level, pos: BlockPos, state: FluidState) {
        if (quanta == 0) return
        if (finite) moveFinite(level, pos, state) else tickClassic(level, pos, state)
    }

    internal fun tickClassic(level: Level, pos: BlockPos, state: FluidState) = super.tick(level, pos, state)

    private fun passage(level: Level, pos: BlockPos, direction: Direction): Boolean {
        val next = pos.relative(direction)
        if (level.isOutsideBuildHeight(next) || !level.hasChunkAt(pos) || !level.hasChunkAt(next)) return false
        val target = level.getBlockState(next)
        return canSpreadTo(level, pos, level.getBlockState(pos), direction, next, target, target.fluidState, flowing)
    }

    override fun getNewLiquid(level: Level, pos: BlockPos, state: BlockState): FluidState {
        if (quanta == 0) return Fluids.EMPTY.defaultFluidState()
        val below = pos.below()
        if (level.hasChunkAt(below) && isSame(level.getFluidState(below).type) && passage(level, below, Direction.UP)) return getFlowing(8, true)
        val amount = Direction.Plane.HORIZONTAL.filter { passage(level, pos.relative(it), it.opposite) }
            .map { level.getFluidState(pos.relative(it)) }.filter { isSame(it.type) }.maxOfOrNull { it.amount } ?: 0
        return if (amount > 1) getFlowing(amount - 1, false) else Fluids.EMPTY.defaultFluidState()
    }

    override fun spread(level: Level, pos: BlockPos, state: FluidState) {
        if (state.isEmpty || quanta == 0) return
        if (passage(level, pos, Direction.UP)) {
            val next = pos.above()
            val rising = getFlowing(8, true)
            if (level.getFluidState(next) != rising) spreadTo(level, next, level.getBlockState(next), Direction.UP, rising)
            return
        }
        val amount = (if (state.getValue(FALLING)) quanta else state.amount) - 1
        if (amount <= 0) return
        for (side in Direction.Plane.HORIZONTAL) {
            if (!passage(level, pos, side)) continue
            val next = pos.relative(side)
            if (level.getFluidState(next).amount >= amount) continue
            spreadTo(level, next, level.getBlockState(next), side, getFlowing(amount, false))
        }
    }

    private fun write(level: Level, pos: BlockPos, amount: Int) {
        val state = when (amount) {
            0 -> Fluids.EMPTY.defaultFluidState()
            quanta -> getSource(false)
            else -> getFlowing(amount, false)
        }
        if (level.getFluidState(pos) == state) return
        if (amount == 0) level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState())
        else {
            val old = level.getBlockState(pos)
            if (!old.isAir && old.fluidState.isEmpty) beforeDestroyingBlock(level, pos, old)
            level.setBlockAndUpdate(pos, state.createLegacyBlock())
            level.scheduleTick(pos, state.type, getTickDelay(level))
        }
    }

    private fun moveFinite(level: Level, pos: BlockPos, state: FluidState) {
        var amount = state.amount
        if (level.isOutsideBuildHeight(pos.above())) {
            write(level, pos, 0)
            return
        }
        if (passage(level, pos, Direction.UP)) {
            val above = pos.above()
            val present = level.getFluidState(above).let { if (isSame(it.type)) it.amount else 0 }
            val moved = minOf(amount, quanta - present)
            write(level, above, present + moved)
            amount -= moved
            write(level, pos, amount)
            if (amount <= 1) return
        }
        if (amount <= 1) return
        val neighbors = Direction.Plane.HORIZONTAL.filter { passage(level, pos, it) }.map { pos.relative(it) }
            .map { next -> next to level.getFluidState(next).let { if (isSame(it.type)) it.amount else 0 } }
            .filter { (_, present) -> present < amount - 1 }
        if (neighbors.isEmpty()) return
        val total = amount + neighbors.sumOf { it.second }
        val each = total / (neighbors.size + 1)
        var remainder = total % (neighbors.size + 1)
        val start = level.random.nextInt(neighbors.size)
        for (index in neighbors.indices) {
            val (next, _) = neighbors[(start + index) % neighbors.size]
            val extra = if (remainder > 1) { remainder--; 1 } else 0
            write(level, next, each + extra)
        }
        write(level, pos, each + remainder)
    }
}
