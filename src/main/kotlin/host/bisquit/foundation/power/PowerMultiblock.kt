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
import net.minecraft.resources.ResourceLocation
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
        val owner = level.getBlockState(main).block
        for (part in parts) {
            level.setBlock(part.pos, block.defaultBlockState().setValue(MultiblockPartBlock.TYPE, part.type), Block.UPDATE_ALL)
            (level.getBlockEntity(part.pos) as? PowerPartBlockEntity)?.apply {
                this.main = main.immutable()
                mainBlock = owner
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

/** A fake block of the multiblock whose controller is the [mainBlock] at [main]. */
class PowerPartBlockEntity(pos: BlockPos, state: BlockState) : MachineBlockEntity(PowerMachines.PART.get(), pos, state) {
    var main: BlockPos? = null
    internal var mainBlock: Block? = null

    /** [main] while the controller that placed this part still stands there; a stale part is removed on the server. */
    internal val owner: BlockPos?
        get() {
            val world = level ?: return null
            val origin = main ?: return null
            if (!world.hasChunkAt(origin)) return null
            if (world.getBlockState(origin).block == mainBlock) return origin
            if (!world.isClientSide) world.scheduleTick(blockPos, blockState.block, 1)
            return null
        }

    override fun onLoad() {
        super.onLoad()
        val world = level as? ServerLevel ?: return
        if (main != null) world.scheduleTick(blockPos, blockState.block, 1)
    }

    internal fun checkMain() {
        val world = level ?: return
        val origin = main ?: return
        if (!world.hasChunkAt(origin)) return world.scheduleTick(blockPos, blockState.block, 20)
        val block = world.getBlockState(origin).block
        if (mainBlock == null && block !is PowerPartBlock && world.getBlockEntity(origin) != null &&
            BuiltInRegistries.BLOCK.getKey(block).namespace == Foundation.ID) {
            mainBlock = block
            setChanged()
            world.sendBlockUpdated(blockPos, blockState, blockState, Block.UPDATE_CLIENTS)
        }
        if (block != mainBlock) {
            main = null
            world.removeBlock(blockPos, false)
        }
    }

    override fun saveAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.saveAdditional(tag, registries)
        saveMain(tag)
    }

    override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.loadAdditional(tag, registries)
        main = if (tag.contains("Main")) BlockPos.of(tag.getLong("Main")) else null
        mainBlock = if (tag.contains("MainBlock")) BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(tag.getString("MainBlock"))).orElse(null)
            else null
    }

    private fun saveMain(tag: CompoundTag) {
        main?.let { tag.putLong("Main", it.asLong()) }
        mainBlock?.let { tag.putString("MainBlock", BuiltInRegistries.BLOCK.getKey(it).toString()) }
    }

    override fun getUpdateTag(registries: HolderLookup.Provider) = CompoundTag().apply(::saveMain)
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

    private fun main(level: BlockGetter, pos: BlockPos) = (level.getBlockEntity(pos) as? PowerPartBlockEntity)?.owner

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
            val main = entity?.owner
            entity?.main = null
            if (main != null) level.destroyBlock(main, true)
        }
        super.onRemove(state, level, pos, newState, moving)
    }
}
