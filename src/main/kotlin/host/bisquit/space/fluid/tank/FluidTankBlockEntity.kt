package host.bisquit.space.fluid.tank

import host.bisquit.space.fluid.SpaceFluidType
import host.bisquit.space.fluid.pipe.FluidPipes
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

    private fun column(): List<FluidTankBlockEntity> {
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
        return tanks
    }

    private fun fluid(tanks: List<FluidTankBlockEntity>): FluidStack {
        val sample = tanks.firstOrNull { !it.contents.isEmpty }?.contents ?: return FluidStack.EMPTY
        return sample.copyWithAmount(tanks.filter { FluidStack.isSameFluidSameComponents(it.contents, sample) }.sumOf { it.contents.amount })
    }

    private fun store(fluid: FluidStack, tanks: List<FluidTankBlockEntity>) {
        var left = fluid.amount
        val ordered = if (gaseous(fluid)) tanks.asReversed() else tanks
        ordered.forEach { tank ->
            val amount = left.coerceAtMost(CAPACITY)
            tank.storeLocal(fluid.copyWithAmount(amount))
            left -= amount
        }
    }

    private fun storeLocal(fluid: FluidStack) {
        if (FluidStack.matches(contents, fluid)) return
        contents = fluid
        setChanged()
        val world = level ?: return
        if (!world.isClientSide) {
            world.sendBlockUpdated(blockPos, blockState, blockState, 2)
            world.updateNeighbourForOutputSignal(blockPos, blockState.block)
        }
    }

    fun tick() {
        val tanks = column()
        if (tanks.first() !== this) return
        val fluid = fluid(tanks)
        if (tanks.any { !it.contents.isEmpty && !FluidStack.isSameFluidSameComponents(it.contents, fluid) }) {
            tanks.forEach { tank ->
                val target = if (gaseous(tank.contents)) tanks.getOrNull(tanks.indexOf(tank) + 1) else tanks.getOrNull(tanks.indexOf(tank) - 1)
                if (target != null && (target.contents.isEmpty || FluidStack.isSameFluidSameComponents(target.contents, tank.contents))) {
                    val moved = minOf(CAPACITY - target.contents.amount, tank.contents.amount)
                    if (moved > 0) {
                        target.storeLocal(tank.contents.copyWithAmount(target.contents.amount + moved))
                        tank.storeLocal(tank.contents.copyWithAmount(tank.contents.amount - moved))
                    }
                }
            }
        } else store(fluid, tanks)
    }

    override fun getTanks() = 1
    override fun getTankCapacity(tank: Int) = if (tank == 0) column().size * CAPACITY else 0
    override fun getFluidInTank(tank: Int) = if (tank == 0) fluid(column()) else FluidStack.EMPTY
    override fun isFluidValid(tank: Int, stack: FluidStack) = tank == 0

    override fun fill(resource: FluidStack, action: FluidAction): Int {
        if (resource.isEmpty || isRemoved) return 0
        val tanks = column()
        if (tanks.any { !it.contents.isEmpty && !FluidStack.isSameFluidSameComponents(it.contents, resource) }) return 0
        val amount = fluid(tanks).amount
        val accepted = minOf(resource.amount, tanks.size * CAPACITY - amount)
        if (action.execute() && accepted > 0) store(resource.copyWithAmount(amount + accepted), tanks)
        return accepted
    }

    override fun drain(resource: FluidStack, action: FluidAction): FluidStack {
        if (!FluidStack.isSameFluidSameComponents(getFluidInTank(0), resource)) return FluidStack.EMPTY
        return drain(resource.amount, action)
    }

    override fun drain(maxDrain: Int, action: FluidAction): FluidStack {
        if (maxDrain <= 0 || isRemoved) return FluidStack.EMPTY
        val tanks = column()
        val stored = fluid(tanks)
        val amount = minOf(maxDrain, stored.amount)
        if (action.execute() && amount > 0) {
            var left = amount
            val ordered = if (gaseous(stored)) tanks.asReversed() else tanks
            ordered.forEach { tank ->
                if (FluidStack.isSameFluidSameComponents(tank.contents, stored)) {
                    val used = minOf(left, tank.contents.amount)
                    tank.storeLocal(tank.contents.copyWithAmount(tank.contents.amount - used))
                    left -= used
                }
            }
            tick()
        }
        return stored.copyWithAmount(amount)
    }

    val comparatorSignal get() = if (contents.isEmpty) 0 else 1 + 14 * contents.amount / CAPACITY

    override fun saveAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.saveAdditional(tag, registries)
        tag.put("Fluid", contents.saveOptional(registries))
    }

    override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.loadAdditional(tag, registries)
        contents = FluidStack.parseOptional(registries, tag.getCompound("Fluid"))
    }

    override fun getUpdateTag(registries: HolderLookup.Provider) = saveWithoutMetadata(registries)
    override fun getUpdatePacket() = ClientboundBlockEntityDataPacket.create(this)

    companion object {
        const val CAPACITY = 16000
        fun gaseous(fluid: FluidStack) = !fluid.isEmpty && ((fluid.fluidType as? SpaceFluidType)?.gaseous ?: (fluid.fluidType.density < 0))
    }
}
