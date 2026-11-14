package host.bisquit.foundation.vehicle

import net.minecraft.core.BlockPos
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.EntityBlock
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityTicker
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.IntegerProperty
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.shapes.CollisionContext
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction

class BuggyFuelingPad(properties: Properties) : Block(properties), EntityBlock {
    init { registerDefaultState(stateDefinition.any().setValue(PART, 0)) }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) { builder.add(PART) }
    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) = SHAPE
    override fun newBlockEntity(pos: BlockPos, state: BlockState) = BuggyFuelingPadEntity(pos, state)
    override fun <T : BlockEntity> getTicker(level: Level, state: BlockState, type: BlockEntityType<T>): BlockEntityTicker<T>? =
        if (level.isClientSide || type != VehicleFeature.pad.get()) null
        else BlockEntityTicker { _, _, _, entity -> (entity as? BuggyFuelingPadEntity)?.tick() }

    override fun onRemove(state: BlockState, level: Level, pos: BlockPos, newState: BlockState, movedByPiston: Boolean) {
        if (!level.isClientSide && state.block != newState.block && state.getValue(PART) != 0) {
            val center = center(pos, state.getValue(PART))
            if (level.hasChunkAt(center)) (level.getBlockEntity(center) as? BuggyFuelingPadEntity)?.undock()
            for (x in -1..1) for (z in -1..1) {
                val partPos = center.offset(x, 0, z)
                if (!level.hasChunkAt(partPos)) continue
                val part = level.getBlockState(partPos)
                if (partPos != pos && part.block === this && part.getValue(PART) == index(x, z)) {
                    level.setBlock(partPos, defaultBlockState(), UPDATE_CLIENTS)
                    level.destroyBlock(partPos, true)
                }
                level.invalidateCapabilities(partPos)
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston)
    }

    companion object {
        val PART = IntegerProperty.create("part", 0, 9)
        private val SHAPE = box(0.0, 0.0, 0.0, 16.0, 3.0, 16.0)
        fun index(x: Int, z: Int) = (x + 1) * 3 + z + 2
        fun center(pos: BlockPos, part: Int) = pos.offset(1 - (part - 1) / 3, 0, 1 - (part - 1) % 3)
    }
}

class BuggyFuelingPadEntity(pos: BlockPos, state: BlockState) : BlockEntity(VehicleFeature.pad.get(), pos, state), VehicleFuelDock {
    override var dockedVehicle: GroundVehicle? = null
        private set
    override fun accepts(vehicle: GroundVehicle) = vehicle.kind == VehicleKind.BUGGY

    private fun center(): BuggyFuelingPadEntity? {
        val world = level ?: return null
        if (isRemoved || blockState.getValue(BuggyFuelingPad.PART) == 0) return null
        val centerPos = BuggyFuelingPad.center(blockPos, blockState.getValue(BuggyFuelingPad.PART))
        if (!world.hasChunkAt(centerPos)) return null
        return (world.getBlockEntity(centerPos) as? BuggyFuelingPadEntity)?.takeIf { it.complete() }
    }

    fun complete(): Boolean {
        val world = level ?: return false
        if (isRemoved || blockState.getValue(BuggyFuelingPad.PART) != 5) return false
        return (-1..1).all { x -> (-1..1).all { z ->
            val pos = blockPos.offset(x, 0, z)
            world.hasChunkAt(pos) && world.getBlockState(pos).let {
                it.block === blockState.block && it.getValue(BuggyFuelingPad.PART) == BuggyFuelingPad.index(x, z)
            }
        } }
    }

    /** Cached handlers resolve the current center and vehicle on every call, including after a split. */
    val handler = object : IFluidHandler {
        private fun tank() = center()?.fuelTank
        override fun getTanks() = tank()?.tanks ?: 0
        override fun getFluidInTank(tank: Int) = tank()?.getFluidInTank(tank) ?: FluidStack.EMPTY
        override fun getTankCapacity(tank: Int) = tank()?.getTankCapacity(tank) ?: 0
        override fun isFluidValid(tank: Int, stack: FluidStack) = tank()?.isFluidValid(tank, stack) ?: false
        override fun fill(resource: FluidStack, action: FluidAction) = tank()?.fill(resource, action) ?: 0
        override fun drain(resource: FluidStack, action: FluidAction) = tank()?.drain(resource, action) ?: FluidStack.EMPTY
        override fun drain(maxDrain: Int, action: FluidAction) = tank()?.drain(maxDrain, action) ?: FluidStack.EMPTY
    }

    fun tick() {
        val world = level ?: return
        when (blockState.getValue(BuggyFuelingPad.PART)) {
            5 -> {
                val loaded = (-1..1).all { x -> (-1..1).all { z -> world.hasChunkAt(blockPos.offset(x, 0, z)) } }
                if (!loaded) {
                    if (dockedVehicle != null) undock()
                    return
                }
                if (!complete()) {
                    world.destroyBlock(blockPos, true)
                    return
                }
            }
            0 -> {
                val assembles = (-1..1).all { x -> (-1..1).all { z ->
                    val pos = blockPos.offset(x, 0, z)
                    world.hasChunkAt(pos) && world.getBlockState(pos).let {
                        it.block === blockState.block && it.getValue(BuggyFuelingPad.PART) == 0
                    }
                } }
                if (!assembles) return
                for (x in -1..1) for (z in -1..1) {
                    val pos = blockPos.offset(x, 0, z)
                    world.setBlock(pos, blockState.block.defaultBlockState().setValue(BuggyFuelingPad.PART, BuggyFuelingPad.index(x, z)), Block.UPDATE_CLIENTS)
                    world.invalidateCapabilities(pos)
                }
            }
            else -> return
        }
        val bounds = AABB(blockPos.x - 1.5, blockPos.y - 2.0, blockPos.z - 1.5, blockPos.x + 1.5, blockPos.y + 4.0, blockPos.z + 1.5)
        val vehicle = world.getEntitiesOfClass(GroundVehicle::class.java, bounds) { it.isAlive && accepts(it) }.lastOrNull()
        if (vehicle !== dockedVehicle) {
            dockedVehicle = vehicle
            invalidateParts()
        }
    }

    fun undock() {
        dockedVehicle = null
        invalidateParts()
    }

    private fun invalidateParts() {
        val world = level ?: return
        for (x in -1..1) for (z in -1..1) world.invalidateCapabilities(blockPos.offset(x, 0, z))
    }

    override fun setRemoved() {
        undock()
        super.setRemoved()
    }
}
