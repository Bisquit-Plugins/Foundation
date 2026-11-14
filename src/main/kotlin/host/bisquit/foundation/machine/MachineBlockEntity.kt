package host.bisquit.foundation.machine

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.block.FacingBlock
import host.bisquit.foundation.energy.EnergyBuffer
import host.bisquit.foundation.energy.TieredSource
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.energy.receive
import net.minecraft.ChatFormatting
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.Connection
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.MenuProvider
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.neoforge.capabilities.BlockCapabilityCache
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.energy.IEnergyStorage
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction
import net.neoforged.neoforge.items.IItemHandler
import kotlin.properties.PropertyDelegateProvider

/** A side of a machine relative to where it faces. */
enum class Face {
    FRONT, BACK, LEFT, RIGHT, TOP, BOTTOM;

    fun of(facing: Direction): Direction = when (this) {
        FRONT -> facing
        BACK -> facing.opposite
        LEFT -> facing.clockWise
        RIGHT -> facing.counterClockWise
        TOP -> Direction.UP
        BOTTOM -> Direction.DOWN
    }

    companion object {
        val HORIZONTAL_PAIRS = listOf(LEFT to RIGHT, BACK to RIGHT, BACK to LEFT,
            RIGHT to LEFT, RIGHT to BACK, LEFT to BACK)
    }
}

/**
 * Base for machine block entities. A machine overrides what it has ([inventory], [energy], power sides, [menuType]),
 * keeps its own state in `by saved(...)` properties, which are saved and synced to an open screen, and does its work
 * in [tick], which runs on the server after the shared energy handling:
 *
 * - a consumer sets [energyUsage]; while [shouldUseEnergy] and powered it draws that much per tick and
 *   [hasEnoughEnergyToRun] is true. A redstone signal turns it off unless [redstoneControl] is false.
 *   The battery in [batterySlot] tops it up.
 * - a source sets [energyOutput]; whatever it holds is pushed out of that side each tick, up to `energy.maxExtract`.
 * - a fluid machine sets `override val fluidTank = tank(capacity) { accepts(it) }`, [fluidInputs] and [fluidOutputs].
 *   The tank is saved and synced to menus. [fluidOutputRate] optionally pushes fluid into adjacent handlers each tick.
 *   Machines with several tanks override [fluidPorts], listing each [MachineFluidPort] in a stable order.
 */
abstract class MachineBlockEntity(type: BlockEntityType<*>, pos: BlockPos, state: BlockState) : BlockEntity(type, pos, state), MenuProvider {
    open val inventory: MachineInventory? = null
    open val energy: EnergyBuffer? = null
    open val energyInput: Face? = null
    open val energyOutput: Face? = null
    open val energyUsage: Int get() = 0
    open val batterySlot: Int? = null
    open val tier: Int = 1
    open val redstoneControl: Boolean = true
    open val disableDelay: Int = 10
    open val menuType: MachineMenuType<*>? = null
    open val fluidTank: MachineTank? = null
    open val fluidInputs: Set<Face> = emptySet()
    open val fluidOutputs: Set<Face> = emptySet()
    open val fluidOutputRate: Int = 0
    open val fluidPorts: List<MachineFluidPort>
        get() {
            val tank = fluidTank ?: return emptyList()
            val inputs = fluidInputs
            val outputs = fluidOutputs
            val port = defaultPort.firstOrNull()
            if (port == null || port.tank !== tank || port.inputs != inputs || port.outputs != outputs || port.outputRate != fluidOutputRate) {
                defaultPort = listOf(MachineFluidPort(tank, inputs, outputs, fluidOutputRate))
            }
            return defaultPort
        }
    private var defaultPort = emptyList<MachineFluidPort>()

    internal val fields = mutableListOf<MachineField<*>>()
    var disabled by saved(false)
    private var configuredPowerInput by saved(-1)
    private var configuredPowerOutput by saved(-1)
    val powerInputFace get() = Face.entries.getOrNull(configuredPowerInput) ?: energyInput
    val powerOutputFace get() = Face.entries.getOrNull(configuredPowerOutput) ?: energyOutput
    var hasEnoughEnergyToRun = false
        private set
    protected var ticks = 0L
        private set
    private var disableCooldown = 0
    private var lastEnergy = 0
    private var dirty = false
    private var ticking = false

