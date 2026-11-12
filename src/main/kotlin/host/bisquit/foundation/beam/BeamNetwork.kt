package host.bisquit.foundation.beam

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.machine.Face
import host.bisquit.foundation.machine.MachineMenu
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent

internal enum class BeamAction { ADDRESS, TARGET_ADDRESS, LIST_MODE, METEORS, TEAM, PLAYER, ENTITY, CLOSEST, LOW_HEALTH, HIGH_HEALTH, POWER_SIDE }

internal data class BeamActionPayload(val pos: BlockPos, val action: BeamAction, val value: String) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<BeamActionPayload>(Foundation.id("beam_action"))
        val CODEC = object : StreamCodec<RegistryFriendlyByteBuf, BeamActionPayload> {
            override fun decode(buffer: RegistryFriendlyByteBuf) = BeamActionPayload(buffer.readBlockPos(), buffer.readEnum(BeamAction::class.java),
                buffer.readUtf(256))
            override fun encode(buffer: RegistryFriendlyByteBuf, value: BeamActionPayload) {
                buffer.writeBlockPos(value.pos)
                buffer.writeEnum(value.action)
                buffer.writeUtf(value.value, 256)
            }
        }
    }
}

internal object BeamNetwork {
    fun register(event: RegisterPayloadHandlersEvent) {
        event.registrar("1").playToServer(BeamActionPayload.TYPE, BeamActionPayload.CODEC) { payload, context ->
            val player = context.player()
            if (!player.isAlive || player.isSpectator || payload.value.length > 256) return@playToServer
            val menu = player.containerMenu as? MachineMenu<*>
            val machine = menu?.machine
            if (machine != null && machine.blockPos == payload.pos && menu.stillValid(player)) {
                when (machine) {
                    is Telepad -> if (machine.canConfigure(player)) {
                        val value = payload.value.toIntOrNull()?.takeIf { it >= -1 && it <= 999999 }
                        if (value != null) when (payload.action) {
                            BeamAction.ADDRESS -> machine.claimAddress(value)
                            BeamAction.TARGET_ADDRESS -> machine.selectDestination(value)
                            else -> Unit
                        }
                    }
                    is LaserTurret -> if (machine.canConfigure(player)) {
                        when (payload.action) {
                            BeamAction.LIST_MODE -> machine.blacklistMode = !machine.blacklistMode
                            BeamAction.METEORS -> machine.targetMeteors = !machine.targetMeteors
                            BeamAction.TEAM -> machine.ignoreTeam = !machine.ignoreTeam
                            BeamAction.PLAYER -> {
                                val name = payload.value.trim()
                                if (name.isNotEmpty() && name.length <= 16 && name.all { it.isLetterOrDigit() || it == '_' }) {
                                    val previous = machine.players.firstOrNull { it.equals(name, true) }
                                    if (previous != null) machine.players.remove(previous)
                                    else if (machine.players.size < 256) machine.players.add(name)
                                }
                            }
                            BeamAction.ENTITY -> ResourceLocation.tryParse(payload.value)?.let {
                                if (it in machine.entities) machine.entities.remove(it)
                                else if (machine.entities.size < 256 && BuiltInRegistries.ENTITY_TYPE.containsKey(it)) machine.entities.add(it)
                            }
                            BeamAction.CLOSEST, BeamAction.LOW_HEALTH, BeamAction.HIGH_HEALTH -> {
                                val old = when (payload.action) {
                                    BeamAction.CLOSEST -> machine.priorityClosest
                                    BeamAction.LOW_HEALTH -> machine.priorityLowestHealth
                                    else -> machine.priorityHighestHealth
                                }
                                val next = old % 3 + 1
                                if (machine.priorityClosest == next) machine.priorityClosest = old
                                if (machine.priorityLowestHealth == next) machine.priorityLowestHealth = old
                                if (machine.priorityHighestHealth == next) machine.priorityHighestHealth = old
                                when (payload.action) {
                                    BeamAction.CLOSEST -> machine.priorityClosest = next
                                    BeamAction.LOW_HEALTH -> machine.priorityLowestHealth = next
                                    else -> machine.priorityHighestHealth = next
                                }
                            }
                            BeamAction.POWER_SIDE -> {
                                val sides = Face.entries.filter { it != Face.FRONT }
                                machine.inputSide = sides[(sides.indexOf(machine.energyInput) + 1) % sides.size].ordinal
                                machine.level?.invalidateCapabilities(machine.blockPos)
                            }
                            else -> Unit
                        }
                        machine.sync()
                    }
                }
            }
        }
    }
}
