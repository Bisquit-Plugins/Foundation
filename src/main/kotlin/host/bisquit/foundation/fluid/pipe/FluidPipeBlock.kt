package host.bisquit.foundation.fluid.pipe

import host.bisquit.foundation.Foundation
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.RandomSource
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.core.component.DataComponents
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.Item
import net.minecraft.world.item.Items
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.DyeItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.ScheduledTickAccess
import net.minecraft.world.level.redstone.Orientation
import net.minecraft.world.level.storage.TagValueInput
import net.minecraft.world.level.storage.TagValueOutput
import net.minecraft.util.ProblemReporter
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.EntityBlock
import net.minecraft.world.level.block.PipeBlock
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityTicker
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.EnumProperty
import net.minecraft.world.level.storage.loot.LootParams
import net.minecraft.world.level.storage.loot.parameters.LootContextParams
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.Shapes
import net.minecraft.world.phys.shapes.VoxelShape
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.fluids.FluidStack

open class FluidPipeBlock(properties: Properties, val pull: Boolean = false, val enclosed: Boolean = false) : PipeBlock(4.8f, properties), EntityBlock {
    init {
        registerDefaultState(PROPERTY_BY_DIRECTION.values.fold(stateDefinition.any().setValue(COLOR, PipeColor.NONE)) { state, side -> state.setValue(side,
            false) })
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(NORTH, EAST, SOUTH, WEST, UP, DOWN, COLOR)
    }

    override fun newBlockEntity(pos: BlockPos, state: BlockState) = FluidPipeBlockEntity(pos, state)

    override fun <T : BlockEntity> getTicker(level: Level, state: BlockState, type: BlockEntityType<T>): BlockEntityTicker<T>? =
        if (level.isClientSide || type != FluidPipes.PIPE.get()) null
        else BlockEntityTicker { _, _, _, pipe -> (pipe as? FluidPipeBlockEntity)?.tick() }

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape =
        if (enclosed) Shapes.block() else super.getShape(state, level, pos, context)

    override fun getStateForPlacement(context: BlockPlaceContext) = connections(defaultBlockState(), context.level, context.clickedPos)

    private fun connections(state: BlockState, level: Level, pos: BlockPos): BlockState = Direction.entries.fold(state) { updated, side ->
        val neighborPos = pos.relative(side)
        if (!level.hasChunkAt(neighborPos)) return@fold updated.setValue(PROPERTY_BY_DIRECTION.getValue(side), false)
        val neighbor = level.getBlockState(neighborPos)
        val connects = if (neighbor.block is FluidPipeBlock) state.getValue(COLOR).connects(neighbor.getValue(COLOR))
        else level.getCapability(Capabilities.Fluid.BLOCK, neighborPos, side.opposite) != null
        updated.setValue(PROPERTY_BY_DIRECTION.getValue(side), connects)
    }

    override fun updateShape(state: BlockState, level: LevelReader, ticks: ScheduledTickAccess, pos: BlockPos, side: Direction, neighborPos: BlockPos,
        neighbor: BlockState, random: RandomSource): BlockState {
        if (level is Level) {
            neighborUpdated(level, pos, neighbor)
            return connections(state, level, pos)
        }
        return state
    }

    /** Only a pipe next door can change which pipes form the network; any neighbor can change this pipe's sides. */
    private fun neighborUpdated(level: Level, pos: BlockPos, neighbor: BlockState) {
        val pipe = level.getBlockEntity(pos) as? FluidPipeBlockEntity ?: return
        if (neighbor.block is FluidPipeBlock) pipe.topologyChanged() else pipe.invalidateCapabilities()
    }

    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, oldState: BlockState, movedByPiston: Boolean) {
        super.onPlace(state, level, pos, oldState, movedByPiston)
        if (!level.isClientSide) level.scheduleTick(pos, this, 1)
    }

    override fun neighborChanged(state: BlockState, level: Level, pos: BlockPos, block: Block, orientation: Orientation?, movedByPiston: Boolean) {
        if (!level.isClientSide) {
            neighborUpdated(level, pos, block.defaultBlockState())
            level.scheduleTick(pos, this, 1)
        }
    }

    override fun tick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) {
        val updated = connections(state, level, pos)
        if (updated != state) level.setBlockAndUpdate(pos, updated)
    }

    override fun useItemOn(stack: ItemStack, state: BlockState, level: Level, pos: BlockPos, player: Player, hand: InteractionHand,
        hit: BlockHitResult): InteractionResult {
        if (!enclosed && BuiltInRegistries.ITEM.getKey(stack.item) == Foundation.id("standard_wrench")) {
            if (!level.isClientSide) {
                val pipe = level.getBlockEntity(pos) as? FluidPipeBlockEntity
                if (pipe != null && pipe.ticks < 10) return InteractionResult.CONSUME
                pipe?.cachedNetwork?.invalidate()
                val saved = pipe?.saveWithoutMetadata(level.registryAccess())
                val target = BuiltInRegistries.BLOCK.getValue(Foundation.id(if (pull) "fluid_pipe" else "pull_fluid_pipe"))
                pipe?.store(FluidStack.EMPTY)
                level.setBlockAndUpdate(pos, target.withPropertiesOf(state))
                if (saved != null) (level.getBlockEntity(pos) as? FluidPipeBlockEntity)
                    ?.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved))
            }
            return InteractionResult.SUCCESS
        }
        val dye = stack.takeIf { it.item is DyeItem }?.get(DataComponents.DYE) ?: return InteractionResult.TRY_WITH_EMPTY_HAND
        if (enclosed) return InteractionResult.TRY_WITH_EMPTY_HAND
        val color = PipeColor.entries.first { it.dye == dye }
        if (!level.isClientSide && state.getValue(COLOR) != color) {
            (level.getBlockEntity(pos) as? FluidPipeBlockEntity)?.topologyChanged()
            state.getValue(COLOR).dye?.takeUnless { it == DyeColor.WHITE }?.let { popResource(level, pos, ItemStack(dyeItem(it))) }
            level.setBlockAndUpdate(pos, connections(state.setValue(COLOR, color), level, pos))
            if (!player.isCreative) stack.shrink(1)
        }
        return InteractionResult.SUCCESS
    }

    override fun affectNeighborsAfterRemoval(state: BlockState, level: ServerLevel, pos: BlockPos, movedByPiston: Boolean) {
        if (level.getBlockState(pos).block !is FluidPipeBlock) state.getValue(COLOR).dye?.takeUnless { it == DyeColor.WHITE }?.let { popResource(level, pos,
            ItemStack(dyeItem(it))) }
    }

    override fun getDrops(state: BlockState, params: LootParams.Builder): List<ItemStack> {
        val drops = super.getDrops(state, params)
        val pipe = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) as? FluidPipeBlockEntity ?: return drops
        if (!pipe.buffer.isEmpty && (pipe.isRemoved || pipe.network.pipes.size == 1)) {
            drops.firstOrNull()?.let {
                val output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, params.level.registryAccess())
                pipe.saveWithoutMetadata(output)
                BlockItem.setBlockEntityData(it, FluidPipes.PIPE.get(), output)
            }
        }
        return drops
    }

    companion object {
        val COLOR: EnumProperty<PipeColor> = EnumProperty.create("color", PipeColor::class.java)

        private fun dyeItem(color: DyeColor): Item = Items.DYE.pick(color)
    }
}
