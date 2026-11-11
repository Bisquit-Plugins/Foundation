package host.bisquit.space.beam

import host.bisquit.space.energy.gj
import host.bisquit.space.energy.wire.WireBlock
import host.bisquit.space.machine.MachineBlockEntity
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.CollisionContext
import net.neoforged.neoforge.capabilities.Capabilities
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sin
import kotlin.math.cos

enum class ReceiverMode { UNDEFINED, RECEIVE, EXTRACT }

/** A directed beam link. Routes are checked before extraction, so broken links and cycles never consume power. */
class BeamNode(val receiver: Boolean, pos: BlockPos, state: BlockState) :
    MachineBlockEntity(if (receiver) BeamMachines.RECEIVER.get() else BeamMachines.REFLECTOR.get(), pos, state) {
    var target: BlockPos? = null
        private set
    var active by saved(false)
    var mode by saved(ReceiverMode.UNDEFINED.ordinal)
        private set
    private var lastFlow = Long.MIN_VALUE
    private var receiveTick = Long.MIN_VALUE
    private var received = 0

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

    fun attachedEnergy() = level?.takeIf { it.hasChunkAt(worldPosition.relative(attachment)) }
        ?.getCapability(Capabilities.EnergyStorage.BLOCK, worldPosition.relative(attachment), attachment.opposite)

    fun updateMode() {
        if (!receiver) return
        val storage = attachedEnergy()
        val next = when {
            storage?.canReceive() == true -> ReceiverMode.RECEIVE
            storage?.canExtract() == true -> ReceiverMode.EXTRACT
            else -> ReceiverMode.UNDEFINED
        }.ordinal
        if (mode != next) {
            mode = next
            sync()
        }
    }

    fun aimAt(pos: BlockPos): Boolean {
        val level = level ?: return false
        if (!level.hasChunkAt(pos)) return false
        val node = level.getBlockEntity(pos) as? BeamNode ?: return false
        updateMode()
        node.updateMode()
        if (!compatible(node) || !inRange(worldPosition, pos) || !clearLink(node)) return false
        target = pos.immutable()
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
                        if (compatible(node) && inRange(worldPosition, node.blockPos) && clearLink(node)) add(node)
                    }
                }
            }
        }.sortedWith(compareBy<BeamNode> { worldPosition.distSqr(it.blockPos) }.thenBy { it.blockPos.asLong() })
        val next = nodes.getOrNull((nodes.indexOfFirst { it.blockPos == target } + 1) % maxOf(nodes.size, 1))
        target = next?.blockPos?.immutable()
        sync()
    }

    private fun clearLink(other: BeamNode): Boolean {
        val level = level ?: return false
        val from = point
        val to = other.inputPoint
        return loadedBetween(level, worldPosition, other.blockPos) &&
            level.clip(object : ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()) {
                override fun getBlockShape(state: BlockState, getter: net.minecraft.world.level.BlockGetter, pos: BlockPos) =
                    if (pos == worldPosition || pos == other.blockPos) net.minecraft.world.phys.shapes.Shapes.empty()
                    else super.getBlockShape(state, getter, pos)
            }).type == HitResult.Type.MISS
    }

    private fun route(): List<BeamNode>? {
        val level = level ?: return null
        val path = mutableListOf(this)
        var node = this
        while (true) {
            val pos = node.target ?: return null
            if (!level.hasChunkAt(pos) || !inRange(node.blockPos, pos)) return null
            val next = level.getBlockEntity(pos) as? BeamNode ?: return null
            next.updateMode()
            if (next in path || !node.compatible(next) || !node.clearLink(next)) return null
            path += next
            if (next.receiver) return path.takeIf { next.mode == ReceiverMode.RECEIVE.ordinal }
            node = next
        }
    }

    override fun tick() {
        val level = level ?: return
        updateMode()
        if (target == null && (ticks == 1L || ticks % 20 == 0L)) cycleTarget()
        if (receiver && mode == ReceiverMode.EXTRACT.ordinal) {
            val source = attachedEnergy()
            val path = route()
            val destination = path?.last()?.attachedEnergy()
            if (source != null && destination != null) {
                val receiver = path.last()
                if (receiver.receiveTick != level.gameTime) {
                    receiver.receiveTick = level.gameTime
                    receiver.received = 0
                }
                val sourceMachine = level.getBlockEntity(worldPosition.relative(attachment)) as? MachineBlockEntity
                val rate = sourceMachine?.energy?.maxExtract ?: gj(1500)
                val offer = source.extractEnergy(minOf(rate, gj(1500 * 5) - receiver.received), true)
                val wanted = destination.receiveEnergy(offer, true)
                if (wanted > 0) {
                    val sent = destination.receiveEnergy(source.extractEnergy(wanted, false), false)
                    if (sent > 0) {
                        receiver.received += sent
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

    private fun flow(time: Long) {
        lastFlow = time
        if (!active) {
            active = true
            sync()
        }
    }

    private fun sync() {
        setChanged()
        level?.sendBlockUpdated(worldPosition, blockState, blockState, Block.UPDATE_CLIENTS)
    }

    override fun saveAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.saveAdditional(tag, registries)
        target?.let { tag.putLong("Target", it.asLong()) }
    }

    override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.loadAdditional(tag, registries)
        target = if (tag.contains("Target")) BlockPos.of(tag.getLong("Target")) else null
    }

    override fun getUpdateTag(registries: HolderLookup.Provider) = saveWithoutMetadata(registries)
    override fun getUpdatePacket() = ClientboundBlockEntityDataPacket.create(this)

    companion object {
        fun inRange(from: BlockPos, to: BlockPos) = from != to &&
            abs(from.x.toLong() - to.x) < 16 && abs(from.y.toLong() - to.y) < 16 && abs(from.z.toLong() - to.z) < 16

        fun canAttach(level: Level, pos: BlockPos, side: Direction): Boolean {
            val attached = pos.relative(side)
            if (!level.hasChunkAt(attached) || level.getBlockState(attached).block is WireBlock) return false
            val energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, attached, side.opposite)
            return energy != null && (energy.canReceive() || energy.canExtract())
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
