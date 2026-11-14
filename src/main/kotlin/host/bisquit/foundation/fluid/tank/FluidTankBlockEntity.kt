package host.bisquit.foundation.fluid.tank

import host.bisquit.foundation.fluid.SpaceFluidType
import host.bisquit.foundation.machine.renderUpdatePacket
import host.bisquit.foundation.fluid.pipe.FluidPipes
import net.minecraft.core.BlockPos
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction

class FluidTankBlockEntity(pos: BlockPos, state: BlockState) : BlockEntity(FluidPipes.TANK.get(), pos, state), IFluidHandler {
    var contents: FluidStack = FluidStack.EMPTY
        private set

    /** One stack of tanks, shared by its members until a tank joins or leaves it. */
    private class Column(val tanks: List<FluidTankBlockEntity>) {
        var valid = true
    }

    private var cachedColumn: Column? = null

    private fun column(): List<FluidTankBlockEntity> {
        cachedColumn?.takeIf { it.valid }?.let { return it.tanks }
        val world = level ?: return listOf(this)
        fun tank(pos: BlockPos) = if (world.hasChunkAt(pos)) world.getBlockEntity(pos) as? FluidTankBlockEntity else null
        var bottom = this
        while (true) bottom = tank(bottom.blockPos.below()) ?: break
        val tanks = mutableListOf<FluidTankBlockEntity>()
        var current: FluidTankBlockEntity? = bottom
        while (current != null) {
            tanks.add(current)
            current = tank(current.blockPos.above())
        }
        val column = Column(tanks)
        tanks.forEach {
            it.cachedColumn?.valid = false
            it.cachedColumn = column
        }
        return tanks
    }

    /** A tank was placed or removed above or below this one. */
    internal fun columnChanged() {
        cachedColumn?.valid = false
        cachedColumn = null
    }

    override fun onLoad() {
        super.onLoad()
        val world = level ?: return
        columnChanged()
        for (pos in listOf(blockPos.above(), blockPos.below())) {
            if (world.hasChunkAt(pos)) (world.getBlockEntity(pos) as? FluidTankBlockEntity)?.columnChanged()
        }
    }

    override fun setRemoved() {
        columnChanged()
        super.setRemoved()
    }

    private fun fluid(tanks: List<FluidTankBlockEntity>): FluidStack {
        val sample = tanks.first().contents
        if (sample.isEmpty) return FluidStack.EMPTY
        return sample.copyWithAmount(tanks.takeWhile { it.contents.isEmpty || FluidStack.isSameFluidSameComponents(it.contents,
            sample) }.sumOf { it.contents.amount })
    }

    private fun storeLocal(fluid: FluidStack) {
        if (FluidStack.matches(contents, fluid)) return
        val light = light(contents)
        contents = fluid
        setChanged()
        val world = level ?: return
        if (!world.isClientSide) {
            world.sendBlockUpdated(blockPos, blockState, blockState, 2)
            if (light(fluid) != light) world.lightEngine.checkBlock(blockPos)
        }
    }

    fun tick() {
        if (contents.isEmpty) return
        val world = level ?: return
        val below = blockPos.below()
        if (!world.hasChunkAt(below)) return
        val target = world.getBlockEntity(below) as? FluidTankBlockEntity ?: return
        if (!target.contents.isEmpty && !FluidStack.isSameFluidSameComponents(target.contents, contents)) return
        val moved = minOf(CAPACITY - target.contents.amount, contents.amount)
        if (moved > 0) {
            target.storeLocal(contents.copyWithAmount(target.contents.amount + moved))
            storeLocal(contents.copyWithAmount(contents.amount - moved))
        }
    }

    override fun getTanks() = 1
    override fun getTankCapacity(tank: Int): Int {
        if (tank != 0) return 0
        val tanks = column()
        val sample = tanks.first().contents
        return if (sample.isEmpty) CAPACITY else tanks.takeWhile { it.contents.isEmpty || FluidStack.isSameFluidSameComponents(it.contents,
            sample) }.size * CAPACITY
    }
    override fun getFluidInTank(tank: Int) = if (tank == 0) fluid(column()) else FluidStack.EMPTY
    override fun isFluidValid(tank: Int, stack: FluidStack) = tank == 0

    override fun fill(resource: FluidStack, action: FluidAction): Int {
        if (resource.isEmpty || isRemoved) return 0
        val tanks = column()
        if (!tanks.first().contents.isEmpty && !FluidStack.isSameFluidSameComponents(tanks.first().contents, resource)) return 0
        var remaining = resource.amount
        for (tank in tanks) {
            if (!tank.contents.isEmpty && !FluidStack.isSameFluidSameComponents(tank.contents, resource)) continue
            val accepted = minOf(remaining, CAPACITY - tank.contents.amount)
            if (action.execute() && accepted > 0) tank.storeLocal(resource.copyWithAmount(tank.contents.amount + accepted))
            remaining -= accepted
            if (remaining == 0) break
        }
        return resource.amount - remaining
    }

    override fun drain(resource: FluidStack, action: FluidAction): FluidStack {
        if (!FluidStack.isSameFluidSameComponents(getFluidInTank(0), resource)) return FluidStack.EMPTY
        return drain(resource.amount, action)
    }

    override fun drain(maxDrain: Int, action: FluidAction): FluidStack {
        if (maxDrain <= 0 || isRemoved) return FluidStack.EMPTY
        val bottom = column().first()
        val stored = bottom.contents
        val amount = minOf(maxDrain, stored.amount)
        if (action.execute() && amount > 0) {
            bottom.storeLocal(stored.copyWithAmount(stored.amount - amount))
        }
        return stored.copyWithAmount(amount)
    }

    override fun saveAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.saveAdditional(tag, registries)
        tag.put("Fluid", contents.saveOptional(registries))
    }

    override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.loadAdditional(tag, registries)
        contents = FluidStack.parseOptional(registries, tag.getCompound("Fluid"))
    }

    override fun getUpdateTag(registries: HolderLookup.Provider) = CompoundTag().apply { put("Fluid", contents.saveOptional(registries)) }
    override fun getUpdatePacket() = renderUpdatePacket()

    companion object {
        const val CAPACITY = 16000
        fun light(fluid: FluidStack) = if (fluid.isEmpty) 0 else fluid.fluidType.getLightLevel(fluid)
        fun gaseous(fluid: FluidStack) = !fluid.isEmpty && ((fluid.fluidType as? SpaceFluidType)?.gaseous ?: (fluid.fluidType.density < 0))
    }
}
