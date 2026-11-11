package host.bisquit.space.content.core.blocks

import com.mojang.serialization.MapCodec
import host.bisquit.space.core.block.FacingBlock
import net.minecraft.advancements.critereon.StatePropertiesPredicate
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.util.StringRepresentable
import net.minecraft.util.valueproviders.UniformInt
import net.minecraft.world.entity.Entity
import net.minecraft.world.ItemInteractionResult
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.ItemLike
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelAccessor
import net.minecraft.world.level.block.AirBlock
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.CakeBlock
import net.minecraft.world.level.block.FallingBlock
import net.minecraft.world.level.block.PipeBlock
import net.minecraft.world.level.block.Rotation
import net.minecraft.world.level.block.SimpleWaterloggedBlock
import net.minecraft.world.level.block.SlabBlock
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.block.state.properties.BooleanProperty
import net.minecraft.world.level.block.state.properties.EnumProperty
import net.minecraft.world.level.block.state.properties.IntegerProperty
import net.minecraft.world.level.block.state.properties.SlabType
import net.minecraft.world.level.material.FluidState
import net.minecraft.world.level.material.Fluids
import net.minecraft.world.level.storage.loot.LootPool
import net.minecraft.world.level.storage.loot.LootTable
import net.minecraft.world.level.storage.loot.entries.LootItem
import net.minecraft.world.level.storage.loot.functions.ApplyExplosionDecay
import net.minecraft.world.level.storage.loot.functions.LootItemFunction
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction
import net.minecraft.world.level.storage.loot.predicates.LootItemBlockStatePropertyCondition
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue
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
fun slabLoot(block: Block): LootTable.Builder = countLoot(
    block,
    SetItemCountFunction.setCount(ConstantValue.exactly(2f)).`when`(
        LootItemBlockStatePropertyCondition.hasBlockStateProperties(block)
            .setProperties(StatePropertiesPredicate.Builder.properties().hasProperty(SlabBlock.TYPE, SlabType.DOUBLE)),
    ),
)

/** Loot of [count] times [item]. */
fun fixedLoot(item: Supplier<out ItemLike>, count: Float): LootTable.Builder =
    countLoot(item.get(), SetItemCountFunction.setCount(ConstantValue.exactly(count)))

private fun countLoot(item: ItemLike, count: LootItemFunction.Builder): LootTable.Builder = LootTable.lootTable().withPool(
    LootPool.lootPool().setRolls(ConstantValue.exactly(1f))
        .add(LootItem.lootTableItem(item).apply(count).apply(ApplyExplosionDecay.explosionDecay())),
)

/** A block with one fixed shape that is not a full cube. */
open class ShapedBlock(properties: Properties, private val shape: VoxelShape) : Block(properties) {
    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape = shape
}

/** A [FacingBlock] with a shape per facing. [facesAway] makes it face where the player looks instead of at the player. */
class ShapedFacingBlock(
    properties: Properties,
    private val shapes: Map<Direction, VoxelShape>,
    private val facesAway: Boolean = false,
) : FacingBlock(properties) {
    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape =
        shapes.getValue(state.getValue(FACING))

    override fun getStateForPlacement(context: BlockPlaceContext): BlockState =
        if (facesAway) defaultBlockState().setValue(FACING, context.horizontalDirection) else super.getStateForPlacement(context)
}

/** A pipe or wire that connects to neighbouring conduits of the same [network]. */
class ConduitBlock(private val network: String, private val apothem: Float, properties: Properties) : PipeBlock(apothem, properties) {
    init {
        registerDefaultState(PROPERTY_BY_DIRECTION.values.fold(stateDefinition.any()) { state, side -> state.setValue(side, false) })
    }

