package host.bisquit.foundation.logistics

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.machine.MachineMenu
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent

enum class ControllerSetting { FREQUENCY, DESTINATION, CONDITION, SCHEDULING, REMOVE_PAD, HIDE_DESTINATION }

internal data class ControllerSettingPayload(val menu: Int, val setting: ControllerSetting, val value: Int) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<ControllerSettingPayload>(Foundation.id("launch_controller_setting"))
        val CODEC = object : StreamCodec<RegistryFriendlyByteBuf, ControllerSettingPayload> {
            override fun encode(buffer: RegistryFriendlyByteBuf, value: ControllerSettingPayload) {
                buffer.writeVarInt(value.menu)
                buffer.writeEnum(value.setting)
                buffer.writeVarInt(value.value)
            }

            override fun decode(buffer: RegistryFriendlyByteBuf) =
                ControllerSettingPayload(buffer.readVarInt(), buffer.readEnum(ControllerSetting::class.java), buffer.readVarInt())
        }
    }
}

internal object LogisticsNetwork {
    fun register(event: RegisterPayloadHandlersEvent) {
        event.registrar("1").playToServer(ControllerSettingPayload.TYPE, ControllerSettingPayload.CODEC) { payload, context ->
            if (!context.player().isAlive || context.player().isSpectator) return@playToServer
            val menu = context.player().containerMenu as? MachineMenu<*> ?: return@playToServer
            val controller = menu.machine as? LaunchController ?: return@playToServer
            if (menu.containerId != payload.menu || !menu.stillValid(context.player()) || !controller.canConfigure(context.player())) return@playToServer
            if (payload.setting in setOf(ControllerSetting.SCHEDULING, ControllerSetting.REMOVE_PAD, ControllerSetting.HIDE_DESTINATION) &&
                payload.value !in 0..1) return@playToServer
            when (payload.setting) {
                ControllerSetting.FREQUENCY -> if (payload.value in -1..999999) controller.setFrequency(payload.value)
                ControllerSetting.DESTINATION -> if (payload.value in -1..999999) controller.destinationFrequency = payload.value
                ControllerSetting.CONDITION -> if (payload.value in AutoLaunch.entries.indices) controller.launchSelection = payload.value
                ControllerSetting.SCHEDULING -> controller.schedulingEnabled = payload.value != 0
                ControllerSetting.REMOVE_PAD -> controller.padRemovalDisabled = payload.value == 0
                ControllerSetting.HIDE_DESTINATION -> controller.hideDestination = payload.value != 0
            }
        }
    }
}
