package host.bisquit.space.content.gs.exo

import com.mojang.serialization.MapCodec
import host.bisquit.space.core.registry.BlockEntry
import host.bisquit.space.core.registry.ToolLevel
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.minecraft.tags.BlockTags
import net.minecraft.tags.FluidTags
import net.minecraft.tags.ItemTags
import net.minecraft.util.RandomSource
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.item.context.UseOnContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelAccessor
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.block.BonemealableBlock
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.BushBlock
import net.minecraft.world.level.block.DoublePlantBlock
import net.minecraft.world.level.block.FarmBlock
import net.minecraft.world.level.block.SimpleWaterloggedBlock
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument
import net.minecraft.world.level.gameevent.GameEvent
import net.minecraft.world.level.material.FluidState
import net.minecraft.world.level.material.Fluids
import net.minecraft.world.level.material.MapColor
import net.minecraft.world.level.material.PushReaction
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.VoxelShape
import net.neoforged.neoforge.common.CommonHooks
import net.neoforged.neoforge.common.FarmlandWaterManager
import net.neoforged.neoforge.common.ItemAbilities
import net.neoforged.neoforge.common.ItemAbility
import net.neoforged.neoforge.common.util.TriState
import java.util.function.Supplier

internal fun groundProperties(hardness: Float, sound: SoundType = SoundType.GRAVEL): Properties =
    Properties.of().mapColor(MapColor.DIRT).strength(hardness, 0f).sound(sound).requiresCorrectToolForDrops()

/** Stone-like blocks; resistance stays zero wherever the 1.12 block never set one. */
internal fun rockProperties(hardness: Float, resistance: Float = 0f): Properties =
    Properties.of().mapColor(MapColor.STONE).strength(hardness, resistance).sound(SoundType.STONE).requiresCorrectToolForDrops()

internal fun logProperties(): Properties = Properties.of().mapColor(MapColor.WOOD).strength(2f).sound(SoundType.WOOD).instrument(NoteBlockInstrument.BASS)

internal fun plantProperties(): Properties =
    Properties.of().mapColor(MapColor.DIRT).noCollission().instabreak().sound(SoundType.GRASS).pushReaction(PushReaction.DESTROY)

internal fun <T : Block> BlockEntry<T>.log(level: ToolLevel) = axe(level).tag(BlockTags.LOGS).itemTag(ItemTags.LOGS)

/** What a plant may stand on. */
typealias Soil = (BlockState) -> Boolean

fun soilOf(vararg blocks: Supplier<out Block>): Soil = { state -> blocks.any { state.`is`(it.get()) } }

/** The outline every GalaxySpace plant shares, a slightly shrunk tall grass box. */
private val PLANT_SHAPE: VoxelShape = Block.box(1.6, 0.0, 1.6, 14.4, 12.8, 14.4)

/** A small plant standing on [soil], or hanging under any block when [hanging]. */
open class ExoPlantBlock(private val soil: Soil, properties: Properties, private val hanging: Boolean = false) : BushBlock(properties) {
    override fun codec(): MapCodec<out BushBlock> = MapCodec.unit(this)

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
        if (state.getValue(WATERLOGGED)) Fluids.WATER.getSource(false) else super.getFluidState(state)

    override fun updateShape(state: BlockState, direction: Direction, neighbor: BlockState, level: LevelAccessor, pos: BlockPos, neighborPos: BlockPos): BlockState {
        if (state.getValue(WATERLOGGED)) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level))
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos)
    }

    companion object {
        val WATERLOGGED = BlockStateProperties.WATERLOGGED
    }
}

/** A two block tall plant on [soil]; its lower half hurts living things that walk into it when [contactDamage] is set. */
class ExoDoublePlantBlock(private val soil: Soil, properties: Properties, private val contactDamage: Float = 0f) : DoublePlantBlock(properties) {
    override fun mayPlaceOn(state: BlockState, level: BlockGetter, pos: BlockPos) = soil(state)

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) = PLANT_SHAPE

    override fun entityInside(state: BlockState, level: Level, pos: BlockPos, entity: Entity) {
        if (contactDamage > 0 && entity is LivingEntity && state.getValue(HALF) == DoubleBlockHalf.LOWER) {
            entity.hurt(level.damageSources().cactus(), contactDamage)
        }
    }
}