    override fun codec(): MapCodec<ConduitBlock> = simpleCodec { ConduitBlock(network, apothem, it) }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(NORTH, EAST, SOUTH, WEST, UP, DOWN)
    }

    override fun getStateForPlacement(context: BlockPlaceContext): BlockState =
        Direction.entries.fold(defaultBlockState()) { state, side ->
            state.setValue(PROPERTY_BY_DIRECTION.getValue(side), connectsTo(context.level.getBlockState(context.clickedPos.relative(side))))
        }

    override fun updateShape(
        state: BlockState, side: Direction, neighbor: BlockState, level: LevelAccessor, pos: BlockPos, neighborPos: BlockPos,
    ): BlockState = state.setValue(PROPERTY_BY_DIRECTION.getValue(side), connectsTo(neighbor))

    private fun connectsTo(neighbor: BlockState) = (neighbor.block as? ConduitBlock)?.network == network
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

    override fun propagatesSkylightDown(state: BlockState, level: BlockGetter, pos: BlockPos) = true

    override fun getShadeBrightness(state: BlockState, level: BlockGetter, pos: BlockPos) = 1f

    companion object {
        val AXIS: EnumProperty<Direction.Axis> = BlockStateProperties.HORIZONTAL_AXIS
        private val SHAPE_Z = box(6.0, 0.0, 0.0, 10.0, 16.0, 16.0)
        private val SHAPE_X = box(0.0, 0.0, 6.0, 16.0, 16.0, 10.0)
    }
}

/** A thin floor grating hanging in the top of the block that water can flow through. */
class GratingBlock(properties: Properties) : ShapedBlock(properties, box(0.0, 14.0, 0.0, 16.0, 16.0, 16.0)), SimpleWaterloggedBlock {
    init {
        registerDefaultState(stateDefinition.any().setValue(WATERLOGGED, false))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(WATERLOGGED)
    }

    override fun getStateForPlacement(context: BlockPlaceContext): BlockState =
        defaultBlockState().setValue(WATERLOGGED, host.bisquit.space.admin.AdminConfig.allowLiquidGratings.get() && context.level.getFluidState(context.clickedPos).type == Fluids.WATER)

    override fun canPlaceLiquid(player: net.minecraft.world.entity.player.Player?, level: BlockGetter, pos: BlockPos, state: BlockState, fluid: net.minecraft.world.level.material.Fluid) =
        host.bisquit.space.admin.AdminConfig.allowLiquidGratings.get() && !state.getValue(WATERLOGGED) && fluid == Fluids.WATER

    override fun getFluidState(state: BlockState): FluidState =
        if (state.getValue(WATERLOGGED)) Fluids.WATER.getSource(false) else super.getFluidState(state)

    override fun updateShape(
        state: BlockState, side: Direction, neighbor: BlockState, level: LevelAccessor, pos: BlockPos, neighborPos: BlockPos,
    ): BlockState {
        if (state.getValue(WATERLOGGED)) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level))
        return state
    }

    companion object {
        val WATERLOGGED = BlockStateProperties.WATERLOGGED
    }
}

/** A meteor that falls like sand when unsupported. */
class FallenMeteorBlock(properties: Properties) : FallingBlock(properties) {
    override fun codec(): MapCodec<FallenMeteorBlock> = simpleCodec(::FallenMeteorBlock)

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape = SHAPE

    override fun getExpDrop(state: BlockState, level: LevelAccessor, pos: BlockPos, blockEntity: BlockEntity?, breaker: Entity?, tool: ItemStack) =
        XP.sample(level.random)

    private companion object {
        val SHAPE: VoxelShape = box(2.4, 0.8, 2.4, 13.6, 12.0, 13.6)
        val XP: UniformInt = UniformInt.of(3, 7)
    }
}

/** Eaten slice by slice like cake, without the cake's candles. */
class CheeseBlock(properties: Properties) : CakeBlock(properties) {
    override fun codec(): MapCodec<CakeBlock> = simpleCodec(::CheeseBlock)

    override fun useItemOn(
        stack: ItemStack, state: BlockState, level: Level, pos: BlockPos, player: Player, hand: InteractionHand, hit: BlockHitResult,
    ): ItemInteractionResult = ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
}

/** Oxygen-filled air inside sealed areas. */
class BreathableAirBlock(properties: Properties) : AirBlock(properties) {
    init {
        registerDefaultState(stateDefinition.any().setValue(THERMAL, false))
    }

