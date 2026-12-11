package host.bisquit.foundation.content.gs.exo

import host.bisquit.foundation.core.registry.BlockEntry
import host.bisquit.foundation.core.registry.ToolLevel
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.component.DataComponents
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.tags.BlockTags
import net.minecraft.tags.ItemTags
import net.minecraft.util.RandomSource
import net.minecraft.util.TriState
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.InsideBlockEffectApplier
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.core.component.BlockTransformer
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.BlockTransformers
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.item.context.UseOnContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.ScheduledTickAccess
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.BonemealableBlock
import net.minecraft.world.level.block.BonemealSource
import net.minecraft.world.level.block.DoublePlantBlock
import net.minecraft.world.level.block.SimpleWaterloggedBlock
import net.minecraft.resources.ResourceKey
import net.minecraft.world.level.block.sounds.BlockSoundSet
import net.minecraft.world.level.block.sounds.BlockSoundSets
import net.minecraft.world.level.block.VegetationBlock
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument
import net.minecraft.world.level.levelgen.blockpredicates.BlockPredicate
import net.minecraft.world.level.material.FluidState
import net.minecraft.world.level.material.Fluids
import net.minecraft.world.level.material.MapColor
import net.minecraft.world.level.material.PushReaction
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.VoxelShape
import java.util.function.Supplier

internal fun groundProperties(hardness: Float, sound: ResourceKey<BlockSoundSet> = BlockSoundSets.GRAVEL): Properties =
    Properties.of().mapColor(MapColor.DIRT).strength(hardness, 0f).sound(sound).requiresCorrectToolForDrops()

/** Stone-like blocks with zero resistance unless specified. */
internal fun rockProperties(hardness: Float, resistance: Float = 0f): Properties =
    Properties.of().mapColor(MapColor.STONE).strength(hardness, resistance).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()

internal fun logProperties(): Properties = Properties.of().mapColor(MapColor.WOOD).strength(2f).sound(BlockSoundSets.WOOD).instrument(NoteBlockInstrument.BASS)

internal fun plantProperties(): Properties =
    Properties.of().mapColor(MapColor.DIRT).noCollision().instabreak().sound(BlockSoundSets.GRASS).pushReaction(PushReaction.POPPED)

internal fun <T : Block> BlockEntry<T>.log(level: ToolLevel) = axe(level).tag(BlockTags.LOGS).itemTag(ItemTags.LOGS)

typealias Soil = (BlockState) -> Boolean

fun soilOf(vararg blocks: Supplier<out Block>): Soil = { state -> blocks.any { state.`is`(it.get()) } }

/** The shared plant outline, a slightly shrunk tall grass box. */
private val PLANT_SHAPE: VoxelShape = Block.box(1.6, 0.0, 1.6, 14.4, 12.8, 14.4)

/** A small plant standing on [soil], or hanging under any block when [hanging]. */
open class ExoPlantBlock(private val soil: Soil, properties: Properties, private val hanging: Boolean = false) : VegetationBlock(properties) {
    override fun mayPlaceOn(state: BlockState, level: BlockGetter, pos: BlockPos) = soil(state)

    override fun canSurvive(state: BlockState, level: LevelReader, pos: BlockPos) =
        if (hanging) !level.getBlockState(pos.above()).isAir else super.canSurvive(state, level, pos)

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) = PLANT_SHAPE
}

/** An [ExoPlantBlock] that grows under water as well as on dry land. */
class WaterPlantBlock(soil: Soil, properties: Properties) : ExoPlantBlock(soil, properties), SimpleWaterloggedBlock {
    init {
        registerDefaultState(stateDefinition.any().setValue(WATERLOGGED, false))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(WATERLOGGED)
    }

    override fun getStateForPlacement(context: BlockPlaceContext): BlockState =
        defaultBlockState().setValue(WATERLOGGED, context.level.getFluidState(context.clickedPos).type == Fluids.WATER)

    override fun getFluidState(state: BlockState): FluidState =
        if (state.getValue(WATERLOGGED)) Fluids.WATER.getSource() else super.getFluidState(state)

    override fun updateShape(state: BlockState, level: LevelReader, ticks: ScheduledTickAccess, pos: BlockPos, direction: Direction,
        neighborPos: BlockPos, neighbor: BlockState, random: RandomSource): BlockState {
        if (state.getValue(WATERLOGGED)) ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level))
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random)
    }

    companion object {
        val WATERLOGGED = BlockStateProperties.WATERLOGGED
    }
}

