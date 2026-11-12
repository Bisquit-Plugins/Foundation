package host.bisquit.foundation.power

import host.bisquit.foundation.machine.renderUpdatePacket

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.core.blocks.MultiblockPartBlock
import host.bisquit.foundation.content.core.blocks.MultiblockType
import host.bisquit.foundation.machine.MachineBlockEntity
import net.minecraft.core.BlockPos
import net.minecraft.core.HolderLookup
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.RandomSource
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.ItemInteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.EntityBlock
import net.minecraft.world.level.block.RenderShape
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.shapes.CollisionContext

data class PowerPart(val pos: BlockPos, val type: MultiblockType)

/** Shared fake-block placement. The main block calls [clear] from onRemove; parts forward use and destruction to it. */
object PowerMultiblock {
    fun canPlace(level: LevelReader, main: BlockPos, parts: List<PowerPart>) = parts.all { part ->
        !level.isOutsideBuildHeight(part.pos) && level.hasChunkAt(part.pos) &&
            (level.getBlockState(part.pos).canBeReplaced() || (level.getBlockEntity(part.pos) as? PowerPartBlockEntity)?.main == main)
    }

    fun place(level: Level, main: BlockPos, parts: List<PowerPart>) {
        val block = BuiltInRegistries.BLOCK.get(Foundation.id("multiblock_part"))
        for (part in parts) {
            level.setBlock(part.pos, block.defaultBlockState().setValue(MultiblockPartBlock.TYPE, part.type), Block.UPDATE_ALL)
            (level.getBlockEntity(part.pos) as? PowerPartBlockEntity)?.apply {
                this.main = main.immutable()
                setChanged()
                level.sendBlockUpdated(part.pos, blockState, blockState, Block.UPDATE_CLIENTS)
            }
        }
    }

    fun clear(level: Level, main: BlockPos, parts: List<PowerPart>) {
        for (part in parts) {
            if (!level.hasChunkAt(part.pos)) continue
            val entity = level.getBlockEntity(part.pos) as? PowerPartBlockEntity ?: continue
            if (entity.main != main) continue
            entity.main = null
            level.removeBlock(part.pos, false)
        }
    }
}

class PowerPartBlockEntity(pos: BlockPos, state: BlockState) : MachineBlockEntity(PowerMachines.PART.get(), pos, state) {
    var main: BlockPos? = null

    override fun onLoad() {
        super.onLoad()
        val world = level as? ServerLevel ?: return
        if (main != null) world.scheduleTick(blockPos, blockState.block, 1)
    }

    internal fun checkMain() {
        val world = level ?: return
        val origin = main ?: return
        if (!world.hasChunkAt(origin)) {
            world.scheduleTick(blockPos, blockState.block, 20)
        } else if (world.getBlockEntity(origin) !is MachineBlockEntity) {
            main = null
            world.removeBlock(blockPos, false)
        }
    }

    override fun saveAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.saveAdditional(tag, registries)
        main?.let { tag.putLong("Main", it.asLong()) }
    }

    override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.loadAdditional(tag, registries)
        main = if (tag.contains("Main")) BlockPos.of(tag.getLong("Main")) else null
    }

    override fun getUpdateTag(registries: HolderLookup.Provider) = CompoundTag().apply { main?.let { putLong("Main", it.asLong()) } }
    override fun getUpdatePacket() = renderUpdatePacket()
}

class PowerPartBlock(properties: Properties) : Block(properties), EntityBlock {
    init { registerDefaultState(stateDefinition.any().setValue(MultiblockPartBlock.TYPE, MultiblockType.SOLAR)) }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) { builder.add(MultiblockPartBlock.TYPE) }
    override fun newBlockEntity(pos: BlockPos, state: BlockState) = PowerPartBlockEntity(pos, state)
    override fun tick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) {
        (level.getBlockEntity(pos) as? PowerPartBlockEntity)?.checkMain()
    }
    override fun getRenderShape(state: BlockState) =
        if (state.getValue(MultiblockPartBlock.TYPE) in setOf(MultiblockType.ROCKET_PAD, MultiblockType.BUGGY_PAD)) RenderShape.MODEL
        else RenderShape.INVISIBLE
    override fun getLightBlock(state: BlockState, level: BlockGetter, pos: BlockPos) = 0
    override fun propagatesSkylightDown(state: BlockState, level: BlockGetter, pos: BlockPos) = true

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) =
        if (state.getValue(MultiblockPartBlock.TYPE) in setOf(MultiblockType.SOLAR,
            MultiblockType.SOLAR_PANEL) && level.getBlockState(pos.above()).block is PowerPartBlock)
            box(4.8, 0.0, 4.8, 11.2, 16.0, 11.2)
        else state.getValue(MultiblockPartBlock.TYPE).shape

    private fun main(level: BlockGetter, pos: BlockPos) = (level.getBlockEntity(pos) as? PowerPartBlockEntity)?.main

    override fun useWithoutItem(state: BlockState, level: Level, pos: BlockPos, player: Player, hit: BlockHitResult): InteractionResult {
        val main = main(level, pos) ?: return InteractionResult.PASS
        return level.getBlockState(main).useWithoutItem(level, player, hit.withPosition(main))
    }

    override fun useItemOn(stack: ItemStack, state: BlockState, level: Level, pos: BlockPos, player: Player, hand: InteractionHand,
        hit: BlockHitResult): ItemInteractionResult {
        val main = main(level, pos) ?: return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
        return level.getBlockState(main).useItemOn(stack, level, player, hand, hit.withPosition(main))
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun getCloneItemStack(level: LevelReader, pos: BlockPos, state: BlockState): ItemStack =
        main(level, pos)?.let { main -> level.getBlockState(main).block.getCloneItemStack(level, main, level.getBlockState(main)) } ?: ItemStack.EMPTY

    override fun playerWillDestroy(level: Level, pos: BlockPos, state: BlockState, player: Player): BlockState {
        if (!level.isClientSide && player.isCreative) main(level, pos)?.let { level.destroyBlock(it, false, player) }
        return super.playerWillDestroy(level, pos, state, player)
    }

    override fun onRemove(state: BlockState, level: Level, pos: BlockPos, newState: BlockState, moving: Boolean) {
        if (!state.`is`(newState.block) && !level.isClientSide) {
            val entity = level.getBlockEntity(pos) as? PowerPartBlockEntity
            val main = entity?.main
            entity?.main = null
            if (main != null && level.hasChunkAt(main)) level.destroyBlock(main, true)
        }
        super.onRemove(state, level, pos, newState, moving)
    }
}