    override fun codec(): MapCodec<AirBlock> = simpleCodec(::BreathableAirBlock)

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(THERMAL)
    }

    companion object {
        val THERMAL = BooleanProperty.create("thermal")
    }
}

/** A lamp that attaches to the face of a solid block, pointing away from it. */
class ArcLampBlock(properties: Properties) : Block(properties) {
    init {
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(FACING)
    }

    override fun getStateForPlacement(context: BlockPlaceContext): BlockState {
        val side = context.clickedFace
        val support = context.clickedPos.relative(side.opposite)
        val attached = context.level.getBlockState(support).isFaceSturdy(context.level, support, side)
        return defaultBlockState().setValue(FACING, if (attached) side.opposite else side)
    }

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape =
        SHAPES.getValue(state.getValue(FACING))

    override fun rotate(state: BlockState, rotation: Rotation): BlockState = state.setValue(FACING, rotation.rotate(state.getValue(FACING)))

    companion object {
        val FACING = BlockStateProperties.FACING
        private val SHAPES = mapOf(
            Direction.DOWN to box(3.2, 0.0, 3.2, 12.8, 9.6, 12.8),
            Direction.UP to box(3.2, 6.4, 3.2, 12.8, 16.0, 12.8),
            Direction.NORTH to box(3.2, 3.2, 0.0, 12.8, 12.8, 9.6),
            Direction.SOUTH to box(3.2, 3.2, 6.4, 12.8, 12.8, 16.0),
            Direction.WEST to box(0.0, 3.2, 3.2, 9.6, 12.8, 12.8),
            Direction.EAST to box(6.4, 3.2, 3.2, 16.0, 12.8, 12.8),
        )
    }
}

/** A block that can face any of the six directions, turned toward the player when placed. */
class OmniFacingBlock(properties: Properties) : Block(properties) {
    init {
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(FACING)
    }

    override fun getStateForPlacement(context: BlockPlaceContext): BlockState =
        defaultBlockState().setValue(FACING, context.nearestLookingDirection.opposite)

    override fun rotate(state: BlockState, rotation: Rotation): BlockState = state.setValue(FACING, rotation.rotate(state.getValue(FACING)))

    companion object {
        val FACING = BlockStateProperties.FACING
    }
}

/** A display screen panel; screens next to each other join into one display. */
class ScreenBlock(properties: Properties) : Block(properties) {
    init {
        registerDefaultState(
            stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(UP, false).setValue(DOWN, false).setValue(LEFT, false).setValue(RIGHT, false),
        )
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(FACING, UP, DOWN, LEFT, RIGHT)
    }

    override fun getStateForPlacement(context: BlockPlaceContext): BlockState =
        defaultBlockState().setValue(FACING, context.horizontalDirection.opposite)

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape =
        SHAPES.getValue(state.getValue(FACING))

    override fun rotate(state: BlockState, rotation: Rotation): BlockState = state.setValue(FACING, rotation.rotate(state.getValue(FACING)))

    companion object {
        val FACING = BlockStateProperties.FACING
        val UP = BlockStateProperties.UP
        val DOWN = BlockStateProperties.DOWN
        val LEFT = BooleanProperty.create("left")
        val RIGHT = BooleanProperty.create("right")
        private const val FRONT = 0.094 * 16
        private const val BACK = 16 - FRONT
        private val SHAPES = mapOf(
            Direction.DOWN to box(0.0, 0.0, 0.0, 16.0, BACK, 16.0),
            Direction.UP to box(0.0, FRONT, 0.0, 16.0, 16.0, 16.0),
            Direction.NORTH to box(0.0, 0.0, FRONT, 16.0, 16.0, 16.0),
            Direction.SOUTH to box(0.0, 0.0, 0.0, 16.0, 16.0, BACK),
            Direction.WEST to box(FRONT, 0.0, 0.0, 16.0, 16.0, 16.0),
            Direction.EAST to box(0.0, 0.0, 0.0, BACK, 16.0, 16.0),
        )
    }
}