/** A two block tall plant on [soil]; its lower half hurts living things that walk into it when [contactDamage] is set. */
class ExoDoublePlantBlock(private val soil: Soil, properties: Properties, private val contactDamage: Float = 0f) : DoublePlantBlock(properties) {
    override fun mayPlaceOn(state: BlockState, level: BlockGetter, pos: BlockPos) = soil(state)

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) = PLANT_SHAPE

    override fun entityInside(state: BlockState, level: Level, pos: BlockPos, entity: Entity, effects: InsideBlockEffectApplier, isPrecise: Boolean) {
        if (contactDamage > 0 && entity is LivingEntity && state.getValue(HALF) == DoubleBlockHalf.LOWER) {
            entity.hurt(level.damageSources().cactus(), contactDamage)
        }
    }
}

/**
 * Turns the clicked block into [farmland] when it is hit with a hoe on its top or sides with air above, the way a hoe
 * tills vanilla dirt. Returns null when nothing was tilled, so the caller falls back to its default interaction.
 */
private fun till(farmland: Supplier<out Block>, stack: ItemStack, level: Level, player: Player, hand: InteractionHand,
    hit: BlockHitResult): InteractionResult? {
    if (stack.get(DataComponents.BLOCK_TRANSFORMER)?.`is`(BlockTransformers.HOE) != true) return null
    val tilling = BlockTransformer.BlockTransformData.builder(BlockPredicate.matchesTag(Direction.UP, BlockTags.AIR), farmland.get())
        .sound(SoundEvents.HOE_TILL).disallowedFaces(listOf(Direction.DOWN)).build()
    return BlockTransformer(listOf(tilling)).transformBlock(UseOnContext(level, player, hand, stack, hit), null).takeIf { it.consumesAction() }
}

/** Plain soil that a hoe turns into [farmland]. */
class TillableBlock(private val farmland: Supplier<out Block>, properties: Properties) : Block(properties) {
    override fun useItemOn(stack: ItemStack, state: BlockState, level: Level, pos: BlockPos, player: Player, hand: InteractionHand,
        hit: BlockHitResult): InteractionResult =
        till(farmland, stack, level, player, hand, hit) ?: super.useItemOn(stack, state, level, pos, player, hand, hit)
}

/**
 * Planet grass. Sustains any plant, turns into [dirt] when covered in darkness, scatters [plant] around under bone meal
 * and becomes [farmland] under a hoe when that is set. Give it random ticks.
 */
class ExoGrassBlock(
    private val dirt: Supplier<out Block>,
    private val plant: Supplier<out Block>,
    private val farmland: Supplier<out Block>?,
    properties: Properties,
) : Block(properties), BonemealableBlock {
    override fun randomTick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) {
        val above = pos.above()
        if (level.getMaxLocalRawBrightness(above) < 4 && level.getBlockState(above).lightDampening > 2) {
            level.setBlockAndUpdate(pos, dirt.get().defaultBlockState())
        }
    }

    override fun canSustainPlant(state: BlockState, level: BlockGetter, soilPosition: BlockPos, facing: Direction, plant: BlockState) = TriState.TRUE

    override fun useItemOn(stack: ItemStack, state: BlockState, level: Level, pos: BlockPos, player: Player, hand: InteractionHand,
        hit: BlockHitResult): InteractionResult =
        farmland?.let { till(it, stack, level, player, hand, hit) } ?: super.useItemOn(stack, state, level, pos, player, hand, hit)

    override fun isValidBonemealTarget(level: LevelReader, pos: BlockPos, state: BlockState, source: BonemealSource) = true

    override fun isBonemealSuccess(level: Level, random: RandomSource, pos: BlockPos, state: BlockState, source: BonemealSource) = true

    override fun performBonemeal(level: ServerLevel, random: RandomSource, pos: BlockPos, state: BlockState, source: BonemealSource) {
        val plantState = plant.get().defaultBlockState()
        repeat(128) attempt@{ attempt ->
            var target = pos.above()
            repeat(attempt / 16) {
                target = target.offset(random.nextInt(3) - 1, (random.nextInt(3) - 1) * random.nextInt(3) / 2, random.nextInt(3) - 1)
                if (!level.getBlockState(target.below()).`is`(this@ExoGrassBlock) || level.getBlockState(target).isCollisionShapeFullBlock(level,
                    target)) return@attempt
            }
            if (level.isEmptyBlock(target) && plantState.canSurvive(level, target)) level.setBlock(target, plantState, UPDATE_ALL)
        }
    }
}
