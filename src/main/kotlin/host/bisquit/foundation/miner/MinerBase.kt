package host.bisquit.foundation.miner

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.energy.EnergyBuffer
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.machine.Face
import host.bisquit.foundation.machine.MachineBlockEntity
import host.bisquit.foundation.machine.MachineSlot
import host.bisquit.foundation.machine.holdsEnergy
import host.bisquit.foundation.power.PowerPartBlockEntity
import host.bisquit.foundation.world.asteroids.AsteroidFieldGenerator
import host.bisquit.foundation.world.asteroids.AsteroidTerrain
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.block.state.BlockState
import java.util.UUID
import kotlin.math.floor

class MinerBase(pos: BlockPos, state: BlockState) : MachineBlockEntity(MinerMachines.BASE.get(), pos, state) {
    override val energy = EnergyBuffer(gj(16000), gj(if (AdminConfig.hardMode.get()) 20 else 12), gj(30))
    override val energyInput = Face.BACK
    override val energyUsage get() = energy.maxExtract
    override val batterySlot = 0
    override val inventory = slots(MachineSlot(::holdsEnergy, insert = null), *Array(72) { MachineSlot(insert = null, extract = true) })
    override val menuType = MinerMachines.MENU
    var linkedMinerId: UUID? = null
        private set
    val targetPoints = ArrayDeque<BlockPos>()
    var targetsInitialized = false
    var minerState by saved(-3)
    var minerDX by saved(0)
    var minerDY by saved(0)
    var minerDZ by saved(0)
    var minerCount by saved(0)
    val readyToLink get() = ticks >= 15

    private val partPositions by lazy { parts(worldPosition).map { it.pos } }
    private var ownedParts = emptyList<PowerPartBlockEntity>()

    /** The last complete set of parts stays valid until one of them is removed, replaced, unloaded or released. */
    val complete: Boolean get() {
        if (isRemoved) return false
        if (ownedParts.isNotEmpty() && ownedParts.all { !it.isRemoved && it.main == worldPosition }) return true
        val world = level ?: return false
        val found = partPositions.mapNotNull { pos ->
            (if (world.hasChunkAt(pos)) world.getBlockEntity(pos) as? PowerPartBlockEntity else null)?.takeIf { it.main == worldPosition }
        }
        ownedParts = if (found.size == partPositions.size) found else emptyList()
        return ownedParts.isNotEmpty()
    }

    fun linkedMiner() = linkedMinerId?.let { (level as? ServerLevel)?.getEntity(it) as? AstroMiner }

    fun link(miner: AstroMiner): Boolean {
        if (linkedMinerId == miner.uuid) return true
        if (linkedMinerId != null && linkedMinerId != miner.uuid) return false
        linkedMinerId = miner.uuid
        setChanged()
        level?.sendBlockUpdated(worldPosition, blockState, blockState, 2)
        return true
    }

    fun unlink(id: UUID) {
        if (linkedMinerId != id) return
        linkedMinerId = null
        setChanged()
        level?.sendBlockUpdated(worldPosition, blockState, blockState, 2)
    }

    override fun tick() {
        if (disabled) {
            disabled = false
            linkedMiner()?.recall()
        }
        val miner = linkedMiner()
        minerState = when {
            linkedMinerId == null -> -3
            miner == null -> -2
            else -> miner.displayState.id
        }
        if (miner != null) {
            minerDX = floor(miner.x).toInt() - worldPosition.x - 1
            minerDY = floor(miner.y).toInt() - worldPosition.y - 1
            minerDZ = floor(miner.z).toInt() - worldPosition.z - 1
            minerCount = miner.mineCount
        }
    }

    fun nextTarget(): BlockPos? {
        if (!targetsInitialized) findTargetPoints()
        return targetPoints.removeFirstOrNull().also { setChanged() }
    }

    /** Targets forward asteroids within 512 blocks, falling back to an underground shaft grid. */
    fun findTargetPoints() {
        val world = level as? ServerLevel ?: return
        targetsInitialized = true
        targetPoints.clear()
        val main = worldPosition
        val generator = world.chunkSource.generator as? AsteroidFieldGenerator
        if (generator != null && world.dimension().identifier() == Foundation.id("asteroids")) {
            val terrain = AsteroidTerrain(generator.field.value(), world.seed)
            val targets = sortedMapOf<Int, BlockPos>()
            for (cx in ((main.x - 512) shr 4)..((main.x + 512) shr 4)) for (cz in ((main.z - 512) shr 4)..((main.z + 512) shr 4)) {
                for (asteroid in terrain.centers(cx, cz)) {
                    val p = asteroid.position
                    if ((p.x - main.x) * facing.stepX + (p.z - main.z) * facing.stepZ < 16) continue
                    val distance = (main.x - p.x) * (main.x - p.x) + (main.z - p.z) * (main.z - p.z)
                    if (distance < 262144) targets[distance] = p.relative(facing.opposite, 12 / 2)
                }
            }
            targetPoints.addAll(targets.values.take(100))
            if (targetPoints.isNotEmpty()) { setChanged(); return }
        }
        val forward = main.relative(facing, world.random.nextInt(16) + 32)
        val minY = minOf(main.y * 2 - 90, main.y - 22).coerceAtLeast(5)
        val p = BlockPos(forward.x, minY + 5 + world.random.nextInt(4), forward.z)
        val lateral = if (facing.axis == Direction.Axis.Z) Direction.WEST else Direction.NORTH
        targetPoints += p
        targetPoints += p.relative(lateral, 13)
        targetPoints += p.relative(lateral, -13)
        if (p.y > 17) {
            targetPoints += p.relative(lateral, 7).below(11)
            targetPoints += p.relative(lateral, -7).below(11)
        } else {
            targetPoints += p.relative(lateral, 26)
            targetPoints += p.relative(lateral, -26)
        }
        targetPoints += p.relative(lateral, 7).above(11)
        targetPoints += p.relative(lateral, -7).above(11)
        if (p.y < main.y - 38) {
            targetPoints += p.relative(lateral, 13).above(22)
            targetPoints += p.above(22)
            targetPoints += p.relative(lateral, -13).above(22)
        }
        targetPoints.addAll(targetPoints.map { it.relative(facing, 24 + 6) })
        setChanged()
    }

    override fun saveAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.saveAdditional(tag, registries)
        linkedMinerId?.let { tag.putUUID("LinkedMiner", it) }
        tag.putBoolean("TargetsInitialized", targetsInitialized)
        tag.putLongArray("TargetPoints", targetPoints.map(BlockPos::asLong))
    }

    override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.loadAdditional(tag, registries)
        linkedMinerId = if (tag.hasUUID("LinkedMiner")) tag.getUUID("LinkedMiner") else null
        targetsInitialized = tag.getBoolean("TargetsInitialized")
        targetPoints.clear()
        targetPoints.addAll(tag.getLongArray("TargetPoints").map(BlockPos::of))
    }

}