/** A space station thruster mounted on the side of a block; [REVERSED] spins the station the other way. */
class SpinThrusterBlock(properties: Properties) : FacingBlock(properties) {
    init {
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(REVERSED, false))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        super.createBlockStateDefinition(builder)
        builder.add(REVERSED)
    }

    override fun getStateForPlacement(context: BlockPlaceContext): BlockState =
        if (context.clickedFace.axis.isHorizontal) defaultBlockState().setValue(FACING, context.clickedFace) else super.getStateForPlacement(context)

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape =
        SHAPES.getValue(state.getValue(FACING))

    companion object {
        val REVERSED = BooleanProperty.create("reversed")
        private val SHAPES = horizontalShapes(3.2, 3.2, 6.4, 12.8, 12.8, 16.0)
    }
}

/** A tin block hiding a player detector; [MOON] disguises it as moon rock instead. */
class ConcealedDetectorBlock(properties: Properties) : FacingBlock(properties) {
    init {
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(MOON, false).setValue(DETECTED, false))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        super.createBlockStateDefinition(builder)
        builder.add(MOON, DETECTED)
    }

    companion object {
        val MOON = BooleanProperty.create("moon")
        val DETECTED = BooleanProperty.create("detected")
    }
}

/** A tin block that carries a redstone signal like wire. */
class ConcealedRedstoneBlock(properties: Properties) : Block(properties) {
    init {
        registerDefaultState(stateDefinition.any().setValue(POWER, 0))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(POWER)
    }

    companion object {
        val POWER: IntegerProperty = BlockStateProperties.POWER
    }
}

/** Emits a redstone signal while [ACTIVE], which tracks oxygen around it. */
class OxygenDetectorBlock(properties: Properties) : Block(properties) {
    init {
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(ACTIVE)
    }

    companion object {
        val ACTIVE = BooleanProperty.create("active")
    }
}

/** A wall-mounted emergency post that may hold an emergency kit. */
class EmergencyPostBlock(properties: Properties) : Block(properties) {
    init {
        registerDefaultState(stateDefinition.any().setValue(KIT, false))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(KIT)
    }

    companion object {
        val KIT = BooleanProperty.create("kit")
    }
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
        state: BlockState, side: Direction, neighbor: BlockState, level: LevelAccessor, pos: BlockPos, neighborPos: BlockPos,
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

/** One block of a 2x2 hydraulic lift platform. */
class PlatformBlock(properties: Properties) : ShapedBlock(properties, box(0.0, 6.0, 0.0, 16.0, 14.0, 16.0)) {
    init {
        registerDefaultState(stateDefinition.any().setValue(CORNER, PlatformCorner.NONE))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(CORNER)
    }

    companion object {
        val CORNER: EnumProperty<PlatformCorner> = EnumProperty.create("corner", PlatformCorner::class.java)
    }
}

/** What a [MultiblockPartBlock] belongs to, with that structure's collision shape. */
enum class MultiblockType(val shape: VoxelShape) : StringRepresentable {
    SOLAR(Block.box(0.0, 3.2, 0.0, 16.0, 12.8, 16.0)),
    SS_BASE(Block.box(0.0, 0.0, 0.0, 16.0, 16.0, 16.0)),
    ROCKET_PAD(Block.box(0.0, 0.0, 0.0, 16.0, 3.0, 16.0)),
    NASA_WORKBENCH(Block.box(0.0, 0.0, 0.0, 16.0, 16.0, 16.0)),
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

/** The seal an active air lock fills its frame with. */
class AirLockSealBlock(properties: Properties) : Block(properties) {
    init {
        registerDefaultState(stateDefinition.any().setValue(CONNECTION, SealConnection.X))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(CONNECTION)
    }

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape =
        state.getValue(CONNECTION).shape

    companion object {
        val CONNECTION: EnumProperty<SealConnection> = EnumProperty.create("connection", SealConnection::class.java)
    }
}