/** Plain soil that a hoe turns into [farmland]. */
class TillableBlock(private val farmland: Supplier<out Block>, properties: Properties) : Block(properties) {
    override fun getToolModifiedState(state: BlockState, context: UseOnContext, itemAbility: ItemAbility, simulate: Boolean) =
        tilled(context, itemAbility, farmland) ?: super.getToolModifiedState(state, context, itemAbility, simulate)
}

private fun tilled(context: UseOnContext, ability: ItemAbility, farmland: Supplier<out Block>?): BlockState? =
    farmland?.takeIf {
        ability == ItemAbilities.HOE_TILL && context.clickedFace != Direction.DOWN && context.level.getBlockState(context.clickedPos.above()).isAir
    }?.get()?.defaultBlockState()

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
        if (level.getMaxLocalRawBrightness(above) < 4 && level.getBlockState(above).getLightBlock(level, above) > 2) {
            level.setBlockAndUpdate(pos, dirt.get().defaultBlockState())
        }
    }

    override fun canSustainPlant(state: BlockState, level: BlockGetter, soilPosition: BlockPos, facing: Direction, plant: BlockState) = TriState.TRUE

    override fun getToolModifiedState(state: BlockState, context: UseOnContext, itemAbility: ItemAbility, simulate: Boolean) =
        tilled(context, itemAbility, farmland) ?: super.getToolModifiedState(state, context, itemAbility, simulate)

    override fun isValidBonemealTarget(level: LevelReader, pos: BlockPos, state: BlockState) = true

    override fun isBonemealSuccess(level: Level, random: RandomSource, pos: BlockPos, state: BlockState) = true

    override fun performBonemeal(level: ServerLevel, random: RandomSource, pos: BlockPos, state: BlockState) {
        val plantState = plant.get().defaultBlockState()
        repeat(128) attempt@{ attempt ->
            var target = pos.above()
            repeat(attempt / 16) {
                target = target.offset(random.nextInt(3) - 1, (random.nextInt(3) - 1) * random.nextInt(3) / 2, random.nextInt(3) - 1)
                if (!level.getBlockState(target.below()).`is`(this@ExoGrassBlock) || level.getBlockState(target).isCollisionShapeFullBlock(level, target)) return@attempt
            }
            if (level.isEmptyBlock(target) && plantState.canSurvive(level, target)) level.setBlock(target, plantState, UPDATE_ALL)
        }
    }
}

/** Farmland that dries out, gets trampled or gets covered back into [dirt] instead of vanilla dirt. */
class ExoFarmlandBlock(private val dirt: Supplier<out Block>, properties: Properties) : FarmBlock(properties) {
    override fun getStateForPlacement(context: BlockPlaceContext): BlockState =
        if (defaultBlockState().canSurvive(context.level, context.clickedPos)) defaultBlockState() else dirt.get().defaultBlockState()

    override fun tick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) {
        if (!state.canSurvive(level, pos)) toDirt(null, state, level, pos)
    }

    override fun randomTick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) {
        val moisture = state.getValue(MOISTURE)
        when {
            isNearWater(level, pos) || level.isRainingAt(pos.above()) ->
                if (moisture < MAX_MOISTURE) level.setBlock(pos, state.setValue(MOISTURE, MAX_MOISTURE), UPDATE_CLIENTS)
            moisture > 0 -> level.setBlock(pos, state.setValue(MOISTURE, moisture - 1), UPDATE_CLIENTS)
            !level.getBlockState(pos.above()).`is`(BlockTags.MAINTAINS_FARMLAND) -> toDirt(null, state, level, pos)
        }
    }

    override fun fallOn(level: Level, state: BlockState, pos: BlockPos, entity: Entity, fallDistance: Float) {
        if (!level.isClientSide && CommonHooks.onFarmlandTrample(level, pos, dirt.get().defaultBlockState(), fallDistance, entity)) {
            toDirt(entity, state, level, pos)
        }
        entity.causeFallDamage(fallDistance, 1f, entity.damageSources().fall())
    }

    private fun toDirt(entity: Entity?, state: BlockState, level: Level, pos: BlockPos) {
        val dirtState = pushEntitiesUp(state, dirt.get().defaultBlockState(), level, pos)
        level.setBlockAndUpdate(pos, dirtState)
        level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(entity, dirtState))
    }

    private fun isNearWater(level: LevelReader, pos: BlockPos) =
        BlockPos.betweenClosed(pos.offset(-4, 0, -4), pos.offset(4, 1, 4)).any { level.getFluidState(it).`is`(FluidTags.WATER) } ||
            FarmlandWaterManager.hasBlockWaterTicket(level, pos)
}
