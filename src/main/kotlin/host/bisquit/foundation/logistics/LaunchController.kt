package host.bisquit.foundation.logistics

import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.energy.EnergyBuffer
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.machine.Face
import host.bisquit.foundation.machine.MachineBlock
import host.bisquit.foundation.machine.MachineBlockEntity
import host.bisquit.foundation.machine.batterySlot
import host.bisquit.foundation.machine.gui
import host.bisquit.foundation.rocket.LandingPadFullBlock
import host.bisquit.foundation.rocket.RocketDestination
import net.minecraft.core.BlockPos
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.state.BlockState
import java.util.UUID

class LaunchControllerBlock(properties: Properties) : MachineBlock(properties, LogisticsMachines.CONTROLLER) {
    override fun setPlacedBy(level: Level, pos: BlockPos, state: BlockState, placer: LivingEntity?, stack: ItemStack) {
        super.setPlacedBy(level, pos, state, placer, stack)
        val controller = level.getBlockEntity(pos) as? LaunchController ?: return
        controller.owner = (placer as? Player)?.uuid
        controller.ownerName = (placer as? Player)?.gameProfile?.name.orEmpty()
        controller.setChanged()
        level.sendBlockUpdated(pos, state, state, UPDATE_ALL)
    }
    override fun onRemove(state: BlockState, level: Level, pos: BlockPos, newState: BlockState, moving: Boolean) {
        if (!state.`is`(newState.block)) (level.getBlockEntity(pos) as? LaunchController)?.removeController()
        super.onRemove(state, level, pos, newState, moving)
    }
}

/**
 * Owns one frequency, configures a rocket on an adjacent pad, and keeps its pad chunks ticking while switched on. The owner is known by
 * UUID; [ownerName] follows their current name, and is all the client copy and controllers saved before UUIDs know.
 */
class LaunchController(pos: BlockPos, state: BlockState) : MachineBlockEntity(LogisticsMachines.CONTROLLER.get(), pos, state) {
    override val inventory = slots(batterySlot())
    override val energy = EnergyBuffer(gj(16000), gj(6), gj(15))
    override val energyUsage get() = energy.maxExtract
    override val energyInput = Face.LEFT
    override val batterySlot = 0
    override val menuType = LogisticsMachines.CONTROLLER_MENU
    override val redstoneControl = false

    var frequency by saved(-1)
        private set
    var destinationFrequency by saved(-1)
    var frequencyValid by saved(false)
        private set
    var destinationValid by saved(false)
        private set
    var launchSelection by saved(0)
    var schedulingEnabled by saved(false)
    var padRemovalDisabled by saved(true)
    var hideDestination by saved(true)
    var controlEnabled by saved(false)
        private set

    private var forced = emptySet<ChunkPos>()
    private var ticketsFor: Pair<Boolean, BlockPos?>? = null
    private val pads = AdjacentPad(controller = true)
    var owner: UUID? = null
    var ownerName = ""
    private var directoryInputs: Triple<Int, Int, BlockPos?>? = null
    private var directoryChanges = -1
    private var destination: RocketDestination? = null

    fun canConfigure(player: Player) = owner?.equals(player.uuid) ?: (player.gameProfile.name == ownerName)

    override fun saveAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.saveAdditional(tag, registries)
        owner?.let { tag.putUUID("Owner", it) }
        tag.putString("OwnerName", ownerName)
    }

    override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.loadAdditional(tag, registries)
        if (tag.hasUUID("Owner")) owner = tag.getUUID("Owner")
        ownerName = tag.getString("OwnerName")
    }

    private fun followOwner(world: ServerLevel) {
        val players = world.server.playerList
        val id = owner
        val player = (if (id != null) players.getPlayer(id) else players.getPlayerByName(ownerName)) ?: return
        if (owner == player.uuid && ownerName == player.gameProfile.name) return
        owner = player.uuid
        ownerName = player.gameProfile.name
        setChanged()
    }

    internal fun restoreTickets(chunks: Iterable<Long>) {
        forced = chunks.map(::ChunkPos).toSet()
        ticketsFor = null
    }

    fun setFrequency(value: Int): Boolean {
        val world = level as? ServerLevel ?: return false
        val directory = ControllerDirectory.of(world)
        if (value != frequency) directory.remove(blockPos)
        frequency = value
        directory.claim(value, blockPos, pads.find(world, blockPos)?.blockPos)
        frequencyValid = ControllerDirectory.valid(world, value, blockPos)
        return frequencyValid
    }

    override fun shouldUseEnergy() = !disabled

    override fun tick() {
        val world = level as? ServerLevel ?: return
        val pad = pads.find(world, blockPos)
        val directory = ControllerDirectory.of(world)
        val padPos = pad?.blockPos ?: directory.address(frequency)?.takeIf { it.controller == blockPos }?.pad?.takeUnless(world::hasChunkAt)
        val inputs = Triple(frequency, destinationFrequency, padPos)
        if (inputs != directoryInputs || ControllerDirectory.changes != directoryChanges) {
            directory.claim(frequency, blockPos, padPos)
            frequencyValid = ControllerDirectory.valid(world, frequency, blockPos)
            destination = ControllerDirectory.destination(world, destinationFrequency, blockPos)
            destinationValid = destination != null
            directoryInputs = inputs
            directoryChanges = ControllerDirectory.changes
        }
        if (ticks % 20 == 0L) followOwner(world)
        val ready = !disabled && hasEnoughEnergyToRun && frequencyValid && destinationValid
        controlEnabled = ready && schedulingEnabled
        pad?.dockedRocket?.configureAutomation(if (ready) destination else null,
            if (controlEnabled) AutoLaunch.entries.getOrNull(launchSelection) else null, blockPos, padRemovalDisabled)
        val tickets = (AdminConfig.launchControllerChunkLoad.get() && !disabled) to pad?.blockPos
        if (tickets == ticketsFor) return
        ticketsFor = tickets
        updateTickets(world, if (!tickets.first) emptySet() else buildSet {
            add(ChunkPos(blockPos))
            pad?.let { dock ->
                val kind = (dock.blockState.block as LandingPadFullBlock).kind
                kind.area(dock.blockPos).forEach { add(ChunkPos(it)) }
            }
        })
    }

    private fun updateTickets(world: ServerLevel, chunks: Set<ChunkPos>) {
        (forced - chunks).forEach { LogisticsFeature.tickets.forceChunk(world, blockPos, it.x, it.z, false, true) }
        (chunks - forced).forEach { LogisticsFeature.tickets.forceChunk(world, blockPos, it.x, it.z, true, true) }
        forced = chunks
    }

    fun removeController() {
        val world = level as? ServerLevel ?: return
        adjacentPad(world, blockPos)?.dockedRocket?.configureAutomation(null, null, null, false)
        ControllerDirectory.of(world).remove(blockPos)
        updateTickets(world, emptySet())
    }

    fun statusText() = when {
        !frequencyValid || !destinationValid -> logisticsGui("invalid_freq")
        energy.stored == 0 -> logisticsGui("no_energy")
        disabled -> logisticsGui("disabled")
        else -> gui("status.active")
    }
}
