package host.bisquit.space.oxygen

import host.bisquit.space.energy.EnergyBuffer
import host.bisquit.space.energy.gj
import host.bisquit.space.machine.Face
import host.bisquit.space.machine.batterySlot
import net.minecraft.core.BlockPos
import net.minecraft.core.HolderLookup
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.Vec3
import java.util.WeakHashMap

/** Loaded distributors are indexed by level; breathability never scans the world's block entities. */
object OxygenBubbles {
    private val levels = WeakHashMap<Level, MutableSet<OxygenDistributor>>()

    fun add(distributor: OxygenDistributor) {
        distributor.level?.takeUnless { it.isClientSide }?.let { levels.getOrPut(it, ::linkedSetOf).add(distributor) }
    }

    fun remove(distributor: OxygenDistributor) {
        val level = distributor.level ?: return
        if (!level.isClientSide) levels[level]?.remove(distributor)
    }

    fun contains(level: Level, pos: Vec3) = !level.isClientSide && levels[level]?.any {
        !it.isRemoved && it.radius > 0 && it.blockPos.center.distanceToSqr(pos) < it.radius * it.radius
    } == true

    fun clear(level: Level) { if (!level.isClientSide) levels.remove(level) }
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

    override fun shouldUseEnergy() = oxygen > 8

    override fun beforeTick() = supply(1, 20)

    override fun tick() {
        if (hasEnoughEnergyToRun) useOxygen(8)
        val running = hasEnoughEnergyToRun && energy.stored > 0 && oxygen > 8
        radius = (radius + if (running) .01f else -.1f).coerceIn(0f, 10f)
        active = running && radius >= 1f
        val world = level ?: return
        if (radius > 0) OxygenBubbles.add(this) else OxygenBubbles.remove(this)
        if (ticks % 3 == 0L) world.sendBlockUpdated(blockPos, blockState, blockState, 2)
        if (ticks % (if (active) 20 else 4) == 0L) OxygenTorches.bubble(this)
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

    override fun getUpdateTag(registries: HolderLookup.Provider) = saveWithoutMetadata(registries)
    override fun getUpdatePacket() = ClientboundBlockEntityDataPacket.create(this)
}
