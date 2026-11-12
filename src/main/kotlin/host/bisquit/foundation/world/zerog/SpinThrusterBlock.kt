package host.bisquit.foundation.world.zerog

import com.mojang.serialization.MapCodec
import host.bisquit.foundation.content.core.blocks.horizontalShapes
import host.bisquit.foundation.core.block.FacingBlock
import host.bisquit.foundation.machine.MachineBlock
import host.bisquit.foundation.world.station.StationOrbit
import net.minecraft.ChatFormatting
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.RandomSource
import net.minecraft.world.InteractionHand
import net.minecraft.world.ItemInteractionResult
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelAccessor
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BooleanProperty
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.VoxelShape

/**
 * A thruster mounted on the side of a station block, facing away from it. On a station it makes the station spin; a
 * wrench turns it round ([REVERSED]) and redstone switches it off. Any change to it or next to it measures the station
 * again a tick later.
 */
class SpinThrusterBlock(properties: Properties) : FacingBlock(properties) {
    init {
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(REVERSED, false))
    }

    override fun codec(): MapCodec<SpinThrusterBlock> = simpleCodec(::SpinThrusterBlock)

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        super.createBlockStateDefinition(builder)
        builder.add(REVERSED)
    }

    /** Faces away from the clicked side, or else from any side that holds it; with none, placing fails on [canSurvive]. */
    override fun getStateForPlacement(context: BlockPlaceContext): BlockState {
        val faces = listOf(context.clickedFace).filter { it.axis.isHorizontal } + Direction.Plane.HORIZONTAL
        val states = faces.map { defaultBlockState().setValue(FACING, it) }
        return states.firstOrNull { it.canSurvive(context.level, context.clickedPos) } ?: states.first()
    }

    override fun canSurvive(state: BlockState, level: LevelReader, pos: BlockPos): Boolean {
        val facing = state.getValue(FACING)
        val support = pos.relative(facing.opposite)
        return level.getBlockState(support).isFaceSturdy(level, support, facing)
    }

    override fun updateShape(state: BlockState, side: Direction, neighbor: BlockState, level: LevelAccessor, pos: BlockPos, neighborPos: BlockPos): BlockState =
        if (side == state.getValue(FACING).opposite && !state.canSurvive(level, pos)) Blocks.AIR.defaultBlockState() else state

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape =
        SHAPES.getValue(state.getValue(FACING))

    override fun useItemOn(stack: ItemStack, state: BlockState, level: Level, pos: BlockPos, player: Player, hand: InteractionHand,
        hit: BlockHitResult): ItemInteractionResult {
        if (!MachineBlock.isWrench(stack)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
        if (!level.isClientSide) {
            level.setBlock(pos, state.cycle(REVERSED), UPDATE_CLIENTS)
            level.scheduleTick(pos, this, 1)
            stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand))
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide)
    }

    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, oldState: BlockState, moving: Boolean) {
        if (!oldState.`is`(this)) level.scheduleTick(pos, this, 1)
    }

    override fun neighborChanged(state: BlockState, level: Level, pos: BlockPos, block: Block, neighbor: BlockPos, moving: Boolean) {
        level.scheduleTick(pos, this, 1)
    }

    override fun tick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) = ServerSpin.refresh(level, pos)

    override fun onRemove(state: BlockState, level: Level, pos: BlockPos, newState: BlockState, moving: Boolean) {
        if (level is ServerLevel && !newState.`is`(this)) ServerSpin.removed(level, pos)
        super.onRemove(state, level, pos, newState, moving)
    }

    /** Smoke from the nozzle, steadily while the station's thrusters fire and now and then otherwise. */
    override fun animateTick(state: BlockState, level: Level, pos: BlockPos, random: RandomSource) {
        if (StationOrbit.forDimension(level.dimension()) == null) return
        if (SpinSync.client?.firing != true && random.nextInt(80) != 0) return
        val facing = state.getValue(FACING)
        level.addParticle(ParticleTypes.SMOKE, pos.x + 0.5 + facing.stepX * 0.27, pos.y + 0.92, pos.z + 0.5 + facing.stepZ * 0.27, 0.0, 0.0, 0.0)
    }

    override fun appendHoverText(stack: ItemStack, context: Item.TooltipContext, tooltip: MutableList<Component>, flag: TooltipFlag) {
        tooltip += Component.translatable("$descriptionId.description").withStyle(ChatFormatting.GRAY)
    }

    companion object {
        val REVERSED: BooleanProperty = BooleanProperty.create("reversed")
        private val SHAPES = horizontalShapes(3.2, 3.2, 6.4, 12.8, 12.8, 16.0)
    }
}
