package host.bisquit.foundation.content.core.blocks

import net.minecraft.advancements.predicates.StatePropertiesPredicate
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.Registries
import net.minecraft.data.loot.LootTableSubProvider
import net.minecraft.util.RandomSource
import net.minecraft.util.StringRepresentable
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.ItemLike
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.ScheduledTickAccess
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.CakeBlock
import net.minecraft.world.level.block.Rotation
import net.minecraft.world.level.block.SlabBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.block.state.properties.EnumProperty
import net.minecraft.world.level.block.state.properties.SlabType
import net.minecraft.world.level.storage.loot.LootPool
import net.minecraft.world.level.storage.loot.LootTable
import net.minecraft.world.level.storage.loot.entries.LootItem
import net.minecraft.world.level.storage.loot.functions.ApplyExplosionDecay
import net.minecraft.world.level.storage.loot.functions.LootItemFunction
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction
import net.minecraft.world.level.storage.loot.predicates.MatchBlock
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.VoxelShape
import java.util.function.Supplier

/** The shape of a box (in pixels) given for a block facing north, rotated to every horizontal facing. */
fun horizontalShapes(x1: Double, y1: Double, z1: Double, x2: Double, y2: Double, z2: Double): Map<Direction, VoxelShape> =
    Direction.Plane.HORIZONTAL.associateWith { direction ->
        when (direction) {
            Direction.SOUTH -> Block.box(16 - x2, y1, 16 - z2, 16 - x1, y2, 16 - z1)
            Direction.EAST -> Block.box(16 - z2, y1, x1, 16 - z1, y2, x2)
            Direction.WEST -> Block.box(z1, y1, 16 - x2, z2, y2, 16 - x1)
            else -> Block.box(x1, y1, z1, x2, y2, z2)
        }
    }

/** Loot for a slab: one, or two from a double slab. */
fun slabLoot(block: Block, context: LootTableSubProvider.Context): LootTable.Builder = countLoot(
    block,
    SetItemCountFunction.setCount(ContextIntProviders.exactly(2)).`when`(
        MatchBlock.blockMatches(context.lookup(Registries.BLOCK), block,
            StatePropertiesPredicate.Builder.properties().hasProperty(SlabBlock.TYPE, SlabType.DOUBLE)),
    ),
)

/** Loot of [count] times [item]. */
fun fixedLoot(item: Supplier<out ItemLike>, count: Int): LootTable.Builder =
    countLoot(item.get(), SetItemCountFunction.setCount(ContextIntProviders.exactly(count)))

private fun countLoot(item: ItemLike, count: LootItemFunction.Builder): LootTable.Builder = LootTable.lootTable().withPool(
    LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
        .add(LootItem.lootTableItem(item).apply(count).apply(ApplyExplosionDecay.explosionDecay())),
)

/** A block with one fixed shape that is not a full cube. */
open class ShapedBlock(properties: Properties, private val shape: VoxelShape) : Block(properties) {
    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape = shape
}

/** Vacuum glass: a double pane through the middle of the block, placed across the player's view. */
class SpaceGlassBlock(properties: Properties) : Block(properties) {
    init {
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.Z))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(AXIS)
    }

    override fun getStateForPlacement(context: BlockPlaceContext): BlockState =
        defaultBlockState().setValue(AXIS, context.horizontalDirection.clockWise.axis)

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape =
        if (state.getValue(AXIS) == Direction.Axis.Z) SHAPE_Z else SHAPE_X

    override fun rotate(state: BlockState, rotation: Rotation): BlockState = when (rotation) {
        Rotation.CLOCKWISE_90, Rotation.COUNTERCLOCKWISE_90 ->
            state.setValue(AXIS, if (state.getValue(AXIS) == Direction.Axis.Z) Direction.Axis.X else Direction.Axis.Z)
        else -> state
    }

    override fun skipRendering(state: BlockState, adjacent: BlockState, side: Direction): Boolean =
        adjacent.`is`(this) || super.skipRendering(state, adjacent, side)

    override fun propagatesSkylightDown(state: BlockState) = true

    override fun getShadeBrightness(state: BlockState, level: BlockGetter, pos: BlockPos) = 1f

    companion object {
        val AXIS: EnumProperty<Direction.Axis> = BlockStateProperties.HORIZONTAL_AXIS
        private val SHAPE_Z = box(6.0, 0.0, 0.0, 10.0, 16.0, 16.0)
        private val SHAPE_X = box(0.0, 0.0, 6.0, 16.0, 16.0, 10.0)
    }
}