    /** Counts [setChanged] calls, so open menus can tell when configuration may have changed. */
    internal var revision = 0
        private set
    private var output: BlockCapabilityCache<IEnergyStorage, *>? = null
    private val fluidReceivers = arrayOfNulls<BlockCapabilityCache<IFluidHandler, *>>(Direction.entries.size)

    val facing: Direction get() = blockState.getValue(FacingBlock.FACING)
    val redstoneOff get() = redstoneControl && level?.hasNeighborSignal(worldPosition) == true

    protected fun saved(initial: Int) = field(MachineField.IntField(initial))
    protected fun saved(initial: Float) = field(MachineField.FloatField(initial))
    protected fun saved(initial: Boolean) = field(MachineField.BooleanField(initial))

    private fun <F : MachineField<*>> field(field: F) = PropertyDelegateProvider<MachineBlockEntity, F> { _, property ->
        field.also {
            it.name = property.name
            it.changed = ::setChanged
            fields += it
        }
    }

    /**
     * Coalesced on the server: the chunk is marked at once when this happens outside the machine's own tick, and the
     * neighbor notification of [BlockEntity.setChanged] runs once at the end of the next tick.
     */
    override fun setChanged() {
        revision++
        val world = level
        if (world == null || world.isClientSide) return super.setChanged()
        if (!ticking) world.blockEntityChanged(worldPosition)
        dirty = true
    }

    override fun setLevel(level: Level) {
        super.setLevel(level)
        energy?.changed = ::setChanged
    }

    override fun setRemoved() {
        output = null
        fluidReceivers.fill(null)
        super.setRemoved()
    }

    /** The inventory to assign to [inventory]; [inventoryChanged] hears about every change. */
    protected fun slots(vararg slots: MachineSlot) = MachineInventory(slots.toList()) { slot ->
        setChanged()
        inventoryChanged(slot)
    }

    protected open fun inventoryChanged(slot: Int) {}

    open fun insertionOrder(stack: ItemStack) = inventory?.indices.orEmpty()

    /** One saved fluid tank. [fluidInputs] and [fluidOutputs] expose it relative to [facing]. */
    protected fun tank(capacity: Int, accepts: (FluidStack) -> Boolean = { true }) =
        MachineTank(capacity, accepts, ::setChanged)

    fun fluidsFor(side: Direction?): IFluidHandler? {
        val views = fluidPorts.mapNotNull { port ->
            if (side == null) port.tank else {
                val input = port.inputs.any { it.of(facing) == side }
                val output = port.outputs.any { it.of(facing) == side }
                if (input || output) port.tank.view(input, output) else null
            }
        }
        return when (views.size) {
            0 -> null
            1 -> views.single()
            else -> MachineFluidHandler(views)
        }
    }

    protected open fun shouldUseEnergy() = false

    protected open fun tick() {}
    protected open fun beforeTick() {}

    /** Retains the original visual update interval and only queues a block update when viewers would see a change. */
    internal fun syncIfChanged(): Boolean {
        val world = level as? ServerLevel ?: return false
        if (world.chunkSource.chunkMap.getPlayers(ChunkPos(worldPosition), false).isEmpty()) {
            lastRenderTags.remove(this)
            return false
        }
        val tag = getUpdateTag(world.registryAccess())
        if (tag.isEmpty || lastRenderTags[this] == tag) return false
        world.sendBlockUpdated(worldPosition, blockState, blockState, 2)
        return true
    }

    internal fun updatePacketIfChanged() = renderUpdatePacket()

    internal fun serverTick() {
        ticking = true
        ticks++
        beforeTick()
        if (disableCooldown > 0) disableCooldown--
        energy?.let { buffer ->
            buffer.startTick()
            if (energyUsage > 0) useEnergy(buffer)
        }
        tick()
        if (energyOutput != null) pushEnergy()
        pushFluid()
        energy?.let { if (it.stored != lastEnergy) dirty = true; lastEnergy = it.stored }
        ticking = false
        if (dirty) {
            dirty = false
            super.setChanged()
        }
    }

    private fun useEnergy(buffer: EnergyBuffer) {
        batterySlot?.let { if (buffer.space > 0) discharge(it) }
        hasEnoughEnergyToRun = buffer.stored > energyUsage && !redstoneOff
        if (hasEnoughEnergyToRun && shouldUseEnergy()) buffer.stored -= energyUsage
        else if (ticks % 10 == 0L) buffer.stored -= SLOW_DISCHARGE
    }

