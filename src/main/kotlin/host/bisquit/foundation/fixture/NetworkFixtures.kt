package host.bisquit.foundation.fixture

import host.bisquit.foundation.energy.wire.WireBlock
import host.bisquit.foundation.energy.wire.WireTier
import host.bisquit.foundation.fluid.pipe.FluidPipeBlock
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.util.RandomSource
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.ScheduledTickAccess
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.Shapes

class EnclosedWireBlock(tier: WireTier, properties: Properties) : WireBlock(tier, false, properties) {
    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) = Shapes.block()
}

class WalkwayWireBlock(properties: Properties) : WireBlock(WireTier.HEAVY, false, properties) {
    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) = walkwayShape(state.getValue(DOWN))
    override fun updateShape(state: BlockState, level: LevelReader, ticks: ScheduledTickAccess, pos: BlockPos, side: Direction, neighborPos: BlockPos,
        neighbor: BlockState, random: RandomSource): BlockState =
        if (side == Direction.UP) state.setValue(UP, false) else super.updateShape(state, level, ticks, pos, side, neighborPos, neighbor, random)
}

class WalkwayPipeBlock(properties: Properties) : FluidPipeBlock(properties) {
    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) = walkwayShape(state.getValue(DOWN))
    override fun useItemOn(stack: ItemStack, state: BlockState, level: Level, pos: BlockPos, player: Player, hand: InteractionHand, hit: BlockHitResult) =
        InteractionResult.TRY_WITH_EMPTY_HAND
}

private val walkwayConnected = Shapes.block()
private val walkwayRaised = Block.box(0.0, 5.12, 0.0, 16.0, 16.0, 16.0)
private fun walkwayShape(down: Boolean) = if (down) walkwayConnected else walkwayRaised
