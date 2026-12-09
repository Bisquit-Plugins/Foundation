package host.bisquit.foundation.oxygen

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.machine.MachineMenu
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent

enum class OxygenOption { BUBBLE, AREA, REDSTONE, DISTANCE, RANGE, NAME_MATCH, INVERT, PLAYER_NAME }

data class OxygenControl(val menu: Int, val option: OxygenOption, val value: Int = 0, val text: String = "") : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<OxygenControl>(Foundation.id("oxygen_control"))
        val CODEC = object : StreamCodec<RegistryFriendlyByteBuf, OxygenControl> {
            override fun encode(buffer: RegistryFriendlyByteBuf, value: OxygenControl) {
                buffer.writeVarInt(value.menu)
                buffer.writeEnum(value.option)
                buffer.writeVarInt(value.value)
                buffer.writeUtf(value.text, 16)
            }

            override fun decode(buffer: RegistryFriendlyByteBuf) = OxygenControl(buffer.readVarInt(), buffer.readEnum(OxygenOption::class.java),
                buffer.readVarInt(), buffer.readUtf(16))
        }

        fun register(event: RegisterPayloadHandlersEvent) {
            event.registrar("1").playToServer(TYPE, CODEC) { payload, context ->
                val player = context.player()
                if (!player.isAlive || player.isSpectator || payload.text.length > 16) return@playToServer
                if (payload.option == OxygenOption.RANGE) {
                    if (payload.value !in AirLockController.DISTANCES.indices) return@playToServer
                } else if (payload.value !in 0..1) return@playToServer
                val menu = player.containerMenu as? MachineMenu<*>
                if (menu?.containerId != payload.menu || !menu.stillValid(player)) return@playToServer
                when (val machine = menu.machine) {
                    is OxygenDistributor -> if (payload.option == OxygenOption.BUBBLE) {
                        machine.bubbleVisible = payload.value != 0
                        machine.setChanged()
                        machine.level?.sendBlockUpdated(machine.blockPos, machine.blockState, machine.blockState, 2)
                    }
                    is OxygenCollector -> if (payload.option == OxygenOption.AREA) {
                        machine.areaVisible = payload.value != 0
                        machine.setChanged()
                        machine.level?.sendBlockUpdated(machine.blockPos, machine.blockState, machine.blockState, 2)
                    }
                    is AirLockController -> {
                        if (machine.owner.isNotEmpty() && machine.owner != player.gameProfile.name) return@playToServer
                        when (payload.option) {
                            OxygenOption.REDSTONE -> machine.redstoneActivation = payload.value != 0
                            OxygenOption.DISTANCE -> machine.playerDistanceActivation = payload.value != 0
                            OxygenOption.RANGE -> machine.playerDistanceSelection = payload.value
                            OxygenOption.NAME_MATCH -> machine.playerNameMatches = payload.value != 0
                            OxygenOption.INVERT -> machine.invertSelection = payload.value != 0
                            OxygenOption.PLAYER_NAME -> machine.playerToOpenFor = payload.text
                            OxygenOption.BUBBLE, OxygenOption.AREA -> return@playToServer
                        }
                        machine.sync()
                    }
                }
            }
        }
    }
}
