package host.bisquit.foundation.oxygen

import com.mojang.serialization.MapCodec
import host.bisquit.foundation.content.gs.blocks.StorageModuleBlock
import host.bisquit.foundation.machine.MachineBlock
import host.bisquit.foundation.machine.MachineBlockEntity
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.util.RandomSource
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelAccessor
import net.minecraft.world.level.block.AirBlock
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BooleanProperty
import net.minecraft.world.level.block.state.properties.IntegerProperty
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import java.util.function.Supplier

class OxygenStorageBlock(properties: Properties, entity: Supplier<out BlockEntityType<out MachineBlockEntity>>) : MachineBlock(properties, entity) {
    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        super.createBlockStateDefinition(builder)
        builder.add(FILL)
    }

    companion object {
        val FILL: IntegerProperty = StorageModuleBlock.FILL
    }
}

class OxygenAirBlock(properties: Properties) : AirBlock(properties) {
    init { registerDefaultState(defaultBlockState().setValue(THERMAL, false)) }
    override fun codec(): MapCodec<AirBlock> = simpleCodec(::OxygenAirBlock)
    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) { builder.add(THERMAL) }

    override fun neighborChanged(state: BlockState, level: Level, pos: BlockPos, block: Block, fromPos: BlockPos, moving: Boolean) {
        RoomSealing.changed(level, fromPos)
    }

    override fun updateShape(state: BlockState, side: Direction, neighbor: BlockState, level: LevelAccessor, pos: BlockPos, neighborPos: BlockPos): BlockState {
        if (level is Level) RoomSealing.changed(level, neighborPos)
        return state
    }

    companion object { val THERMAL: BooleanProperty = BooleanProperty.create("thermal") }
}

/** Tests the six adjacent air spaces and supplies weak and strong redstone on every side. */
/** Powers redstone while breathable air touches it, or while none does once [INVERTED] from its screen. */
class OxygenDetectorBlock(properties: Properties) : Block(properties) {
    init { registerDefaultState(defaultBlockState().setValue(ACTIVE, false).setValue(INVERTED, false)) }
    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) { builder.add(ACTIVE, INVERTED) }
    override fun isSignalSource(state: BlockState) = true
    override fun getSignal(state: BlockState, level: BlockGetter, pos: BlockPos, side: Direction) = if (powered(state)) 15 else 0
    override fun getDirectSignal(state: BlockState, level: BlockGetter, pos: BlockPos, side: Direction) = getSignal(state, level, pos, side)

    override fun useWithoutItem(state: BlockState, level: Level, pos: BlockPos, player: Player, hit: BlockHitResult): InteractionResult {
        if (player is ServerPlayer) OxygenDetectorMenu.open(player, pos, name)
        return InteractionResult.sidedSuccess(level.isClientSide)
    }

    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, oldState: BlockState, moving: Boolean) {
        if (!level.isClientSide && !oldState.`is`(this)) level.scheduleTick(pos, this, 1)
    }

    override fun tick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) {
        val active = if (level.environment?.atmosphere?.breathable == false) {
            Breathability.sourcedAir(level, AABB(pos).inflate(.6)) != Air.NONE
        } else Direction.entries.any { side ->
            val adjacent = pos.relative(side)
            level.hasChunkAt(adjacent) && !SealableBlocks.seals(level, adjacent, side.opposite) && Breathability.isBreathable(level, adjacent.center)
        }
        if (state.getValue(ACTIVE) != active) level.setBlockAndUpdate(pos, state.setValue(ACTIVE, active))
        level.scheduleTick(pos, this, 50)
    }

    companion object {
        val ACTIVE: BooleanProperty = BooleanProperty.create("active")
        val INVERTED: BooleanProperty = BooleanProperty.create("inverted")

        fun powered(state: BlockState) = state.getValue(ACTIVE) != state.getValue(INVERTED)
    }
}
