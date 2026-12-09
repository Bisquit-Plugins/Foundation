package host.bisquit.foundation.beam

import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.energy.EnergyBuffer
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.machine.Face
import host.bisquit.foundation.machine.MachineBlockEntity
import host.bisquit.foundation.machine.MachineSlot
import host.bisquit.foundation.machine.holdsEnergy
import com.mojang.serialization.Codec
import net.minecraft.core.BlockPos
import net.minecraft.core.HolderLookup
import net.minecraft.core.UUIDUtil
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.minecraft.world.phys.AABB
import java.util.UUID

enum class TelepadStatus(val key: String) {
    VALID("receiving_active"), INVALID_ADDRESS("invalid_address"), NOT_FOUND("telepad_not_found"),
    TOO_FAR("telepad_too_far"), DISABLED("disabled"), TARGET_DISABLED("telepad_target_disabled"),
    NO_ENERGY("no_energy"), LOW_ENERGY("not_enough_energy"), TARGET_NO_ENERGY("target_no_energy"),
    OBSTRUCTED("obstructed"), TARGET_UNLOADED("telepad_not_found"),
    WRONG_DIM("telepad_wrong_dim"),
}

class Telepad(pos: BlockPos, state: BlockState) : MachineBlockEntity(BeamMachines.TELEPAD.get(), pos, state) {
    override val energy = EnergyBuffer(gj(16000), gj(if (AdminConfig.hardMode.get()) 115 else 50))
    override val energyInput = Face.FRONT
    override val energyUsage get() = energy.maxExtract
    override val batterySlot = 0
    override val inventory = slots(MachineSlot(::holdsEnergy, extract = true))
    override val menuType = BeamMachines.TELEPAD_MENU
    var address by saved(-1)
        private set
    var targetAddress by saved(-1)
        private set
    var addressValid by saved(false)
        private set
    var targetStatus by saved(TelepadStatus.NOT_FOUND.ordinal)
        private set
    var receivingStatus by saved(TelepadStatus.INVALID_ADDRESS.ordinal)
        private set
    var teleportTime by saved(0)
        private set
    var owner: UUID? = null
    private var registeredAddress = -1
    var hasTeleportEnergy = false
        private set

    fun canConfigure(player: Player) = owner == null || owner == player.uuid

    fun claimAddress(value: Int): Boolean {
        val level = level as? ServerLevel ?: return false
        val book = TelepadAddresses.of(level)
        if (value != address) book.remove(address, worldPosition, level.dimension().identifier())
        address = value
        addressValid = book.claim(value, worldPosition, !disabled, level.dimension().identifier())
        registeredAddress = if (addressValid) value else -1
        sync()
        return addressValid
    }

    fun selectDestination(value: Int) {
        targetAddress = value
        teleportTime = 0
        sync()
    }

    override fun preRemoveSideEffects(pos: BlockPos, state: BlockState) {
        super.preRemoveSideEffects(pos, state)
        (level as? ServerLevel)?.let { TelepadAddresses.of(it).remove(address, worldPosition, it.dimension().identifier()) }
    }

    override fun shouldUseEnergy() = !disabled

    private fun receiveStatus() = when {
        !addressValid -> TelepadStatus.INVALID_ADDRESS
        energy.stored == 0 -> TelepadStatus.NO_ENERGY
        energy.stored <= COST -> TelepadStatus.LOW_ENERGY
        disabled -> TelepadStatus.DISABLED
        else -> TelepadStatus.VALID
    }

    private fun destination(level: ServerLevel): Pair<TelepadStatus, Telepad?> {
        val entry = TelepadAddresses.of(level)[targetAddress] ?: return TelepadStatus.NOT_FOUND to null
        if (entry.dimension != level.dimension().identifier()) return TelepadStatus.WRONG_DIM to null
        if (worldPosition.distSqr(entry.pos) >= RANGE * RANGE) return TelepadStatus.TOO_FAR to null
        if (!entry.enabled) return TelepadStatus.TARGET_DISABLED to null
        if (!level.hasChunkAt(entry.pos)) return TelepadStatus.TARGET_UNLOADED to null
        val pad = level.getBlockEntity(entry.pos) as? Telepad
        if (pad == null || pad.address != targetAddress) {
            TelepadAddresses.of(level).remove(targetAddress, entry.pos, entry.dimension)
            return TelepadStatus.NOT_FOUND to null
        }
        if (pad.disabled) return TelepadStatus.TARGET_DISABLED to null
        return TelepadStatus.VALID to pad
    }

