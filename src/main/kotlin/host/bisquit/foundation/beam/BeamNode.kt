package host.bisquit.foundation.beam

import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.energy.wire.WireBlock
import host.bisquit.foundation.machine.MachineBlockEntity
import host.bisquit.foundation.machine.simulate
import host.bisquit.foundation.machine.transact
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.capabilities.BlockCapabilityCache
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.transfer.energy.EnergyHandler
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

enum class ReceiverMode { UNDEFINED, RECEIVE, EXTRACT }

/** Directed wireless links pass through reflectors, with a short buffer at each receiving endpoint. */
class BeamNode(val receiver: Boolean, pos: BlockPos, state: BlockState) :
    MachineBlockEntity(if (receiver) BeamMachines.RECEIVER.get() else BeamMachines.REFLECTOR.get(), pos, state) {
    var target: BlockPos? = null
        private set
    var active by saved(false)
    var mode by saved(ReceiverMode.UNDEFINED.ordinal)
        private set
    private var lastFlow = Long.MIN_VALUE
    private var buffered by saved(0)
    private var attached: BlockCapabilityCache<EnergyHandler, Direction?>? = null
    private var searchDelay = SEARCH_DELAY
    private var nextSearch = 0L
    private var searched = -1
    private var route: Set<BeamNode>? = null
    private var routed = -1

    val attachment: Direction get() = blockState.getValue(BeamNodeBlock.ATTACHED)
    val point: Vec3 get() = Vec3.atCenterOf(worldPosition).add(
        if (receiver) attachment.stepX * 0.1 else 0.0,
        if (receiver) attachment.stepY * 0.1 else 1.13228 / 2 - 0.5,
        if (receiver) attachment.stepZ * 0.1 else 0.0,
    )
    val inputPoint: Vec3 get() {
        if (receiver) return point
        val target = target?.takeIf { level?.hasChunkAt(it) == true }?.let { level?.getBlockEntity(it) as? BeamNode }
        val delta = target?.point?.subtract(point) ?: Vec3.ZERO
        val yaw = atan2(delta.x, delta.z)
        return point.add(-sin(yaw) * 0.15, 0.0, -cos(yaw) * 0.15)
    }

    fun attachedEnergy(): EnergyHandler? {
        val world = level ?: return null
        val pos = worldPosition.relative(attachment)
        if (world !is ServerLevel) return world.takeIf { it.hasChunkAt(pos) }
            ?.getCapability(Capabilities.Energy.BLOCK, pos, attachment.opposite)
        val cache = attached?.takeIf { it.pos() == pos }
            ?: BlockCapabilityCache.create(Capabilities.Energy.BLOCK, world, pos, attachment.opposite).also { attached = it }
        return cache.capability
    }

    /**
     * Receives when the attached storage takes power, extracts when it gives power. A storage that can do neither
     * right now, such as a full machine or an empty generator, keeps its mode.
     */
    fun updateMode() {
        if (!receiver) return
        val storage = attachedEnergy()
        val next = when {
            storage == null -> ReceiverMode.UNDEFINED.ordinal
            simulate { storage.insert(1, it) } > 0 -> ReceiverMode.RECEIVE.ordinal
            simulate { storage.extract(1, it) } > 0 -> ReceiverMode.EXTRACT.ordinal
            else -> mode
        }
        if (mode != next) {
            mode = next
            changed()
            nextSearch = 0
            searchDelay = SEARCH_DELAY
            sync()
        }
    }

    fun aimAt(pos: BlockPos): Boolean {
        val level = level ?: return false
        if (!level.hasChunkAt(pos)) return false
        val node = level.getBlockEntity(pos) as? BeamNode ?: return false
        updateMode()
        node.updateMode()
        if (!compatible(node) || !inRange(worldPosition, pos)) return false
        target = pos.immutable()
        changed()
        sync()
        return true
    }

    private fun compatible(other: BeamNode) = other !== this &&
        (!receiver || mode != ReceiverMode.UNDEFINED.ordinal) &&
        (!other.receiver || other.mode != ReceiverMode.UNDEFINED.ordinal) &&
        (!receiver || !other.receiver || mode != other.mode)

    fun cycleTarget() {
        val level = level as? ServerLevel ?: return
        updateMode()
        val nodes = buildList {
            for (x in (worldPosition.x - 15 shr 4)..(worldPosition.x + 15 shr 4)) {
                for (z in (worldPosition.z - 15 shr 4)..(worldPosition.z + 15 shr 4)) {
                    level.chunkSource.getChunkNow(x, z)?.blockEntities?.values?.filterIsInstance<BeamNode>()?.forEach { node ->
                        node.updateMode()
                        if (compatible(node) && inRange(worldPosition, node.blockPos)) add(node)
                    }
                }
            }
        }.sortedWith(compareBy<BeamNode> { worldPosition.distSqr(it.blockPos) }.thenBy { it.blockPos.asLong() })
        val next = nodes.getOrNull((nodes.indexOfFirst { it.blockPos == target } + 1) % maxOf(nodes.size, 1))?.blockPos?.immutable()
        if (next == target) return
        target = next
        changed()
        sync()
    }

    private fun route(): Set<BeamNode>? {
        if (routed == topology) return route
        route = findRoute()
        routed = topology
        return route
    }

    private fun findRoute(): Set<BeamNode>? {
        val level = level ?: return null
        val path = linkedSetOf(this)
        var node = this
        while (true) {
            val pos = node.target ?: return path.takeIf { !node.receiver }
            if (!level.hasChunkAt(pos) || !inRange(node.blockPos, pos)) return null
            val next = level.getBlockEntity(pos) as? BeamNode ?: return null
            next.updateMode()
            if (!node.compatible(next) || !path.add(next)) return null
            if (next.receiver) return path.takeIf { next.mode == ReceiverMode.RECEIVE.ordinal }
            node = next
        }
    }

    override fun tick() {
        val level = level ?: return
        updateMode()
        if (receiver && mode == ReceiverMode.RECEIVE.ordinal && buffered > 0) {
            val storage = attachedEnergy()
            if (storage != null) buffered -= transact { storage.insert(minOf(buffered, gj(1500 * 5)), it) }
        }
        if (target == null && ticks >= nextSearch && searched != topology) {
            cycleTarget()
            searched = topology
            nextSearch = ticks + searchDelay
            searchDelay = if (target == null) minOf(searchDelay * 2, MAX_SEARCH_DELAY) else SEARCH_DELAY
        }
        val source = if (receiver && mode == ReceiverMode.EXTRACT.ordinal) attachedEnergy() else null
        if (source != null) {
            val sourceMachine = level.getBlockEntity(worldPosition.relative(attachment)) as? MachineBlockEntity
            val offer = simulate { source.extract(sourceMachine?.energy?.maxExtract ?: gj(1500), it) }
            val path = if (offer > 0) route() else null
            if (path != null) {
                val destination = path.last()
                val wanted = destination.receiveBeam(offer, true)
                if (wanted > 0) {
                    val sent = destination.receiveBeam(transact { source.extract(wanted, it) }, false)
                    if (sent > 0) {
                        path.forEach { it.flow(level.gameTime) }
                    }
                }
            }
        }
        if (active && (lastFlow == Long.MIN_VALUE || level.gameTime - lastFlow > 3)) {
            active = false
            sync()
        }
    }

    private fun receiveBeam(amount: Int, simulate: Boolean): Int {
        val pos = worldPosition.relative(attachment)
        val attached = if (receiver && level?.hasChunkAt(pos) == true) level?.getBlockEntity(pos) as? MachineBlockEntity else null
        val capacity = if (receiver) attached?.energy?.space ?: gj(15000) else gj(10)
        val rate = if (receiver) attached?.energy?.maxReceive ?: gj(1500 * 2.5f) else gj(2.5f)
        val accepted = minOf(amount, capacity - buffered, rate).coerceAtLeast(0)
        if (!simulate) buffered += accepted
        return accepted
    }

    private fun flow(time: Long) {
        lastFlow = time
        if (!active) {
            active = true
            sync()
        }
    }

    override fun onLoad() {
        super.onLoad()
        changed()
    }

    override fun setRemoved() {
        changed()
        super.setRemoved()
    }

    private fun changed() { if (level?.isClientSide == false) topology++ }

    private fun sync() {
        setChanged()
        level?.sendBlockUpdated(worldPosition, blockState, blockState, Block.UPDATE_CLIENTS)
    }

    override fun saveAdditional(output: ValueOutput) {
        super.saveAdditional(output)
        target?.let { output.putLong("Target", it.asLong()) }
    }

    override fun loadAdditional(input: ValueInput) {
        super.loadAdditional(input)
        target = input.getLong("Target").map(BlockPos::of).orElse(null)
    }

    override fun getUpdateTag(registries: HolderLookup.Provider) = CompoundTag().apply {
        target?.let { putLong("Target", it.asLong()) }
        putBoolean("active", active)
        putInt("mode", mode)
    }
    override fun handleUpdateTag(input: ValueInput) {
        super.handleUpdateTag(input)
        target = input.getLong("Target").map(BlockPos::of).orElse(null)
    }
    override fun getUpdatePacket() = updatePacketIfChanged()

    companion object {
        /** Bumped on the server whenever any node appears, disappears, retargets or changes mode; cached routes and searches compare against it. */
        private var topology = 0
        private const val SEARCH_DELAY = 20
        private const val MAX_SEARCH_DELAY = 100

        fun inRange(from: BlockPos, to: BlockPos): Boolean {
            fun discovers(origin: BlockPos, target: BlockPos) =
                (target.x shr 4) in ((origin.x - 15) shr 4)..((origin.x + 15) shr 4) &&
                    (target.z shr 4) in ((origin.z - 15) shr 4)..((origin.z + 15) shr 4) &&
                    origin.x.toLong() - target.x < 16 && origin.y.toLong() - target.y < 16 && origin.z.toLong() - target.z < 16
            return from != to && (discovers(from, to) || discovers(to, from))
        }

        fun canAttach(level: Level, pos: BlockPos, side: Direction): Boolean {
            val attached = pos.relative(side)
            if (!level.hasChunkAt(attached) || level.getBlockState(attached).block is WireBlock) return false
            return level.getCapability(Capabilities.Energy.BLOCK, attached, side.opposite) != null
        }
    }
}

internal fun loadedBetween(level: Level, from: BlockPos, to: BlockPos): Boolean {
    for (x in (minOf(from.x, to.x) shr 4)..(maxOf(from.x, to.x) shr 4)) {
        for (z in (minOf(from.z, to.z) shr 4)..(maxOf(from.z, to.z) shr 4)) {
            if (!level.hasChunk(x, z)) return false
        }
    }
    return true
}
