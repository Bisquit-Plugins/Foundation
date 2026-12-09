package host.bisquit.foundation.content.gs.exo

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.component.DataComponents
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.tags.FluidTags
import net.minecraft.util.RandomSource
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.InsideBlockEffectApplier
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.BlockTransformers
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.ItemLike
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.ScheduledTickAccess
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.CactusBlock
import net.minecraft.world.level.block.LeavesBlock
import net.minecraft.world.level.block.LilyPadBlock
import net.minecraft.world.level.block.RotatedPillarBlock
import net.minecraft.world.level.block.SaplingBlock
import net.minecraft.world.level.block.sounds.AmbientLeavesBlockSoundPlayer
import net.minecraft.world.level.block.grower.TreeGrower
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BooleanProperty
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.util.TriState
import java.util.function.Supplier

/** The glowing violet log: an axe cuts it into a plain [log] and knocks out some [juice]. */
class GlowingLogBlock(private val log: Supplier<out Block>, private val juice: ItemLike, properties: Properties) : RotatedPillarBlock(properties) {
    override fun useItemOn(stack: ItemStack, state: BlockState, level: Level, pos: BlockPos, player: Player, hand: InteractionHand,
        hitResult: BlockHitResult): InteractionResult {
        if (stack.get(DataComponents.BLOCK_TRANSFORMER)?.`is`(BlockTransformers.AXE) != true) return super.useItemOn(stack, state, level, pos, player, hand, hitResult)
        level.playSound(player, pos, SoundEvents.AXE_STRIP.value(), SoundSource.BLOCKS, 1f, 1f)
        if (!level.isClientSide) {
            level.setBlock(pos, log.get().defaultBlockState().setValue(AXIS, state.getValue(AXIS)), UPDATE_ALL_IMMEDIATE)
            popResourceFromFace(level, pos, hitResult.direction, ItemStack(juice))
        }
        return InteractionResult.SUCCESS
    }
}

/**
 * Violet reeds. Planted on [soil] next to water, they grow up to four tall, now and then bear [fruit] that is picked by
 * hand, and drop [seed].
 */
class ReedsBlock(private val soil: Soil, private val fruit: ItemLike, private val seed: ItemLike, properties: Properties) : Block(properties) {
    init {
        registerDefaultState(stateDefinition.any().setValue(FRUITS, false))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(FRUITS)
    }

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) = SHAPE

    override fun canSurvive(state: BlockState, level: LevelReader, pos: BlockPos) =
        level.getBlockState(pos.below()).let { it.`is`(this) || soil(it) }

    override fun getStateForPlacement(context: BlockPlaceContext): BlockState? {
        val ground = context.clickedPos.below()
        val nearWater = BlockPos.betweenClosed(ground.offset(-1, 0, -1), ground.offset(1, 0, 1)).any { context.level.getFluidState(it).`is`(FluidTags.WATER) }
        return defaultBlockState().takeIf { nearWater && soil(context.level.getBlockState(ground)) }
    }

    override fun updateShape(state: BlockState, level: LevelReader, ticks: ScheduledTickAccess, pos: BlockPos, direction: Direction,
        neighborPos: BlockPos, neighbor: BlockState, random: RandomSource): BlockState =
        if (state.canSurvive(level, pos)) state else AIR_STATE

    override fun randomTick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) {
        val height = generateSequence(1) { it + 1 }.first { !level.getBlockState(pos.below(it)).`is`(this) }
        if (height < MAX_HEIGHT && level.isEmptyBlock(pos.above())) level.setBlockAndUpdate(pos.above(), defaultBlockState())
        if (!state.getValue(FRUITS) && random.nextInt(40) == 0) level.setBlockAndUpdate(pos, state.setValue(FRUITS, true))
    }

    override fun useWithoutItem(state: BlockState, level: Level, pos: BlockPos, player: Player, hitResult: BlockHitResult): InteractionResult {
        if (!state.getValue(FRUITS)) return InteractionResult.PASS
        if (!level.isClientSide) {
            popResource(level, pos, ItemStack(fruit))
            level.setBlockAndUpdate(pos, state.setValue(FRUITS, false))
        }
        return InteractionResult.SUCCESS
    }

    override fun getCloneItemStack(level: LevelReader, pos: BlockPos, state: BlockState, includeData: Boolean) = ItemStack(seed)

    companion object {
        val FRUITS: BooleanProperty = BooleanProperty.create("fruits")
        const val MAX_HEIGHT = 4
        private val SHAPE = box(1.6, 0.0, 1.6, 14.4, 12.8, 14.4)
        private val AIR_STATE = Blocks.AIR.defaultBlockState()
    }
}

