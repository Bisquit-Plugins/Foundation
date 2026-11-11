package host.bisquit.space.refining

import host.bisquit.space.BisquitSpace
import host.bisquit.space.machine.MachineMenu
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent

data class RefiningControl(val menu: Int, val option: Int) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<RefiningControl>(BisquitSpace.id("refining_control"))
        val CODEC = object : StreamCodec<RegistryFriendlyByteBuf, RefiningControl> {
            override fun encode(buffer: RegistryFriendlyByteBuf, value: RefiningControl) {
                buffer.writeVarInt(value.menu)
                buffer.writeVarInt(value.option)
            }
            override fun decode(buffer: RegistryFriendlyByteBuf) = RefiningControl(buffer.readVarInt(), buffer.readVarInt())
        }

        fun register(bus: IEventBus) {
            bus.addListener { event: RegisterPayloadHandlersEvent ->
                event.registrar("1").playToServer(TYPE, CODEC) { payload, context ->
                    val player = context.player()
                    if (!player.isAlive || player.isSpectator) return@playToServer
                    val menu = player.containerMenu as? MachineMenu<*>
                    val machine = menu?.machine as? Terraformer
                    if (machine != null && menu.containerId == payload.menu && menu.stillValid(player)) {
                        when (payload.option) {
                            0 -> machine.treesDisabled = !machine.treesDisabled
                            1 -> machine.grassDisabled = !machine.grassDisabled
                            2 -> machine.bubbleVisible = !machine.bubbleVisible
                        }
                    }
                }
            }
        }
    }
}
