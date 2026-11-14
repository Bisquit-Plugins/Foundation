package host.bisquit.foundation.oxygen

import host.bisquit.foundation.energy.EnergyBuffer
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.machine.Face
import net.minecraft.core.BlockPos
import net.minecraft.core.HolderLookup
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.Vec3
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap
import net.minecraft.util.Mth
import net.minecraft.world.level.ChunkPos
import java.util.WeakHashMap

/**
 * Loaded distributors with a bubble, indexed by level and by every chunk their largest possible bubble reaches, so a
 * breathability query only tests the distributors around it.
 */
object OxygenBubbles {
    private class Bubbles {
        val members = hashSetOf<OxygenDistributor>()
        val chunks = Long2ObjectOpenHashMap<MutableSet<OxygenDistributor>>()
    }

    private val levels = WeakHashMap<Level, Bubbles>()

    fun add(distributor: OxygenDistributor) {
        val level = distributor.level?.takeUnless { it.isClientSide } ?: return
        val bubbles = levels.getOrPut(level, ::Bubbles)
        if (bubbles.members.add(distributor)) chunksOf(distributor).forEach { bubbles.chunks.computeIfAbsent(it) { hashSetOf() }.add(distributor) }
    }

    fun remove(distributor: OxygenDistributor) {
        val level = distributor.level?.takeUnless { it.isClientSide } ?: return
        val bubbles = levels[level] ?: return
        if (bubbles.members.remove(distributor)) chunksOf(distributor).forEach { chunk ->
            bubbles.chunks[chunk]?.let { if (it.remove(distributor) && it.isEmpty()) bubbles.chunks.remove(chunk) }
        }
    }

    fun contains(level: Level, pos: Vec3) = !level.isClientSide &&
        levels[level]?.chunks?.get(ChunkPos.asLong(Mth.floor(pos.x) shr 4, Mth.floor(pos.z) shr 4))?.any {
            !it.isRemoved && it.radius > 0 && it.blockPos.distToCenterSqr(pos) < it.radius * it.radius
        } == true

    fun clear(level: Level) { if (!level.isClientSide) levels.remove(level) }

    private fun chunksOf(distributor: OxygenDistributor): List<Long> {
        val reach = OxygenDistributor.MAX_RADIUS.toInt() + 1
        val pos = distributor.blockPos
        return ((pos.x - reach shr 4)..(pos.x + reach shr 4)).flatMap { x ->
            ((pos.z - reach shr 4)..(pos.z + reach shr 4)).map { z -> ChunkPos.asLong(x, z) }
        }
    }
}

class OxygenDistributor(pos: BlockPos, state: BlockState) : OxygenMachine(OxygenMachines.DISTRIBUTOR.get(), pos, state, 6000) {
    override val energy = EnergyBuffer(gj(16000), gj(10))
    override val energyInput = Face.LEFT
    override val energyUsage get() = energy.maxExtract
    override val batterySlot = 0
    override val inventory = slots(oxygenBatterySlot(), supplySlot())
    override val menuType = OxygenMachines.DISTRIBUTOR_MENU
    var radius by saved(0f)
    var bubbleVisible by saved(true)
    var active by saved(false)
    private var torchRadius = Float.NaN

    override fun shouldUseEnergy() = oxygen > 8

    override fun beforeTick() = supply(1, 20)

    override fun tick() {
        if (hasEnoughEnergyToRun) useOxygen(8)
        val running = hasEnoughEnergyToRun && energy.stored > 0 && oxygen > 8
        radius = (radius + if (running) .01f else -.1f).coerceIn(0f, MAX_RADIUS)
        active = running && radius >= 1f
        val world = level ?: return
        if (radius > 0) OxygenBubbles.add(this) else OxygenBubbles.remove(this)
        if (ticks % 3 == 0L) syncIfChanged()
        if (ticks % (if (active) 20 else 4) == 0L && radius != torchRadius) {
            torchRadius = radius
            OxygenTorches.bubble(this)
        }
    }

    override fun onLoad() {
        super.onLoad()
        if (radius > 0) OxygenBubbles.add(this)
    }

    override fun setRemoved() {
        OxygenBubbles.remove(this)
        OxygenTorches.bubble(this)
        super.setRemoved()
    }

    override fun onChunkUnloaded() {
        OxygenBubbles.remove(this)
        super.onChunkUnloaded()
    }

    override fun getUpdateTag(registries: HolderLookup.Provider) = super.getUpdateTag(registries).apply {
        putFloat("radius", radius)
        putBoolean("bubbleVisible", bubbleVisible)
    }
    override fun getUpdatePacket() = updatePacketIfChanged()

    companion object { const val MAX_RADIUS = 10f }
}
