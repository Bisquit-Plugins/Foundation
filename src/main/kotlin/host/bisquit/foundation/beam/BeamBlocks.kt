package host.bisquit.foundation.beam

import host.bisquit.foundation.content.core.blocks.MultiblockType
import host.bisquit.foundation.machine.MachineBlock
import host.bisquit.foundation.power.PowerMultiblock
import host.bisquit.foundation.power.PowerPart
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.util.RandomSource
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.ItemInteractionResult
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.EntityBlock
import net.minecraft.world.level.block.RenderShape
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityTicker
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.shapes.CollisionContext
import net.neoforged.fml.loading.FMLEnvironment
import host.bisquit.foundation.beam.client.TelepadParticle

class BeamNodeBlock(properties: Properties, private val receiver: Boolean) : Block(properties), EntityBlock {
    init { registerDefaultState(stateDefinition.any().setValue(ATTACHED, Direction.DOWN)) }
    private val type get() = if (receiver) BeamMachines.RECEIVER.get() else BeamMachines.REFLECTOR.get()

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) { builder.add(ATTACHED) }
    override fun newBlockEntity(pos: BlockPos, state: BlockState) = type.create(pos, state)
    override fun getRenderShape(state: BlockState) = RenderShape.INVISIBLE
    override fun <T : BlockEntity> getTicker(level: Level, state: BlockState, type: BlockEntityType<T>): BlockEntityTicker<T>? =
        if (level.isClientSide || type !== this.type) null else BlockEntityTicker { _, _, _, node -> (node as? BeamNode)?.serverTick() }

    override fun getStateForPlacement(context: BlockPlaceContext): BlockState? {
        if (!receiver) return defaultBlockState()
        val side = (listOf(context.clickedFace.opposite) + Direction.entries).distinct()
            .firstOrNull { BeamNode.canAttach(context.level, context.clickedPos, it) } ?: return null
        return defaultBlockState().setValue(ATTACHED, side)
    }

    override fun neighborChanged(state: BlockState, level: Level, pos: BlockPos, block: Block, fromPos: BlockPos, moving: Boolean) {
        if (!receiver || level.isClientSide) return
        val side = (listOf(state.getValue(ATTACHED)) + Direction.entries).distinct().firstOrNull { BeamNode.canAttach(level, pos, it) }
        if (side == null) level.destroyBlock(pos, true)
        else {
            if (side != state.getValue(ATTACHED)) level.setBlockAndUpdate(pos, state.setValue(ATTACHED, side))
            (level.getBlockEntity(pos) as? BeamNode)?.updateMode()
        }
    }

    override fun useItemOn(stack: ItemStack, state: BlockState, level: Level, pos: BlockPos, player: Player, hand: InteractionHand,
        hit: BlockHitResult): ItemInteractionResult {
        if (!MachineBlock.isWrench(stack)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
        if (!level.isClientSide) {
            (level.getBlockEntity(pos) as? BeamNode)?.cycleTarget()
            stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand))
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide)
    }

    override fun useWithoutItem(state: BlockState, level: Level, pos: BlockPos, player: Player, hit: BlockHitResult): InteractionResult {
        if (!receiver && !player.isShiftKeyDown) return InteractionResult.PASS
        if (!level.isClientSide) (level.getBlockEntity(pos) as? BeamNode)?.cycleTarget()
        return InteractionResult.sidedSuccess(level.isClientSide)
    }

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) =
        if (!receiver) box(4.0, 0.0, 4.0, 12.0, 12.8, 12.0) else when (state.getValue(ATTACHED)) {
            Direction.UP -> box(4.8, 4.8, 4.8, 11.2, 16.0, 11.2)
            Direction.DOWN -> box(3.2, 0.0, 3.2, 12.8, 6.72, 12.8)
            Direction.EAST -> box(9.28, 3.2, 3.2, 16.0, 12.8, 12.8)
            Direction.WEST -> box(0.0, 3.2, 3.2, 6.72, 12.8, 12.8)
            Direction.NORTH -> box(3.2, 3.2, 0.0, 12.8, 12.8, 6.72)
            Direction.SOUTH -> box(3.2, 3.2, 9.28, 12.8, 12.8, 16.0)
        }

    companion object { val ATTACHED = BlockStateProperties.FACING }
}

class BeamMachineBlock(properties: Properties, private val telepad: Boolean) :
    MachineBlock(properties, if (telepad) BeamMachines.TELEPAD else BeamMachines.TURRET) {
    override fun animateTick(state: BlockState, level: Level, pos: BlockPos, random: RandomSource) {
        if (telepad && level.isClientSide && FMLEnvironment.dist.isClient) TelepadParticle.spawn(level, pos, random)
    }

    fun parts(pos: BlockPos): List<PowerPart> = if (telepad) buildList {
        for (y in listOf(0, 2)) for (x in -1..1) for (z in -1..1) {
            if (x != 0 || y != 0 || z != 0) add(PowerPart(pos.offset(x, y, z), if (y == 0) MultiblockType.ROCKET_PAD else MultiblockType.SOLAR))
        }
    } else listOf(PowerPart(pos.above(), MultiblockType.LASER_TURRET))

    override fun canSurvive(state: BlockState, level: LevelReader, pos: BlockPos) = PowerMultiblock.canPlace(level, pos, parts(pos))

    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, oldState: BlockState, moving: Boolean) {
        super.onPlace(state, level, pos, oldState, moving)
        if (!level.isClientSide && !oldState.`is`(this)) {
            if (PowerMultiblock.canPlace(level, pos, parts(pos))) PowerMultiblock.place(level, pos, parts(pos))
            else level.destroyBlock(pos, true)
        }
    }

    override fun setPlacedBy(level: Level, pos: BlockPos, state: BlockState, placer: LivingEntity?, stack: ItemStack) {
        super.setPlacedBy(level, pos, state, placer, stack)
        when (val machine = level.getBlockEntity(pos)) {
            is Telepad -> machine.owner = placer?.uuid
            is LaserTurret -> {
                machine.owner = placer?.uuid
                machine.ownerName = (placer as? Player)?.gameProfile?.name ?: ""
            }
        }
    }

    override fun onRemove(state: BlockState, level: Level, pos: BlockPos, newState: BlockState, moving: Boolean) {
        if (!level.isClientSide && !state.`is`(newState.block)) {
            (level.getBlockEntity(pos) as? Telepad)?.forgetAddress()
            PowerMultiblock.clear(level, pos, parts(pos))
        }
        super.onRemove(state, level, pos, newState, moving)
    }

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) =
        if (telepad) box(0.0, 0.0, 0.0, 16.0, 7.2, 16.0) else super.getShape(state, level, pos, context)

    override fun getCollisionShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) =
        if (telepad) box(0.0, 0.0, 0.0, 16.0, 3.2, 16.0) else super.getCollisionShape(state, level, pos, context)

    override fun getRenderShape(state: BlockState) = if (telepad) RenderShape.INVISIBLE else RenderShape.MODEL
}
