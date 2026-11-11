package host.bisquit.space.fixture

import host.bisquit.space.admin.AdminConfig
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundEvents
import net.minecraft.util.RandomSource
import net.minecraft.util.StringRepresentable
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.player.Player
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
import net.minecraft.world.phys.shapes.EntityCollisionContext
import net.minecraft.world.phys.shapes.Shapes
import java.util.Optional

enum class GratingLiquid : StringRepresentable {
    EMPTY, WATER, LAVA;
    override fun getSerializedName() = name.lowercase()
    val fluid: FlowingFluid get() = if (this == LAVA) Fluids.LAVA else Fluids.WATER
}

/** A porous floor. Fluids retain their flowing level and dropped items fall through the mesh. */
class GratingBlock(properties: Properties) : Block(properties.dynamicShape().pushReaction(PushReaction.BLOCK).lightLevel { if (it.getValue(LIQUID) == GratingLiquid.LAVA) 15 else 0 }), LiquidBlockContainer, BucketPickup {
    init { registerDefaultState(stateDefinition.any().setValue(LIQUID, GratingLiquid.EMPTY).setValue(LEVEL, 0)) }
    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) { builder.add(LIQUID, LEVEL) }
    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) = box(0.0, 14.0, 0.0, 16.0, 16.0, 16.0)
    override fun getCollisionShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) =
        if ((context as? EntityCollisionContext)?.entity == null || context.entity is ItemEntity) Shapes.empty() else getShape(state, level, pos, context)
    override fun getOcclusionShape(state: BlockState, level: BlockGetter, pos: BlockPos) = Shapes.empty()
    override fun getBlockSupportShape(state: BlockState, level: BlockGetter, pos: BlockPos) = Shapes.empty()
    override fun getLightBlock(state: BlockState, level: BlockGetter, pos: BlockPos) = 0

    override fun getStateForPlacement(context: BlockPlaceContext): BlockState {
        if (!AdminConfig.allowLiquidGratings.get()) return defaultBlockState()
        return contained(defaultBlockState(), context.level.getFluidState(context.clickedPos))
    }

    private fun contained(state: BlockState, fluid: FluidState): BlockState {
        val liquid = when { fluid.type.isSame(Fluids.WATER) -> GratingLiquid.WATER; fluid.type.isSame(Fluids.LAVA) -> GratingLiquid.LAVA; else -> GratingLiquid.EMPTY }
        return state.setValue(LIQUID, liquid).setValue(LEVEL, if (liquid == GratingLiquid.EMPTY || fluid.isSource) 0 else if (fluid.getValue(FlowingFluid.FALLING)) 8 else 8 - fluid.amount)
    }

    override fun getFluidState(state: BlockState): FluidState {
        val liquid = state.getValue(LIQUID)
        if (liquid == GratingLiquid.EMPTY) return Fluids.EMPTY.defaultFluidState()
        val depth = state.getValue(LEVEL)
        return if (depth == 0) liquid.fluid.getSource(false) else liquid.fluid.getFlowing(if (depth >= 8) 8 else 8 - depth, depth >= 8)
    }

    override fun canPlaceLiquid(player: Player?, level: BlockGetter, pos: BlockPos, state: BlockState, fluid: Fluid) =
        AdminConfig.allowLiquidGratings.get() && (fluid.isSame(Fluids.WATER) || fluid.isSame(Fluids.LAVA)) && (state.getValue(LIQUID) == GratingLiquid.EMPTY || !state.fluidState.isSource && state.fluidState.type.isSame(fluid))

    override fun placeLiquid(level: LevelAccessor, pos: BlockPos, state: BlockState, fluid: FluidState): Boolean {
        if (!canPlaceLiquid(null, level, pos, state, fluid.type)) return false
        if (!level.isClientSide) {
            level.setBlock(pos, contained(state, fluid), UPDATE_ALL)
            level.scheduleTick(pos, this, fluid.type.getTickDelay(level))
        }
        return true
    }

    override fun pickupBlock(player: Player?, level: LevelAccessor, pos: BlockPos, state: BlockState): ItemStack {
        if (state.getValue(LIQUID) == GratingLiquid.EMPTY || !state.fluidState.isSource) return ItemStack.EMPTY
        level.setBlock(pos, defaultBlockState(), UPDATE_ALL)
        return ItemStack(if (state.getValue(LIQUID) == GratingLiquid.LAVA) Items.LAVA_BUCKET else Items.WATER_BUCKET)
    }
    override fun getPickupSound(): Optional<SoundEvent> = Optional.of(SoundEvents.BUCKET_FILL)
    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, oldState: BlockState, moving: Boolean) { schedule(state, level, pos) }
    override fun updateShape(state: BlockState, side: Direction, neighbor: BlockState, level: LevelAccessor, pos: BlockPos, neighborPos: BlockPos): BlockState {
        schedule(state, level, pos)
        return state
    }
    private fun schedule(state: BlockState, level: LevelAccessor, pos: BlockPos) {
        val liquid = state.getValue(LIQUID)
        level.scheduleTick(pos, this, if (liquid == GratingLiquid.EMPTY) 1 else liquid.fluid.getTickDelay(level))
    }

    override fun tick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) {
        if (state.getValue(LIQUID) == GratingLiquid.EMPTY) {
            val above = level.getFluidState(pos.above())
            val neighbors = Direction.Plane.HORIZONTAL.map { level.getFluidState(pos.relative(it)) }
            val incoming = (listOf(above) + neighbors).firstOrNull { !it.isEmpty && (it.type.isSame(Fluids.WATER) || it.type.isSame(Fluids.LAVA)) } ?: return
            val fluid = if (incoming.type.isSame(Fluids.LAVA)) Fluids.LAVA else Fluids.WATER
            val drop = if (fluid == Fluids.LAVA && !level.dimensionType().ultraWarm()) 2 else 1
            val amount = (neighbors.filter { it.type.isSame(fluid) }.maxOfOrNull { it.amount } ?: 0) - drop
            if (above.type.isSame(fluid)) placeLiquid(level, pos, state, fluid.getFlowing(8, true))
            else if (amount > 0) placeLiquid(level, pos, state, fluid.getFlowing(amount, false))
            return
        }
        var current = state
        val fluid = state.getValue(LIQUID).fluid
        val drop = if (fluid == Fluids.LAVA && !level.dimensionType().ultraWarm()) 2 else 1
        if (!state.fluidState.isSource) {
            val above = level.getFluidState(pos.above())
            val neighbors = Direction.Plane.HORIZONTAL.map { level.getFluidState(pos.relative(it)) }.filter { it.type.isSame(fluid) }
            val amount = (neighbors.maxOfOrNull { it.amount } ?: 0) - drop
            val source = fluid == Fluids.WATER && neighbors.count { it.isSource } >= 2 && (level.getBlockState(pos.below()).blocksMotion() || level.getFluidState(pos.below()).isSource)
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
            fluid.tick(level, pos, current.fluidState)
            schedule(current, level, pos)
            return
        }
        fun flow(target: BlockPos, flowing: FluidState): Boolean {
            val neighbor = level.getBlockState(target)
            if (neighbor.block is LiquidBlockContainer) return (neighbor.block as LiquidBlockContainer).placeLiquid(level, target, neighbor, flowing)
            if (!neighbor.canBeReplaced(flowing.type) || neighbor.fluidState.isSource) return false
            if (!neighbor.isAir && neighbor.fluidState.isEmpty) dropResources(neighbor, level, target)
            level.setBlockAndUpdate(target, flowing.createLegacyBlock())
            return true
        }
        val below = level.getBlockState(pos.below())
        val falls = flow(pos.below(), fluid.getFlowing(8, true)) || below.fluidState.type.isSame(fluid)
        if (!falls) {
            val amount = (if (current.getValue(LEVEL) >= 8) 8 else current.fluidState.amount) - drop
            if (amount > 0) Direction.Plane.HORIZONTAL.forEach { flow(pos.relative(it), fluid.getFlowing(amount, false)) }
        }
        schedule(current, level, pos)
    }
    companion object {
        val LIQUID: EnumProperty<GratingLiquid> = EnumProperty.create("liquid", GratingLiquid::class.java)
        val LEVEL: IntegerProperty = IntegerProperty.create("level", 0, 15)
    }
}
