package host.bisquit.foundation.weather

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.weather.client.ClientWeather
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent

data class WeatherPayload(val dimension: ResourceLocation, val storms: Map<WeatherKind, StormState>, val cycle: Boolean) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<WeatherPayload>(Foundation.id("weather"))
        val CODEC = object : StreamCodec<RegistryFriendlyByteBuf, WeatherPayload> {
            override fun decode(buffer: RegistryFriendlyByteBuf): WeatherPayload {
                val dimension = buffer.readResourceLocation()
                val count = buffer.readVarInt()
                require(count in 0..WeatherKind.entries.size)
                val storms = buildMap {
                    repeat(count) {
                        val kind = buffer.readEnum(WeatherKind::class.java)
                        put(kind, StormState(buffer.readBoolean(), buffer.readVarInt(), buffer.readVarInt(), buffer.readFloat(), buffer.readFloat(),
                            buffer.readVarInt()))
                    }
                }
                return WeatherPayload(dimension, storms, buffer.readBoolean())
            }

            override fun encode(buffer: RegistryFriendlyByteBuf, value: WeatherPayload) {
                buffer.writeResourceLocation(value.dimension)
                buffer.writeVarInt(value.storms.size)
                value.storms.forEach { (kind, state) ->
                    buffer.writeEnum(kind)
                    buffer.writeBoolean(state.active)
                    buffer.writeVarInt(state.remaining)
                    buffer.writeVarInt(state.untilNext)
                    buffer.writeFloat(state.intensity)
                    buffer.writeFloat(state.targetIntensity)
                    buffer.writeVarInt(state.targetRemaining)
                }
                buffer.writeBoolean(value.cycle)
            }
        }

        fun register(event: RegisterPayloadHandlersEvent) {
            event.registrar("1").playToClient(TYPE, CODEC) { payload, _ ->
                if (FMLEnvironment.dist.isClient) ClientWeather.update(payload)
            }
        }
    }
}
