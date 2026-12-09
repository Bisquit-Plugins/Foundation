package host.bisquit.foundation.fixture

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.machine.MachineBlock
import host.bisquit.foundation.machine.renderUpdatePacket
import host.bisquit.foundation.utility.UtilityFeature
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.HolderLookup
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtUtils
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.ItemInteractionResult
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.item.context.UseOnContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.*
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.block.state.properties.IntegerProperty
import net.minecraft.world.phys.BlockHitResult
import kotlin.math.abs

class LightingPanelBlock(properties: Properties, val light: Int) : Block(properties.lightLevel { if (it.getValue(POWERED)) 0 else light }.noOcclusion()),
    EntityBlock {
    init { registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(TURN, 0).setValue(POWERED, false)) }
    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) { builder.add(FACING, TURN, POWERED) }
    override fun newBlockEntity(pos: BlockPos, state: BlockState) = LightingPanelEntity(pos, state)
    override fun getRenderShape(state: BlockState) = RenderShape.INVISIBLE
    override fun getStateForPlacement(context: BlockPlaceContext): BlockState {
        val player = context.player
        val pos = context.clickedPos
        val facing = if (player != null && abs(player.x - pos.x) < 2 && abs(player.z - pos.z) < 2) {
            when { player.eyeY - pos.y > 2 -> Direction.UP; pos.y > player.eyeY -> Direction.DOWN; else -> player.direction.opposite }
        } else player?.direction?.opposite ?: Direction.NORTH
        return defaultBlockState().setValue(FACING, facing).setValue(POWERED, context.level.hasNeighborSignal(pos))
    }
    override fun neighborChanged(state: BlockState, level: Level, pos: BlockPos, block: Block, fromPos: BlockPos, moving: Boolean) {
        if (!level.isClientSide) level.setBlock(pos, state.setValue(POWERED, level.hasNeighborSignal(pos)), UPDATE_ALL)
    }

    override fun setPlacedBy(level: Level, pos: BlockPos, state: BlockState, placer: LivingEntity?, stack: ItemStack) {
        if (level.isClientSide) return
        val entity = level.getBlockEntity(pos) as? LightingPanelEntity ?: return
        if (placer is Player) {
            entity.color = placer.getData(UtilityFeature.panelColor)
            placer.getData(FixtureFeature.panelBases)[BuiltInRegistries.BLOCK.getKey(this).path]?.let(entity::copyBase)
        }
    }

    override fun useItemOn(stack: ItemStack, state: BlockState, level: Level, pos: BlockPos, player: Player, hand: InteractionHand,
        hit: BlockHitResult): ItemInteractionResult {
        if (!MachineBlock.isWrench(stack)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
        if (!level.isClientSide) {
            val id = BuiltInRegistries.BLOCK.getKey(this).path
            val turns = when (id) { "linear_lighting_panel", "dark_lighting_panel" -> 2; "dark_diagonal_lighting_panel" -> 4; else -> 1 }
            val turn = state.getValue(TURN) + 1
            val order = listOf(Direction.DOWN, Direction.UP, Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST)
            val next = if (turn < turns) state.setValue(TURN, turn) else state.setValue(TURN, 0).setValue(FACING,
                order[(order.indexOf(state.getValue(FACING)) + 1) % order.size])
            level.setBlockAndUpdate(pos, next)
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide)
    }
    companion object {
        val FACING = BlockStateProperties.FACING
        val POWERED = BlockStateProperties.POWERED
        val TURN: IntegerProperty = IntegerProperty.create("turn", 0, 3)
    }
}

class LightingPanelEntity(pos: BlockPos, state: BlockState) : BlockEntity(FixtureEntities.PANEL.get(), pos, state) {
    var color = 0xF0F0E0
    var base: BlockState = BuiltInRegistries.BLOCK.getValue(Foundation.id("steel_decoration_block")).defaultBlockState()
        private set

    init { if (base.isAir) base = Blocks.IRON_BLOCK.defaultBlockState() }

    fun copyBase(state: BlockState) {
        if (state.block is LightingPanelBlock || state.isAir) return
        base = state
        setChanged()
        level?.sendBlockUpdated(blockPos, blockState, blockState, Block.UPDATE_CLIENTS)
    }
    override fun saveAdditional(tag: CompoundTag, registries: HolderLookup.Provider) { super.saveAdditional(tag, registries); tag.put("Base",
        NbtUtils.writeBlockState(base)); tag.putInt("Color", color) }
    override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.loadAdditional(tag, registries)
        if (tag.contains("Base")) base = NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), tag.getCompound("Base"))
        if (tag.contains("Color")) color = tag.getInt("Color")
    }
    override fun getUpdateTag(registries: HolderLookup.Provider) = CompoundTag().apply {
        put("Base", NbtUtils.writeBlockState(base))
        putInt("Color", color)
    }
    override fun getUpdatePacket() = renderUpdatePacket()
}

/** Sneak-use a panel item on an opaque block to remember that exact block state for placement. */
class LightingPanelItem(block: Block, properties: Properties) : BlockItem(block, properties) {
    override fun useOn(context: UseOnContext): InteractionResult {
        val player = context.player
        val level = context.level
        val state = level.getBlockState(context.clickedPos)
        if (player?.isShiftKeyDown == true && state.block !is LightingPanelBlock && state.isSolidRender(level, context.clickedPos)) {
            if (!level.isClientSide) {
                player.setData(FixtureFeature.panelBases, player.getData(FixtureFeature.panelBases) + (BuiltInRegistries.BLOCK.getKey(block).path to state))
            }
        }
        return super.useOn(context)
    }
}