/** Eaten slice by slice like cake, without the cake's candles. */
class CheeseBlock(properties: Properties) : CakeBlock(properties) {
    override fun useItemOn(
        stack: ItemStack, state: BlockState, level: Level, pos: BlockPos, player: Player, hand: InteractionHand, hit: BlockHitResult,
    ): InteractionResult = InteractionResult.TRY_WITH_EMPTY_HAND
}

/** A fluid tank that joins with tanks stacked above and below. */
class FluidTankBlock(properties: Properties) : ShapedBlock(properties, box(0.8, 0.0, 0.8, 15.2, 16.0, 15.2)) {
    init {
        registerDefaultState(stateDefinition.any().setValue(UP, false).setValue(DOWN, false))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(UP, DOWN)
    }

    override fun getStateForPlacement(context: BlockPlaceContext): BlockState = defaultBlockState()
        .setValue(UP, context.level.getBlockState(context.clickedPos.above()).`is`(this))
        .setValue(DOWN, context.level.getBlockState(context.clickedPos.below()).`is`(this))

    override fun updateShape(
        state: BlockState, level: LevelReader, ticks: ScheduledTickAccess, pos: BlockPos, side: Direction, neighborPos: BlockPos,
        neighbor: BlockState, random: RandomSource,
    ): BlockState = when (side) {
        Direction.UP -> state.setValue(UP, neighbor.`is`(this))
        Direction.DOWN -> state.setValue(DOWN, neighbor.`is`(this))
        else -> state
    }

    companion object {
        val UP = BlockStateProperties.UP
        val DOWN = BlockStateProperties.DOWN
    }
}

/** Which corner of a 2x2 hydraulic platform a block is, or [NONE] while it is not part of one. */
enum class PlatformCorner : StringRepresentable {
    NONE, NW, NE, SW, SE;

    override fun getSerializedName() = name.lowercase()
}

/** What a [MultiblockPartBlock] belongs to, with that structure's collision shape. */
enum class MultiblockType(val shape: VoxelShape) : StringRepresentable {
    SOLAR(Block.box(0.0, 3.2, 0.0, 16.0, 12.8, 16.0)),
    SS_BASE(Block.box(0.0, 0.0, 0.0, 16.0, 16.0, 16.0)),
    ROCKET_PAD(Block.box(0.0, 0.0, 0.0, 16.0, 3.0, 16.0)),
    ROCKET_ASSEMBLER(Block.box(0.0, 0.0, 0.0, 16.0, 16.0, 16.0)),
    SOLAR_PANEL(Block.box(0.0, 3.2, 0.0, 16.0, 12.8, 16.0)),
    CRYO_CHAMBER(Block.box(0.0, 0.0, 0.0, 16.0, 16.0, 16.0)),
    BUGGY_PAD(Block.box(0.0, 0.0, 0.0, 16.0, 3.0, 16.0)),
    MINER_BASE(Block.box(0.0, 0.0, 0.0, 16.0, 16.0, 16.0)),
    DISH_LARGE(Block.box(0.0, 0.0, 0.0, 16.0, 16.0, 16.0)),
    LASER_TURRET(Block.box(0.0, 0.0, 0.0, 16.0, 16.0, 16.0));

    override fun getSerializedName() = name.lowercase()
}

/** An invisible filler block of a multiblock machine; breaking it breaks the machine. */
class MultiblockPartBlock(properties: Properties) : Block(properties) {
    init {
        registerDefaultState(stateDefinition.any().setValue(TYPE, MultiblockType.SOLAR))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(TYPE)
    }

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape =
        state.getValue(TYPE).shape

    companion object {
        val TYPE: EnumProperty<MultiblockType> = EnumProperty.create("type", MultiblockType::class.java)
    }
}

/** Which way an air lock seal spans its frame. */
enum class SealConnection(val shape: VoxelShape) : StringRepresentable {
    X(Block.box(4.0, 0.0, 0.0, 12.0, 16.0, 16.0)),
    Z(Block.box(0.0, 0.0, 4.0, 16.0, 16.0, 12.0)),
    FLAT(Block.box(0.0, 4.0, 0.0, 16.0, 12.0, 16.0));

    override fun getSerializedName() = name.lowercase()
}
