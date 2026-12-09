package host.bisquit.foundation.rocket

import com.mojang.serialization.MapCodec
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.core.blocks.MultiblockPartBlock
import host.bisquit.foundation.content.core.blocks.MultiblockType
import host.bisquit.foundation.content.gs.blocks.LandingPadPartBlock
import host.bisquit.foundation.vehicle.GroundVehicle
import host.bisquit.foundation.vehicle.VehicleFuelDock
import host.bisquit.foundation.vehicle.VehicleKind
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.block.BaseEntityBlock
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.RenderShape
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityTicker
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.VoxelShape
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction
import kotlin.math.abs

/**
 * A square of single pads that assembles into one full pad: Galacticraft's 3x3 launch pad and GalaxySpace's 5x5
 * advanced pad. The center becomes [full], the rest become filler parts.
 */
enum class PadKind(val radius: Int, private val singleId: String, private val fullId: String, fullHeight: Double) {
    STANDARD(1, "landing_pad", "landing_pad_full", 4.0),
    ADVANCED(2, "advanced_landing_pad", "advanced_landing_pad_full", 5.0);

    /** The full pad's model stands taller than its parts, so its sides must not be culled against them. */
    val fullOcclusion: VoxelShape = Block.box(0.0, 0.0, 0.0, 16.0, fullHeight, 16.0)

    val size get() = radius * 2 + 1
    val single: Block by lazy { block(singleId) }
    val full: Block by lazy { block(fullId) }
    private val part: Block by lazy { block(if (this == STANDARD) "multiblock_part" else "advanced_landing_pad_part") }

    /** The pads to give back when a launching rocket takes this pad along. */
    val padItems: ItemStack get() = ItemStack(single, size * size)

    fun partState(dx: Int, dz: Int): BlockState = when (this) {
        STANDARD -> part.defaultBlockState().setValue(MultiblockPartBlock.TYPE, MultiblockType.ROCKET_PAD)
        ADVANCED -> part.defaultBlockState()
            .setValue(LandingPadPartBlock.EDGE, abs(dx) == radius || abs(dz) == radius)
    }

    fun isPart(state: BlockState) = when (this) {
        STANDARD -> state.block === part && state.getValue(MultiblockPartBlock.TYPE) == MultiblockType.ROCKET_PAD
        ADVANCED -> state.block === part
    }

    fun area(center: BlockPos): Sequence<BlockPos> = sequence {
        for (dx in -radius..radius) for (dz in -radius..radius) yield(center.offset(dx, 0, dz))
    }

    /** The full pad that [pos] (a full pad or one of its parts) belongs to. */
    fun centerOf(level: BlockGetter, pos: BlockPos): BlockPos? = area(pos).firstOrNull {
        (level !is LevelReader || level.hasChunkAt(it)) && level.getBlockState(it).`is`(full)
    }

    private fun block(id: String) = BuiltInRegistries.BLOCK.getValue(Foundation.id(id))

    companion object {
        private val SHAPE: VoxelShape = Block.box(0.0, 0.0, 0.0, 16.0, 3.0, 16.0)

        /** Height of a pad's surface above its block position, where a docked rocket stands. */
        const val TOP = 3.0 / 16

        fun shape() = SHAPE

        /** The full pad at or around [pos], of whichever kind. */
        fun padAt(level: BlockGetter, pos: BlockPos): Pair<PadKind, BlockPos>? =
            entries.firstNotNullOfOrNull { kind -> kind.centerOf(level, pos)?.let { kind to it } }
    }
}

/** A single landing pad. A full square of them merges into a full pad as soon as the last one is placed. */
class LandingPadBlock(val kind: PadKind, properties: Properties) : Block(properties) {
    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) = PadKind.shape()

    /** No stacking, and no more than one square's width of pads in a row. */
    override fun getStateForPlacement(context: BlockPlaceContext): BlockState? {
        val level = context.level
        val pos = context.clickedPos
        if (level.getBlockState(pos.below()).`is`(this) && context.clickedFace == Direction.UP) return null
        val crowded = Direction.Plane.HORIZONTAL.any { side -> (1..kind.size).all { level.getBlockState(pos.relative(side, it)).`is`(this) } }
        return if (crowded) null else defaultBlockState()
    }

    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, old: BlockState, movedByPiston: Boolean) {
        if (level.isClientSide || old.`is`(this)) return
        val center = kind.area(pos).firstOrNull { center -> kind.area(center).all { level.hasChunkAt(it) && level.getBlockState(it).`is`(this) } } ?: return
        kind.area(center).filter { it != center }.forEach { level.setBlock(it, kind.partState(it.x - center.x, it.z - center.z), UPDATE_ALL) }
        level.setBlock(center, kind.full.defaultBlockState(), UPDATE_ALL)
    }
}

/**
 * The center of an assembled pad. It owns the filler parts around it: if any part goes missing the whole pad
 * breaks and drops its single pads, and breaking the center removes the parts.
 */
class LandingPadFullBlock(val kind: PadKind, properties: Properties) : BaseEntityBlock(properties) {
    override fun codec(): MapCodec<LandingPadFullBlock> = simpleCodec { LandingPadFullBlock(kind, it) }