/** Barnarda C lichen: floats on still water like a lily pad and slows down whatever wades through it. */
class WaterGrassBlock(properties: Properties) : LilyPadBlock(properties) {
    override fun entityInside(state: BlockState, level: Level, pos: BlockPos, entity: Entity, effects: InsideBlockEffectApplier, isPrecise: Boolean) {
        super.entityInside(state, level, pos, entity, effects, isPrecise)
        if (level.isClientSide || entity !is LivingEntity) return
        val slowness = entity.getEffect(MobEffects.SLOWNESS)
        if (slowness == null || slowness.amplifier < 3 || slowness.duration <= 5) entity.addEffect(MobEffectInstance(MobEffects.SLOWNESS, 10, 3))
    }
}

/**
 * Icy dripstone. It is placed on the top or bottom face of a block, next to [anchor] or another dripstone, stands or
 * hangs accordingly, and vanishes without drops when the block holding it goes away.
 */
class IcicleBlock(private val anchor: Soil, properties: Properties) : Block(properties) {
    init {
        registerDefaultState(stateDefinition.any().setValue(HANGING, false))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(HANGING)
    }

    override fun getStateForPlacement(context: BlockPlaceContext): BlockState? {
        val level = context.level
        val pos = context.clickedPos
        val anchored = listOf(pos.above(), pos.below()).any { level.getBlockState(it).let { neighbor -> anchor(neighbor) || neighbor.block is IcicleBlock } }
        return defaultBlockState().setValue(HANGING, context.clickedFace == Direction.DOWN)
            .takeIf { anchored && context.clickedFace.axis == Direction.Axis.Y }
    }

    override fun updateShape(state: BlockState, level: LevelReader, ticks: ScheduledTickAccess, pos: BlockPos, direction: Direction,
        neighborPos: BlockPos, neighbor: BlockState, random: RandomSource): BlockState {
        val holder = if (state.getValue(HANGING)) Direction.UP else Direction.DOWN
        return if (direction == holder && neighbor.isAir) neighbor else state
    }

    companion object {
        val HANGING: BooleanProperty = BooleanProperty.create("hanging")
    }
}

/** A cactus that also grows on top of itself, not only on vanilla cactus. */
class ExoCactusBlock(properties: Properties) : CactusBlock(properties) {
    override fun canSustainPlant(state: BlockState, level: BlockGetter, soilPosition: BlockPos, facing: Direction, plant: BlockState) =
        if (plant.`is`(this)) TriState.TRUE else TriState.DEFAULT
}

class ExoLeavesBlock(properties: Properties) : LeavesBlock(AmbientLeavesBlockSoundPlayer.noAmbientSound(), properties) {
    override fun getFlammability(state: BlockState, level: BlockGetter, pos: BlockPos, direction: Direction) = 60

    override fun getFireSpreadSpeed(state: BlockState, level: BlockGetter, pos: BlockPos, direction: Direction) = 30
}

class ExoSaplingBlock(grower: TreeGrower, private val soil: Soil, properties: Properties) : SaplingBlock(grower, properties) {
    override fun mayPlaceOn(state: BlockState, level: BlockGetter, pos: BlockPos) = soil(state)
}
