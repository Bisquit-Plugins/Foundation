package host.bisquit.foundation.fixture

import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.fluid.SpaceFluids
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundEvents
import net.minecraft.util.RandomSource
import net.minecraft.util.StringRepresentable
import net.minecraft.world.attribute.EnvironmentAttributes
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.*
import net.minecraft.world.level.block.*
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.EnumProperty
import net.minecraft.world.level.block.state.properties.IntegerProperty
import net.minecraft.world.level.material.*
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.Shapes
import java.util.Optional

enum class GratingLiquid : StringRepresentable {
    EMPTY, WATER, LAVA, OIL, FUEL, BACTERIAL_SLUDGE, SULPHURIC_ACID, LIQUID_ETHANE_METHANE, HELIUM_HYDROGEN;
    override fun getSerializedName() = name.lowercase()
    private val entry get() = SpaceFluids.all.firstOrNull { it.id == serializedName }
    val fluid: FlowingFluid get() = when (this) {
        EMPTY, WATER -> Fluids.WATER
        LAVA -> Fluids.LAVA
        else -> requireNotNull(entry).source.get()
    }
    val light get() = if (this == LAVA) 15 else entry?.blockLight ?: 0
    fun dropOff(level: Level) =
        if (this == LAVA && !level.environmentAttributes().getDimensionValue(EnvironmentAttributes.FAST_LAVA)) 2 else entry?.dropOff ?: 1

    companion object {
        fun of(fluid: Fluid) = entries.firstOrNull { it != EMPTY && it.fluid.isSame(fluid) } ?: EMPTY
    }
}

