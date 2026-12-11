package host.bisquit.foundation.fluid.pipe

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.HolderGetter
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtOps
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.neoforged.neoforge.capabilities.BlockCapabilityCache
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.network.PacketDistributor
import net.neoforged.neoforge.transfer.ResourceHandler
import net.neoforged.neoforge.transfer.TransferPreconditions
import net.neoforged.neoforge.transfer.fluid.FluidResource
import net.neoforged.neoforge.transfer.transaction.TransactionContext
import kotlin.math.roundToInt

class FluidPipeBlockEntity(pos: BlockPos, state: BlockState) : BlockEntity(FluidPipes.PIPE.get(), pos, state) {
    internal var cachedNetwork: FluidNetwork? = null
    internal var lastNetworkTick = Long.MIN_VALUE
    internal var networkIndex = 0
    var ticks = 0
        private set
    private var saved: FluidStack = FluidStack.EMPTY

    /** This pipe's share of its network's fluid, which is what it saves. */
    val buffer: FluidStack get() = cachedNetwork?.takeIf { it.valid }?.shareOf(this) ?: saved
    var renderFluid: FluidStack = FluidStack.EMPTY
    var renderFraction = 0f
    private var sentFluid: FluidStack = FluidStack.EMPTY
    private var sentLevel = -1
    private val neighbors = arrayOfNulls<BlockCapabilityCache<ResourceHandler<FluidResource>, Direction?>>(Direction.entries.size)
    val color get() = blockState.getValue(FluidPipeBlock.COLOR)
    val pull get() = (blockState.block as FluidPipeBlock).pull
    val network get() = FluidNetwork.find(this)

    /** The whole network's buffer, which anything may fill and nothing may drain. */
    val handler = object : ResourceHandler<FluidResource> {
        override fun size() = 1
        override fun getResource(index: Int): FluidResource = if (index == 0 && !isRemoved) FluidResource.of(network.contents) else FluidResource.EMPTY
        override fun getAmountAsLong(index: Int) = if (index == 0 && !isRemoved) network.contents.amount.toLong() else 0L
        override fun getCapacityAsLong(index: Int, resource: FluidResource) = if (index == 0 && !isRemoved) network.capacity.toLong() else 0L
        override fun isValid(index: Int, resource: FluidResource) = index == 0

        override fun insert(index: Int, resource: FluidResource, amount: Int, transaction: TransactionContext): Int {
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount)
            return if (index != 0 || isRemoved) 0 else network.fill(resource, amount, transaction)
        }

        override fun extract(index: Int, resource: FluidResource, amount: Int, transaction: TransactionContext) = 0
    }

    fun connects(side: Direction): Boolean {
        val world = level ?: return false
        val pos = blockPos.relative(side)
        if (!world.hasChunkAt(pos)) return false
        val adjacent = world.getBlockEntity(pos)
        return if (adjacent is FluidPipeBlockEntity) color.connects(adjacent.color)
        else world.getCapability(Capabilities.Fluid.BLOCK, pos, side.opposite) != null
    }

    /** Sets the saved share and returns whether it changed. */
    internal fun store(fluid: FluidStack, mark: Boolean = true): Boolean {
        if (FluidStack.matches(saved, fluid)) return false
        saved = fluid
        if (mark) setChanged()
        return true
    }

    /** The handler on [side]; the network only asks for sides that held no pipe when it was built. */
    internal fun neighborFluid(side: Direction): ResourceHandler<FluidResource>? {
        val world = level as? ServerLevel ?: return null
        val cache = neighbors[side.ordinal] ?: BlockCapabilityCache.create(Capabilities.Fluid.BLOCK, world, blockPos.relative(side), side.opposite)
            .also { neighbors[side.ordinal] = it }
        return cache.capability
    }

    fun tick() {
        ticks++
        val world = level ?: return
        if (!world.isClientSide) network.tick(world)
    }

    /** Sends the fill to watching clients when the fluid or its fill in sixteenths changes. */
    internal fun sync(fluid: FluidStack, fraction: Float) {
        val world = level as? ServerLevel ?: return
        renderFraction = fraction.coerceIn(0f, 1f)
        val level = if (renderFraction <= 0f) 0 else (renderFraction * 16).roundToInt().coerceAtLeast(1)
        if (sentLevel == level && sentFluid.isEmpty == fluid.isEmpty && (fluid.isEmpty || FluidStack.isSameFluidSameComponents(sentFluid, fluid))) {
            return
        }
        val visual = fluid.copyWithAmount(1)
        sentFluid = visual
        sentLevel = level
        renderFluid = visual
        PacketDistributor.sendToPlayersTrackingChunk(world, ChunkPos.containing(blockPos),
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

    override fun preRemoveSideEffects(pos: BlockPos, state: BlockState) {
        network.remove(this)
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

    override fun saveAdditional(output: ValueOutput) {
        super.saveAdditional(output)
        output.store("Buffer", FluidStack.OPTIONAL_CODEC, buffer)
    }

    override fun loadAdditional(input: ValueInput) {
        super.loadAdditional(input)
        cachedNetwork?.invalidate()
        saved = input.read("Buffer", FluidStack.OPTIONAL_CODEC).orElse(FluidStack.EMPTY)
        renderFluid = input.read("RenderFluid", FluidStack.OPTIONAL_CODEC).orElse(FluidStack.EMPTY)
        renderFraction = input.getFloatOr("Fraction", 0f)
    }

    override fun getUpdateTag(registries: HolderGetter.Provider): CompoundTag {
        val stored = if (level?.isClientSide == false) network.contents else FluidStack.EMPTY
        val fluid = if (stored.isEmpty) renderFluid else stored
        val fraction = if (stored.isEmpty) renderFraction else stored.amount.toFloat() / network.capacity
        return super.getUpdateTag(registries).apply {
            store("RenderFluid", FluidStack.OPTIONAL_CODEC, registries.createSerializationContext(NbtOps.INSTANCE),
                fluid.copyWithAmount(if (fluid.isEmpty) 0 else 1))
            putFloat("Fraction", fraction.coerceIn(0f, 1f))
        }
    }
}
