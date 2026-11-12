package host.bisquit.foundation.beam

import host.bisquit.foundation.machine.MachineBlockEntity
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.ItemInteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.EntityBlock
import net.minecraft.world.level.block.RenderShape
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BooleanProperty
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.shapes.CollisionContext

/** Invisible telepad part that forwards interaction and power to the nearby main pad. */
class TelepadPart(pos: BlockPos, state: BlockState) : MachineBlockEntity(BeamMachines.PART.get(), pos, state) {
    fun pad(): Telepad? {
        val level = level ?: return null
        for (y in listOf(0, -2)) for (x in -1..1) for (z in -1..1) {
            val pos = worldPosition.offset(x, y, z)
            if (level.hasChunkAt(pos)) (level.getBlockEntity(pos) as? Telepad)?.let { return it }
        }
        return null
    }

    fun energy(side: Direction?) = pad()?.takeIf { worldPosition == it.blockPos.above(2) && side == Direction.UP }?.energy?.input
}

class TelepadPartBlock(properties: Properties) : Block(properties), EntityBlock {
    init { registerDefaultState(stateDefinition.any().setValue(TOP, false).setValue(CONNECTABLE, false)) }
    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) { builder.add(TOP, CONNECTABLE) }
    override fun newBlockEntity(pos: BlockPos, state: BlockState) = TelepadPart(pos, state)
    override fun getRenderShape(state: BlockState) = RenderShape.INVISIBLE
    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) =
        if (state.getValue(TOP)) box(0.0, 8.8, 0.0, 16.0, 16.0, 16.0) else box(0.0, 0.0, 0.0, 16.0, 3.2, 16.0)

    override fun useWithoutItem(state: BlockState, level: Level, pos: BlockPos, player: Player, hit: BlockHitResult): InteractionResult {
        val pad = (level.getBlockEntity(pos) as? TelepadPart)?.pad() ?: return InteractionResult.PASS
        return pad.blockState.useWithoutItem(level, player, hit.withPosition(pad.blockPos))
    }

    override fun useItemOn(stack: ItemStack, state: BlockState, level: Level, pos: BlockPos, player: Player, hand: InteractionHand,
        hit: BlockHitResult): ItemInteractionResult {
        val pad = (level.getBlockEntity(pos) as? TelepadPart)?.pad() ?: return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
        return pad.blockState.useItemOn(stack, level, player, hand, hit.withPosition(pad.blockPos))
    }

    override fun onRemove(state: BlockState, level: Level, pos: BlockPos, newState: BlockState, moving: Boolean) {
        if (!state.`is`(newState.block) && !level.isClientSide) (level.getBlockEntity(pos) as? TelepadPart)?.pad()?.let { level.destroyBlock(it.blockPos,
            true) }
        super.onRemove(state, level, pos, newState, moving)
    }

    companion object {
        val TOP = BooleanProperty.create("top")
        val CONNECTABLE = BooleanProperty.create("connectable")
    }
}
