package host.bisquit.foundation.fluid.pipe

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.neoforge.capabilities.BlockCapabilityCache
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction
import net.neoforged.neoforge.network.PacketDistributor

class FluidPipeBlockEntity(pos: BlockPos, state: BlockState) : BlockEntity(FluidPipes.PIPE.get(), pos, state) {
    internal var cachedNetwork: FluidNetwork? = null
    internal var lastNetworkTick = Long.MIN_VALUE
    var ticks = 0
        private set
    var buffer: FluidStack = FluidStack.EMPTY
        private set
    var renderFluid: FluidStack = FluidStack.EMPTY
    var renderFraction = 0f
    private var sentFluid: FluidStack = FluidStack.EMPTY
    private var sentFraction = -1f
    private val neighbors = arrayOfNulls<BlockCapabilityCache<IFluidHandler, *>>(Direction.entries.size)
    val color get() = blockState.getValue(FluidPipeBlock.COLOR)
    val pull get() = (blockState.block as FluidPipeBlock).pull
    val network get() = FluidNetwork.find(this)

    val handler = object : IFluidHandler {
        override fun getTanks() = 1
        override fun getFluidInTank(tank: Int) = if (tank == 0 && !isRemoved) network.contents else FluidStack.EMPTY
        override fun getTankCapacity(tank: Int) = if (tank == 0 && !isRemoved) network.capacity else 0
        override fun isFluidValid(tank: Int, stack: FluidStack) = tank == 0
        override fun fill(resource: FluidStack, action: FluidAction) = if (isRemoved) 0 else network.fill(resource, action)
        override fun drain(resource: FluidStack, action: FluidAction) = FluidStack.EMPTY
        override fun drain(maxDrain: Int, action: FluidAction) = FluidStack.EMPTY
    }

    fun connects(side: Direction): Boolean {
        val world = level ?: return false
        val pos = blockPos.relative(side)
        if (!world.hasChunkAt(pos)) return false
        val adjacent = world.getBlockEntity(pos)
        return if (adjacent is FluidPipeBlockEntity) color.connects(adjacent.color)
        else world.getCapability(Capabilities.FluidHandler.BLOCK, pos, side.opposite) != null
    }

    internal fun store(fluid: FluidStack) {
        if (FluidStack.matches(buffer, fluid)) return
        buffer = fluid
        cachedNetwork?.contentsChanged()
        setChanged()
    }

    internal fun neighborFluid(side: Direction): IFluidHandler? {
        val world = level as? ServerLevel ?: return null
        val pos = blockPos.relative(side)
        if (!world.hasChunkAt(pos) || world.getBlockEntity(pos) is FluidPipeBlockEntity) return null
        val cache = neighbors[side.ordinal] ?: BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, world, pos, side.opposite)
            .also { neighbors[side.ordinal] = it }
        return cache.capability
    }

    fun tick() {
        ticks++
        val world = level ?: return
        if (!world.isClientSide) network.tick(world)
    }

    internal fun sync(fluid: FluidStack, fraction: Float) {
        val world = level as? ServerLevel ?: return
        val visual = fluid.copyWithAmount(if (fluid.isEmpty) 0 else 1)
        if (FluidStack.matches(sentFluid, visual) && sentFraction == fraction) return
        sentFluid = visual
        sentFraction = fraction
        renderFluid = visual
        renderFraction = fraction.coerceIn(0f, 1f)
        PacketDistributor.sendToPlayersTrackingChunk(world, ChunkPos(blockPos),
            FluidContentsPayload(blockPos, visual, renderFraction))
    }

    fun topologyChanged() {
        cachedNetwork?.invalidate()
        invalidateCapabilities()
    }

    override fun onLoad() {
        super.onLoad()
        topologyChanged()
        val world = level ?: return
        if (!world.isClientSide) {
            Direction.entries.forEach { side ->
                val pos = blockPos.relative(side)
                if (world.hasChunkAt(pos)) (world.getBlockEntity(pos) as? FluidPipeBlockEntity)?.topologyChanged()
            }
            world.scheduleTick(blockPos, blockState.block, 1)
        }
    }

    override fun setRemoved() {
        cachedNetwork?.invalidate()
        neighbors.fill(null)
        super.setRemoved()
    }

    override fun onChunkUnloaded() {
        cachedNetwork?.invalidate()
        super.onChunkUnloaded()
    }

    override fun saveAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.saveAdditional(tag, registries)
        tag.put("Buffer", buffer.saveOptional(registries))
    }

    override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.loadAdditional(tag, registries)
        buffer = FluidStack.parseOptional(registries, tag.getCompound("Buffer"))
        renderFluid = FluidStack.parseOptional(registries, tag.getCompound("RenderFluid"))
        renderFraction = tag.getFloat("Fraction")
        cachedNetwork?.invalidate()
    }

    override fun getUpdateTag(registries: HolderLookup.Provider): CompoundTag {
        val stored = if (level?.isClientSide == false) network.contents else FluidStack.EMPTY
        val fluid = if (stored.isEmpty) renderFluid else stored
        val fraction = if (stored.isEmpty) renderFraction else stored.amount.toFloat() / network.capacity
        return super.getUpdateTag(registries).apply {
            put("RenderFluid", fluid.copyWithAmount(if (fluid.isEmpty) 0 else 1).saveOptional(registries))
            putFloat("Fraction", fraction.coerceIn(0f, 1f))
        }
    }
}
