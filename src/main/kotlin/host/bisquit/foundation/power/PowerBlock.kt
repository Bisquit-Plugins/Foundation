package host.bisquit.foundation.power

import host.bisquit.foundation.content.core.blocks.MultiblockType
import host.bisquit.foundation.content.venus.GeothermalBlock
import host.bisquit.foundation.machine.MachineBlock
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Rotation
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityTicker
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.shapes.CollisionContext

class PowerBlock(properties: Properties, val kind: PowerKind) : MachineBlock(properties, PowerMachines.types.getValue(kind)) {
    init {
        if (kind == PowerKind.GEOTHERMAL) registerDefaultState(defaultBlockState().setValue(ACTIVE, false))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        super.createBlockStateDefinition(builder)
        builder.add(ACTIVE)
    }

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) = when (kind) {
        PowerKind.ARRAY_MODULE -> box(0.0, 6.0, 0.0, 16.0, 10.0, 16.0)
        PowerKind.ARRAY_CONTROLLER -> box(0.0, 4.0, 0.0, 16.0, 12.5, 16.0)
        PowerKind.SINGLE_SOLAR, PowerKind.MODERN_SINGLE_SOLAR -> box(0.0, 0.0, 0.0, 16.0, 4.0, 16.0)
        else -> super.getShape(state, level, pos, context)
    }

    fun parts(pos: BlockPos, state: BlockState): List<PowerPart> = buildList {
        when (kind) {
            PowerKind.BASIC_SOLAR, PowerKind.ADVANCED_SOLAR, PowerKind.SOLAR_WIND, PowerKind.MODERN_SOLAR -> {
                val pole = if (kind == PowerKind.MODERN_SOLAR) 2 else 1
                add(PowerPart(pos.above(pole), MultiblockType.SOLAR))
                for (x in -1..1) for (z in -1..1) add(PowerPart(pos.offset(x, pole + 1, z),
                    if (kind == PowerKind.BASIC_SOLAR) MultiblockType.SOLAR_PANEL else MultiblockType.SOLAR))
            }
            PowerKind.WIND -> {
                for (y in 1..3) add(PowerPart(pos.above(y), MultiblockType.DISH_LARGE))
                val side = state.getValue(FACING).clockWise
                for (y in 2..4) for (across in -1..1) add(PowerPart(pos.above(y).relative(side).relative(state.getValue(FACING), across),
                    MultiblockType.DISH_LARGE))
            }
            PowerKind.ADVANCED_WIND -> {
                for (y in 1..2) add(PowerPart(pos.above(y), MultiblockType.DISH_LARGE))
                for (y in 3..5) for (x in -1..1) for (z in -1..1) add(PowerPart(pos.offset(x, y, z), MultiblockType.DISH_LARGE))
            }
            else -> Unit
        }
    }.distinctBy { it.pos }

    override fun canSurvive(state: BlockState, level: LevelReader, pos: BlockPos) = PowerMultiblock.canPlace(level, pos, parts(pos, state))

    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, oldState: BlockState, moving: Boolean) {
        super.onPlace(state, level, pos, oldState, moving)
        if (level.isClientSide || oldState.`is`(this) && oldState.getValue(FACING) == state.getValue(FACING)) return
        if (oldState.`is`(this)) PowerMultiblock.clear(level, pos, parts(pos, oldState))
        val parts = parts(pos, state)
        if (PowerMultiblock.canPlace(level, pos, parts)) PowerMultiblock.place(level, pos, parts)
    }

    override fun useItemOn(stack: ItemStack, state: BlockState, level: Level, pos: BlockPos, player: Player, hand: InteractionHand,
        hit: BlockHitResult): InteractionResult {
        if (isWrench(stack) && !PowerMultiblock.canPlace(level, pos, parts(pos, state.rotate(Rotation.CLOCKWISE_90)))) return InteractionResult.FAIL
        return super.useItemOn(stack, state, level, pos, player, hand, hit)
    }

    override fun affectNeighborsAfterRemoval(state: BlockState, level: ServerLevel, pos: BlockPos, movedByPiston: Boolean) {
        PowerMultiblock.clear(level, pos, parts(pos, state))
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston)
    }

    override fun <T : BlockEntity> getTicker(level: Level, state: BlockState, type: BlockEntityType<T>): BlockEntityTicker<T>? =
        if (level.isClientSide && kind == PowerKind.PANEL_CONTROLLER) BlockEntityTicker { world, _, _, entity -> (entity as? PowerBlockEntity)?.clientTick(world) }
        else super.getTicker(level, state, type)

    companion object { val ACTIVE = GeothermalBlock.ACTIVE }
}