    private fun pushEnergy() {
        val buffer = energy ?: return
        val level = level as? ServerLevel ?: return
        val side = powerOutputFace?.of(facing) ?: return
        val target = worldPosition.relative(side)
        val cache = output?.takeIf { it.pos() == target }
            ?: BlockCapabilityCache.create(Capabilities.EnergyStorage.BLOCK, level, target, side.opposite).also { output = it }
        val receiver = cache.capability ?: return
        val offer = buffer.extractEnergy(buffer.maxExtract, true)
        if (offer > 0) buffer.extractEnergy(receiver.receive(offer, tier), false)
    }

    private fun pushFluid() {
        val world = level as? ServerLevel ?: return
        for (port in fluidPorts) {
            val tank = port.tank
            if (port.outputRate <= 0 || tank.isEmpty) continue
            for (face in port.outputs) {
                val side = face.of(facing)
                val pos = worldPosition.relative(side)
                if (!world.hasChunkAt(pos)) continue
                val cache = fluidReceivers[side.ordinal] ?: BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, world, pos, side.opposite)
                    .also { fluidReceivers[side.ordinal] = it }
                val receiver = cache.capability ?: continue
                val offer = tank.drain(port.outputRate, FluidAction.SIMULATE)
                val accepted = receiver.fill(offer, FluidAction.EXECUTE)
                tank.drain(accepted, FluidAction.EXECUTE)
            }
        }
    }

    /** Moves energy from the item in [slot] into this machine. */
    protected fun discharge(slot: Int) {
        val buffer = energy ?: return
        val item = inventory?.get(slot)?.getCapability(Capabilities.EnergyStorage.ITEM) ?: return
        val received = buffer.receiveTiered(item.extractEnergy(buffer.receiveEnergy(buffer.maxReceive, true), false), false,
            (item as? TieredSource)?.energyTier ?: 1)
        if (received > 0) setChanged()
    }

    /** Moves up to [rate] FE from this machine into the item in [slot]. */
    protected fun charge(slot: Int, rate: Int) {
        val buffer = energy ?: return
        val item = inventory?.get(slot)?.getCapability(Capabilities.EnergyStorage.ITEM) ?: return
        val charged = item.receiveEnergy(minOf(rate, buffer.stored), false)
        buffer.stored -= charged
        if (charged > 0) setChanged()
    }

    open fun toggleDisabled() {
        if (disableCooldown > 0) return
        disabled = !disabled
        disableCooldown = disableDelay
    }

    /** Cycles the three horizontal faces in the same order as the wrench's side configuration. */
    open fun cyclePowerSides() {
        fun Face.next() = when (this) { Face.LEFT -> Face.BACK; Face.BACK -> Face.RIGHT; Face.RIGHT -> Face.LEFT; Face.TOP -> Face.BOTTOM; else -> Face.TOP }
        fun Face.prior() = when (this) { Face.LEFT -> Face.RIGHT; Face.BACK -> Face.LEFT; Face.RIGHT -> Face.BACK; Face.TOP -> Face.BOTTOM; else -> Face.TOP }
        val input = powerInputFace
        val output = powerOutputFace
        when {
            input != null && output != null -> {
                if (output != input.next()) configuredPowerInput = input.next().ordinal
                configuredPowerOutput = input.prior().ordinal
            }
            input != null -> configuredPowerInput = input.next().ordinal
            output != null -> configuredPowerOutput = output.next().ordinal
            else -> return
        }
        setChanged()
        level?.invalidateCapabilities(worldPosition)
        level?.sendBlockUpdated(worldPosition, blockState, blockState, 2)
    }

    /** The FE capability on [side]: the input or output view on the power sides, the whole buffer with no side. */
    fun energyFor(side: Direction?): IEnergyStorage? {
        val buffer = energy ?: return null
        return when (side) {
            null -> buffer
            powerInputFace?.of(facing) -> buffer.input
            powerOutputFace?.of(facing) -> buffer.output
            else -> null
        }
    }

    protected open fun automationSlots(side: Direction?) = inventory?.indices.orEmpty()

    open fun isSlotLocked(slot: Int) = false

    open fun insertionLimit(slot: Int, stack: ItemStack) = stack.count

    open fun dropInventory(level: Level, pos: BlockPos) {
        inventory?.dropAll(level, pos)
    }

    fun itemsFor(side: Direction?): IItemHandler? =
        inventory?.takeIf { it.automatable }?.automation { automationSlots(side) }

    /**
     * The status line of electric machines: off under redstone, no power, [missingInput], ready while disabled,
     * low power, then [active]. Works on the client from synced values.
     */
    fun status(active: Component?, missingInput: Component? = null, short: Boolean = false): Component {
        val stored = energy?.stored ?: 0
        val missingPower = if (short) "status.missing_power_short" else "status.missing_power"
        return when {
            redstoneOff -> gui("status.off").withStyle(ChatFormatting.DARK_RED)
            stored == 0 -> gui(missingPower).withStyle(ChatFormatting.DARK_RED)
            missingInput != null -> missingInput
            disabled -> gui("status.ready").withStyle(ChatFormatting.GOLD)
            stored < energyUsage -> gui(missingPower).withStyle(ChatFormatting.GOLD)
            else -> active ?: gui("status.unknown").withStyle(ChatFormatting.RED)
        }
    }

    override fun getDisplayName(): Component = blockState.block.name

    override fun getUpdateTag(registries: HolderLookup.Provider) = CompoundTag()
    override fun getUpdatePacket(): ClientboundBlockEntityDataPacket? = updatePacketIfChanged()

    /**
     * World and menu configuration packets are partial. One holding only saved fields and energy is applied directly;
     * anything else is merged over the current state so slots already synchronized by an open menu are kept.
     */
    override fun handleUpdateTag(tag: CompoundTag, registries: HolderLookup.Provider) {
        if (tag.allKeys.all { key -> key == "Energy" || fields.any { it.name == key } }) {
            fields.forEach { it.load(tag) }
            energy?.let { if (tag.contains("Energy")) it.stored = tag.getInt("Energy") }
        } else loadWithComponents(saveWithoutMetadata(registries).merge(tag), registries)
    }

    override fun onDataPacket(connection: Connection, packet: ClientboundBlockEntityDataPacket, registries: HolderLookup.Provider) =
        handleUpdateTag(packet.tag, registries)

    override fun createMenu(id: Int, playerInventory: Inventory, player: Player): AbstractContainerMenu? {
        val type = menuType ?: return null
        if (player is ServerPlayer) {
            val tag = menuConfigurationTag().apply {
                fields.forEach { it.save(this) }
                energy?.let { putInt("Energy", it.stored) }
            }
            player.connection.send(ClientboundBlockEntityDataPacket.create(this) { _, _ -> tag })
        }
        return type.open(id, playerInventory, this)
    }

    override fun saveAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.saveAdditional(tag, registries)
        tag.putLong("Ticks", ticks)
        inventory?.let { tag.put("Items", it.serializeNBT(registries)) }
        energy?.let { tag.putInt("Energy", it.stored); tag.putInt("EnergyTier", it.poweredByTier) }
        fluidPorts.forEachIndexed { index, port -> tag.put(if (index == 0) "Tank" else "Tank$index", port.tank.writeToNBT(registries, CompoundTag())) }
        fields.forEach { it.save(tag) }
    }

    override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.loadAdditional(tag, registries)
        ticks = tag.getLong("Ticks")
        inventory?.deserializeNBT(registries, tag.getCompound("Items"))
        fluidPorts.forEachIndexed { index, port -> port.tank.readFromNBT(registries, tag.getCompound(if (index == 0) "Tank" else "Tank$index")) }
        energy?.let {
            it.stored = tag.getInt("Energy")
            it.poweredByTier = if (tag.contains("EnergyTier")) tag.getInt("EnergyTier").coerceIn(1, 6) else 1
            lastEnergy = it.stored
        }
        fields.forEach { it.load(tag) }
    }

    companion object {
        private val SLOW_DISCHARGE = gj(5)
    }
}

fun gui(key: String, vararg args: Any): MutableComponent = Component.translatable("gui.${Foundation.ID}.$key", *args)

private val lastRenderTags = java.util.WeakHashMap<BlockEntity, CompoundTag>()

/** Compare at broadcast time, after networks and other block entities have finished their tick. */
internal fun BlockEntity.renderUpdatePacket(): ClientboundBlockEntityDataPacket? {
    val world = level ?: return null
    val tag = getUpdateTag(world.registryAccess())
    if (tag.isEmpty || lastRenderTags[this] == tag) return null
    lastRenderTags[this] = tag.copy()
    return ClientboundBlockEntityDataPacket.create(this) { _, _ -> tag }
}