    override fun tick() {
        val level = level as? ServerLevel ?: return
        val book = TelepadAddresses.of(level)
        if (registeredAddress != address) book.remove(registeredAddress, worldPosition, level.dimension().identifier())
        addressValid = book.claim(address, worldPosition, !disabled, level.dimension().identifier())
        registeredAddress = if (addressValid) address else -1
        receivingStatus = receiveStatus().ordinal
        val (result, destination) = destination(level)
        targetStatus = if (!addressValid) TelepadStatus.INVALID_ADDRESS.ordinal else if (result == TelepadStatus.VALID) receivingStatus else result.ordinal
        val occupants = if (disabled || energy.stored < COST || result != TelepadStatus.VALID || destination == null) emptyList()
        else level.getEntitiesOfClass(LivingEntity::class.java, AABB(worldPosition).expandTowards(0.0, 1.0, 0.0)) { it.isAlive && !it.isSpectator }
        if (destination != null && occupants.isNotEmpty()) {
            teleportTime++
            if (teleportTime >= DELAY) {
                val target = destination.blockPos
                if (destination.addressValid && destination.energy.stored >= COST) {
                    occupants.forEach {
                        if (it is ServerPlayer) it.teleportTo(target.x.toDouble(), target.y.toDouble(), target.z.toDouble())
                        else it.teleportTo(target.x + 0.5, target.y + 0.08, target.z + 0.5)
                    }
                    energy.stored -= COST
                    destination.energy.stored -= COST
                    destination.sync()
                } else if (destination.energy.stored < COST) {
                    occupants.filterIsInstance<Player>().forEach { it.sendSystemMessage(beamText("target_no_energy")) }
                }
                teleportTime = 0
            }
        } else teleportTime = maxOf(0, teleportTime - 1)
        if (ticks % 3 == 0L) syncIfChanged()
    }

    fun status(sending: Boolean): Component {
        val status = TelepadStatus.entries[if (sending) targetStatus else receivingStatus]
        val key = if (sending && status == TelepadStatus.VALID) "sending_active" else status.key
        if (status == TelepadStatus.WRONG_DIM) return Component.translatableWithFallback("gui.foundation.beam.$key", "Target telepad is in another dimension")
        return if (status == TelepadStatus.TOO_FAR) Component.translatable("gui.foundation.beam.$key", RANGE) else beamText(key)
    }

    private fun sync() {
        setChanged()
        level?.sendBlockUpdated(worldPosition, blockState, blockState, Block.UPDATE_CLIENTS)
    }

    override fun saveAdditional(output: ValueOutput) {
        super.saveAdditional(output)
        output.storeNullable("Owner", UUIDUtil.CODEC, owner)
    }

    /** An `Owner` that is not a UUID, as menu packets send for no owner, clears it. */
    override fun loadAdditional(input: ValueInput) {
        super.loadAdditional(input)
        owner = input.read("Owner", UUIDUtil.CODEC).orElse(null)
    }

    override fun getUpdateTag(registries: HolderLookup.Provider) = CompoundTag().apply {
        putBoolean("addressValid", addressValid)
        putInt("targetStatus", targetStatus)
        putInt("teleportTime", teleportTime)
        putBoolean("HasTeleportEnergy", energy.stored >= COST)
    }
    override fun handleUpdateTag(input: ValueInput) {
        super.handleUpdateTag(input)
        input.read("HasTeleportEnergy", Codec.BOOL).ifPresent { hasTeleportEnergy = it }
    }
    override fun getUpdatePacket() = updatePacketIfChanged()

    companion object {
        const val DELAY = 150
        const val RANGE = 256
        val COST = gj(2500)
    }
}

fun beamText(key: String): Component = Component.translatable("gui.foundation.beam.$key")