    override fun getRenderShape(state: BlockState) = RenderShape.MODEL

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) = PadKind.shape()

    override fun getOcclusionShape(state: BlockState, level: BlockGetter, pos: BlockPos) = kind.fullOcclusion

    override fun newBlockEntity(pos: BlockPos, state: BlockState) = LandingPadBlockEntity(pos, state)

    override fun <T : BlockEntity> getTicker(level: Level, state: BlockState, type: BlockEntityType<T>): BlockEntityTicker<T>? =
        if (level.isClientSide) null else createTickerHelper(type, RocketFeature.landingPad.get(), LandingPadBlockEntity::tick)

    override fun onRemove(state: BlockState, level: Level, pos: BlockPos, newState: BlockState, movedByPiston: Boolean) {
        if (!state.`is`(newState.block)) {
            dockedRocket(level, pos)?.onPadDestroyed()
            kind.area(pos).filter { level.hasChunkAt(it) && kind.isPart(level.getBlockState(it)) }.forEach { level.removeBlock(it, false) }
        }
        super.onRemove(state, level, pos, newState, movedByPiston)
    }

    /** The rocket standing on this pad, if it is one this pad can hold. */
    fun dockedRocket(level: Level, pos: BlockPos): RocketEntity? =
        level.getEntitiesOfClass(RocketEntity::class.java, AABB(pos).expandTowards(0.0, 1.0, 0.0)) { !it.launched && it.tier.accepts(kind) }.firstOrNull()
}

class LandingPadBlockEntity(pos: BlockPos, state: BlockState) : BlockEntity(RocketFeature.landingPad.get(), pos, state), VehicleFuelDock {
    private val block get() = blockState.block as LandingPadFullBlock
    private val rocketBounds = AABB(pos).expandTowards(0.0, 1.0, 0.0)
    private val vehicleBounds = AABB(pos.x - 0.5, pos.y.toDouble(), pos.z - 0.5, pos.x + 0.5, pos.y + 1.0, pos.z + 0.5)
    private var rocket: RocketEntity? = null
    private var vehicle: GroundVehicle? = null

    private enum class Footprint { UNLOADED, BROKEN, INTACT }

    /** The docked rocket is looked up again only once the last one leaves, launches or is removed. */
    val dockedRocket: RocketEntity? get() {
        val world = level ?: return null
        rocket?.takeIf { it.isAlive && !it.launched && it.level() === world && it.boundingBox.intersects(rocketBounds) }?.let { return it }
        return block.dockedRocket(world, blockPos).also { rocket = it }
    }

    override fun accepts(vehicle: GroundVehicle) = block.kind == PadKind.ADVANCED && vehicle.kind == VehicleKind.MARS_ROVER

    override val dockedVehicle: GroundVehicle?
        get() {
            val world = level?.takeIf { !isRemoved && block.kind == PadKind.ADVANCED } ?: return null
            vehicle?.takeIf { it.isAlive && it.level() === world && it.boundingBox.intersects(vehicleBounds) }?.let { return it }
            return world.getEntitiesOfClass(GroundVehicle::class.java, vehicleBounds) { it.isAlive && accepts(it) }.lastOrNull().also { vehicle = it }
        }

    /** Whether every part around the center is loaded and in place, in one walk. */
    private fun footprint(world: Level): Footprint {
        val kind = block.kind
        var footprint = Footprint.INTACT
        for (pos in kind.area(blockPos)) {
            if (!world.hasChunkAt(pos)) return Footprint.UNLOADED
            if (pos != blockPos && !kind.isPart(world.getBlockState(pos))) footprint = Footprint.BROKEN
        }
        return footprint
    }

    /** Fuel loaders fill the rocket first, or the rover parked on an advanced pad. */
    val fuel: IFluidHandler? get() = if (block.kind == PadKind.ADVANCED) advancedFuel else dockedRocket?.fuelTank

    private val advancedFuel = object : IFluidHandler {
        private fun tank(): IFluidHandler? {
            val world = level ?: return null
            if (isRemoved || footprint(world) != Footprint.INTACT) return null
            return dockedRocket?.fuelTank ?: fuelTank
        }

        override fun getTanks() = tank()?.tanks ?: 0
        override fun getFluidInTank(tank: Int) = tank()?.getFluidInTank(tank) ?: FluidStack.EMPTY
        override fun getTankCapacity(tank: Int) = tank()?.getTankCapacity(tank) ?: 0
        override fun isFluidValid(tank: Int, stack: FluidStack) = tank()?.isFluidValid(tank, stack) ?: false
        override fun fill(resource: FluidStack, action: FluidAction) = tank()?.fill(resource, action) ?: 0
        override fun drain(resource: FluidStack, action: FluidAction) = tank()?.drain(resource, action) ?: FluidStack.EMPTY
        override fun drain(maxDrain: Int, action: FluidAction) = tank()?.drain(maxDrain, action) ?: FluidStack.EMPTY
    }

    companion object {
        fun tick(level: Level, pos: BlockPos, state: BlockState, pad: LandingPadBlockEntity) {
            if (pad.rocket?.isAlive == false) pad.rocket = null
            if (pad.vehicle?.isAlive == false) pad.vehicle = null
            if (pad.footprint(level) == Footprint.BROKEN) level.destroyBlock(pos, true)
        }
    }
}
