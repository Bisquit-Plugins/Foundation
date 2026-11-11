package host.bisquit.space.miner

import host.bisquit.space.BisquitSpace
import host.bisquit.space.content.core.blocks.MultiblockType
import host.bisquit.space.machine.MachineBlock
import host.bisquit.space.power.PowerMultiblock
import host.bisquit.space.power.PowerPart
import host.bisquit.space.power.PowerPartBlockEntity
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.RandomSource
import net.minecraft.world.InteractionHand
import net.minecraft.world.ItemInteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.RenderShape
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.storage.loot.LootParams
import net.minecraft.world.level.storage.loot.parameters.LootContextParams
import net.minecraft.world.phys.BlockHitResult

class MinerBaseSingleBlock(properties: Properties) : Block(properties) {
    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, old: BlockState, moving: Boolean) {
        if (!level.isClientSide && !old.`is`(this)) level.scheduleTick(pos, this, 1)
    }

    override fun tick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) {
        for (x in -1..0) for (y in -1..0) for (z in -1..0) {
            val main = pos.offset(x, y, z)
            if (!cube(main).all { level.hasChunkAt(it) && level.getBlockState(it).`is`(this) }) continue
            level.setBlockAndUpdate(main, BuiltInRegistries.BLOCK.get(BisquitSpace.id("miner_base_full")).defaultBlockState())
            PowerMultiblock.place(level, main, parts(main))
            (level.getBlockEntity(main) as? MinerBase)?.setChanged()
            return
        }
    }
}

class MinerBaseBlock(properties: Properties) : MachineBlock(properties, MinerMachines.BASE) {
    override fun getRenderShape(state: BlockState) = RenderShape.INVISIBLE

    override fun getDrops(state: BlockState, builder: LootParams.Builder): List<ItemStack> =
        if (builder.getOptionalParameter(LootContextParams.BLOCK_ENTITY) is MinerBase)
            listOf(ItemStack(BuiltInRegistries.ITEM.get(BisquitSpace.id("miner_base"))))
        else super.getDrops(state, builder)

    override fun useItemOn(stack: ItemStack, state: BlockState, level: Level, pos: BlockPos, player: Player, hand: InteractionHand, hit: BlockHitResult): ItemInteractionResult {
        if (stack.item is AstroMinerItem) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION
        if (isWrench(stack) && (level.getBlockEntity(pos) as? MinerBase)?.linkedMinerId != null)
            return ItemInteractionResult.sidedSuccess(level.isClientSide)
        return super.useItemOn(stack, state, level, pos, player, hand, hit)
    }

    override fun onRemove(state: BlockState, level: Level, pos: BlockPos, newState: BlockState, moving: Boolean) {
        var restoreMain = false
        if (!state.`is`(newState.block) && !level.isClientSide) {
            val parts = parts(pos)
            val intact = parts.filter { (level.getBlockEntity(it.pos) as? PowerPartBlockEntity)?.main == pos }
            restoreMain = intact.size == parts.size - 1
            PowerMultiblock.clear(level, pos, parts)
            val single = BuiltInRegistries.BLOCK.get(BisquitSpace.id("miner_base")).defaultBlockState()
            intact.forEach { level.setBlockAndUpdate(it.pos, single) }
        }
        super.onRemove(state, level, pos, newState, moving)
        if (restoreMain) level.setBlockAndUpdate(pos, BuiltInRegistries.BLOCK.get(BisquitSpace.id("miner_base")).defaultBlockState())
    }

    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, old: BlockState, moving: Boolean) {
        super.onPlace(state, level, pos, old, moving)
        if (old.`is`(this) && old.getValue(FACING) != state.getValue(FACING)) cube(pos).forEach(level::invalidateCapabilities)
    }
}

internal fun cube(main: BlockPos) = buildList {
    for (x in 0..1) for (y in 0..1) for (z in 0..1) add(main.offset(x, y, z))
}

internal fun parts(main: BlockPos) = cube(main).filter { it != main }.map { PowerPart(it, MultiblockType.MINER_BASE) }

internal fun Direction.minerYaw() = when (this) {
    Direction.NORTH -> 180f
    Direction.EAST -> 90f
    Direction.WEST -> 270f
    else -> 0f
}
