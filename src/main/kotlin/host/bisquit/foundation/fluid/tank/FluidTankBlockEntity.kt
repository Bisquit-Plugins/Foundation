package host.bisquit.foundation.fluid.tank

import host.bisquit.foundation.fluid.SpaceFluidType
import host.bisquit.foundation.fluid.pipe.FluidPipes
import host.bisquit.foundation.machine.renderUpdatePacket
import net.minecraft.core.BlockPos
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtOps
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.transfer.ResourceHandler
import net.neoforged.neoforge.transfer.TransferPreconditions
import net.neoforged.neoforge.transfer.fluid.FluidResource
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal
import net.neoforged.neoforge.transfer.transaction.TransactionContext

/**
 * A fluid tank. A stack of tanks is one handler of a single index: fluid poured in fills the lowest tanks first and is
 * drained from the bottom one, which the tanks above refill each tick.
 */
class FluidTankBlockEntity(pos: BlockPos, state: BlockState) : BlockEntity(FluidPipes.TANK.get(), pos, state), ResourceHandler<FluidResource> {
    var contents: FluidStack = FluidStack.EMPTY
        private set

    /** One stack of tanks, shared by its members until a tank joins or leaves it. */
    private class Column(val tanks: List<FluidTankBlockEntity>) {
        var valid = true
    }

    private var cachedColumn: Column? = null

    private val journal = object : SnapshotJournal<FluidStack>() {
        override fun createSnapshot() = contents
        override fun revertToSnapshot(snapshot: FluidStack) {
            contents = snapshot
        }

        override fun onRootCommit(originalState: FluidStack) = changed(originalState)
    }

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

    override fun preRemoveSideEffects(pos: BlockPos, state: BlockState) {
        val world = level ?: return
        if (contents.amount > 1000) TankSpills.add(world, pos, contents.fluid.defaultFluidState().createLegacyBlock())
    }

    private fun fluid(tanks: List<FluidTankBlockEntity>): FluidStack {
        val sample = tanks.first().contents
        if (sample.isEmpty) return FluidStack.EMPTY
        return sample.copyWithAmount(tanks.takeWhile { it.contents.isEmpty || FluidStack.isSameFluidSameComponents(it.contents,
            sample) }.sumOf { it.contents.amount })
    }

    /** Sets the contents outside a transaction, as the tick does. */
    private fun storeLocal(fluid: FluidStack) {
        if (FluidStack.matches(contents, fluid)) return
        val previous = contents
        contents = fluid
        changed(previous)
    }

    private fun store(fluid: FluidStack, transaction: TransactionContext) {
        journal.updateSnapshots(transaction)
        contents = fluid
    }

    private fun changed(previous: FluidStack) {
        if (FluidStack.matches(previous, contents)) return
        setChanged()
        val world = level ?: return
        if (!world.isClientSide) {
            world.sendBlockUpdated(blockPos, blockState, blockState, 2)
            if (light(contents) != light(previous)) world.lightEngine.checkBlock(blockPos)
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

    override fun size() = 1
    override fun getResource(index: Int): FluidResource = if (index == 0) FluidResource.of(fluid(column())) else FluidResource.EMPTY
    override fun getAmountAsLong(index: Int) = if (index == 0) fluid(column()).amount.toLong() else 0L
    override fun isValid(index: Int, resource: FluidResource) = index == 0

    override fun getCapacityAsLong(index: Int, resource: FluidResource): Long {
        if (index != 0) return 0L
        val tanks = column()
        val sample = tanks.first().contents
        return if (sample.isEmpty) CAPACITY.toLong() else tanks.takeWhile { it.contents.isEmpty || FluidStack.isSameFluidSameComponents(it.contents,
            sample) }.size * CAPACITY.toLong()
    }

    override fun insert(index: Int, resource: FluidResource, amount: Int, transaction: TransactionContext): Int {
        TransferPreconditions.checkNonEmptyNonNegative(resource, amount)
        if (index != 0 || isRemoved) return 0
        val tanks = column()
        if (!tanks.first().contents.isEmpty && !resource.matches(tanks.first().contents)) return 0
        var remaining = amount
        for (tank in tanks) {
            if (!tank.contents.isEmpty && !resource.matches(tank.contents)) continue
            val accepted = minOf(remaining, CAPACITY - tank.contents.amount)
            if (accepted > 0) tank.store(resource.toStack(tank.contents.amount + accepted), transaction)
            remaining -= accepted
            if (remaining == 0) break
        }
        return amount - remaining
    }

    override fun extract(index: Int, resource: FluidResource, amount: Int, transaction: TransactionContext): Int {
        TransferPreconditions.checkNonEmptyNonNegative(resource, amount)
        if (index != 0 || isRemoved) return 0
        val bottom = column().first()
        val stored = bottom.contents
        if (!resource.matches(stored)) return 0
        val drained = minOf(amount, stored.amount)
        if (drained > 0) bottom.store(stored.copyWithAmount(stored.amount - drained), transaction)
        return drained
    }

    override fun saveAdditional(output: ValueOutput) {
        super.saveAdditional(output)
        output.store("Fluid", FluidStack.OPTIONAL_CODEC, contents)
    }

    override fun loadAdditional(input: ValueInput) {
        super.loadAdditional(input)
        contents = input.read("Fluid", FluidStack.OPTIONAL_CODEC).orElse(FluidStack.EMPTY)
    }

    override fun getUpdateTag(registries: HolderLookup.Provider) = CompoundTag().apply {
        store("Fluid", FluidStack.OPTIONAL_CODEC, registries.createSerializationContext(NbtOps.INSTANCE), contents)
    }

    override fun getUpdatePacket() = renderUpdatePacket()

    companion object {
        const val CAPACITY = 16000
        fun light(fluid: FluidStack) = if (fluid.isEmpty) 0 else fluid.fluidType.getLightLevel(fluid)
        fun gaseous(fluid: FluidStack) = !fluid.isEmpty && ((fluid.fluidType as? SpaceFluidType)?.gaseous ?: (fluid.fluidType.density < 0))
    }
}