/** A porous floor whose contained fluid retains its flowing level. */
class GratingBlock(properties: Properties) : Block(properties.dynamicShape().pushReaction(PushReaction.IMMOVEABLE).lightLevel { it.getValue(LIQUID).light }),
    LiquidBlockContainer, BucketPickup {
    init { registerDefaultState(stateDefinition.any().setValue(LIQUID, GratingLiquid.EMPTY).setValue(LEVEL, 0)) }
    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) { builder.add(LIQUID, LEVEL) }
    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) = SHAPE
    override fun getCollisionShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) = SHAPE
    override fun getOcclusionShape(state: BlockState) = Shapes.empty()
    override fun getBlockSupportShape(state: BlockState, level: BlockGetter, pos: BlockPos) = Shapes.empty()
    override fun getLightDampening(state: BlockState) = 0

    override fun getStateForPlacement(context: BlockPlaceContext): BlockState {
        if (!AdminConfig.allowLiquidGratings.get()) return defaultBlockState()
        return contained(defaultBlockState(), context.level.getFluidState(context.clickedPos))
    }

    private fun contained(state: BlockState, fluid: FluidState): BlockState {
        val liquid = GratingLiquid.of(fluid.type)
        return state.setValue(LIQUID, liquid).setValue(LEVEL,
            if (liquid == GratingLiquid.EMPTY || fluid.isSource) 0 else if (fluid.getValue(FlowingFluid.FALLING)) 8 else 8 - fluid.amount)
    }

    override fun getFluidState(state: BlockState): FluidState {
        val liquid = state.getValue(LIQUID)
        if (liquid == GratingLiquid.EMPTY) return Fluids.EMPTY.defaultFluidState()
        val depth = state.getValue(LEVEL)
        return if (depth == 0) liquid.fluid.getSource(false) else liquid.fluid.getFlowing(if (depth >= 8) 8 else 8 - depth, depth >= 8)
    }

    override fun canPlaceLiquid(user: LivingEntity?, level: BlockGetter, pos: BlockPos, state: BlockState, fluid: Fluid) =
        AdminConfig.allowLiquidGratings.get() && GratingLiquid.of(fluid) != GratingLiquid.EMPTY && (state.getValue(LIQUID) == GratingLiquid.EMPTY ||
            !state.fluidState.isSource && state.fluidState.type.isSame(fluid))

    override fun placeLiquid(level: LevelAccessor, pos: BlockPos, state: BlockState, fluid: FluidState): Boolean {
        if (!canPlaceLiquid(null, level, pos, state, fluid.type)) return false
        if (!level.isClientSide) {
            level.setBlock(pos, contained(state, fluid), UPDATE_ALL)
            level.scheduleTick(pos, this, fluid.type.getTickDelay(level))
        }
        return true
    }

    override fun pickupBlock(user: LivingEntity?, level: LevelAccessor, pos: BlockPos, state: BlockState): ItemStack {
        if (state.getValue(LIQUID) == GratingLiquid.EMPTY || !state.fluidState.isSource) return ItemStack.EMPTY
        val bucket = state.getValue(LIQUID).fluid.bucket
        if (bucket == Items.AIR) return ItemStack.EMPTY
        level.setBlock(pos, defaultBlockState(), UPDATE_ALL)
        return ItemStack(bucket)
    }
    @Suppress("OVERRIDE_DEPRECATION")
    override fun getPickupSound(): Optional<SoundEvent> = Optional.of(SoundEvents.BUCKET_FILL)
    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, oldState: BlockState, moving: Boolean) { schedule(state, level, pos) }
    override fun updateShape(state: BlockState, level: LevelReader, ticks: ScheduledTickAccess, pos: BlockPos, side: Direction, neighborPos: BlockPos,
        neighbor: BlockState, random: RandomSource): BlockState {
        schedule(state, level, ticks, pos)
        return state
    }
    private fun schedule(state: BlockState, level: Level, pos: BlockPos) = schedule(state, level, level, pos)
    private fun schedule(state: BlockState, level: LevelReader, ticks: ScheduledTickAccess, pos: BlockPos) {
        val liquid = state.getValue(LIQUID)
        ticks.scheduleTick(pos, this, if (liquid == GratingLiquid.EMPTY) 1 else liquid.fluid.getTickDelay(level))
    }

    override fun tick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) {
        if (!AdminConfig.allowLiquidGratings.get()) return
        if (state.getValue(LIQUID) == GratingLiquid.EMPTY) {
            val above = level.getFluidState(pos.above())
            val neighbors = Direction.Plane.HORIZONTAL.map { level.getFluidState(pos.relative(it)) }
            val incoming = (listOf(above) + neighbors).firstOrNull { !it.isEmpty && GratingLiquid.of(it.type) != GratingLiquid.EMPTY } ?: return
            val liquid = GratingLiquid.of(incoming.type)
            val fluid = liquid.fluid
            val drop = liquid.dropOff(level)
            val amount = (neighbors.filter { it.type.isSame(fluid) }.maxOfOrNull { it.amount } ?: 0) - drop
            if (above.type.isSame(fluid)) placeLiquid(level, pos, state, fluid.getFlowing(8, true))
            else if (amount > 0) placeLiquid(level, pos, state, fluid.getFlowing(amount, false))
            return
        }
        var current = state
        val fluid = state.getValue(LIQUID).fluid
        val drop = state.getValue(LIQUID).dropOff(level)
        if (!state.fluidState.isSource) {
            val above = level.getFluidState(pos.above())
            val neighbors = Direction.Plane.HORIZONTAL.map { level.getFluidState(pos.relative(it)) }.filter { it.type.isSame(fluid) }
            val amount = (neighbors.maxOfOrNull { it.amount } ?: 0) - drop
            val source = fluid == Fluids.WATER && neighbors.count { it.isSource } >= 2 && (level.getBlockState(pos.below())
                .isSolid || level.getFluidState(pos.below()).isSource)
            current = when {
                source -> contained(state, fluid.getSource(false))
                above.type.isSame(fluid) -> contained(state, fluid.getFlowing(8, true))
                amount > 0 -> contained(state, fluid.getFlowing(amount, false))
                else -> defaultBlockState()
            }
            if (current != state) level.setBlockAndUpdate(pos, current)
            if (current.getValue(LIQUID) == GratingLiquid.EMPTY) return
        }
        if (current.fluidState.isSource) {
            fluid.tick(level, pos, current, current.fluidState)
            return
        }
        var changed = current != state
        fun flow(target: BlockPos, flowing: FluidState): Boolean {
            val neighbor = level.getBlockState(target)
            val block = neighbor.block
            if (block is LiquidBlockContainer) return block.placeLiquid(level, target, neighbor, flowing).also {
                if (it && level.getBlockState(target) != neighbor) changed = true
            }
            if (!neighbor.canBeReplaced(flowing.type) || neighbor.fluidState.isSource) return false
            if (!neighbor.isAir && neighbor.fluidState.isEmpty) dropResources(neighbor, level, target)
            if (level.setBlockAndUpdate(target, flowing.createLegacyBlock())) changed = true
            return true
        }
        val below = level.getBlockState(pos.below())
        val falls = flow(pos.below(), fluid.getFlowing(8, true)) || below.fluidState.type.isSame(fluid)
        if (!falls) {
            val amount = (if (current.getValue(LEVEL) >= 8) 8 else current.fluidState.amount) - drop
            if (amount > 0) Direction.Plane.HORIZONTAL.forEach { flow(pos.relative(it), fluid.getFlowing(amount, false)) }
        }
        if (changed) schedule(current, level, pos)
    }
    companion object {
        val LIQUID: EnumProperty<GratingLiquid> = EnumProperty.create("liquid", GratingLiquid::class.java)
        val LEVEL: IntegerProperty = IntegerProperty.create("level", 0, 15)
        private val SHAPE = box(0.0, 14.0, 0.0, 16.0, 16.0, 16.0)
    }
}
