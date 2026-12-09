package host.bisquit.foundation.weather.client

import host.bisquit.foundation.weather.WeatherPayload
import host.bisquit.foundation.weather.driveWeather
import host.bisquit.foundation.weather.followIntensity
import host.bisquit.foundation.weather.weatherProfile
import net.minecraft.client.Minecraft
import net.minecraft.world.level.Level
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.tick.LevelTickEvent
import java.util.WeakHashMap

object ClientWeather {
    private val states = WeakHashMap<Level, WeatherPayload>()

    fun register() {
        AmbientLightning.register()
        NeoForge.EVENT_BUS.addListener { event: LevelTickEvent.Post ->
            val level = event.level
            if (!level.isClientSide) return@addListener
            val payload = states[level] ?: return@addListener
            val descriptions = weatherProfile(level)?.weather.orEmpty().associateBy { it.kind }
            val next = payload.copy(storms = payload.storms.mapValues { (kind, state) ->
                descriptions[kind]?.let { state.followIntensity(it, payload.cycle) } ?: state
            })
            states[level] = next
            driveWeather(level, next.storms)
        }
    }

    fun update(payload: WeatherPayload) {
        val level = Minecraft.getInstance().level ?: return
        if (level.dimension().identifier() != payload.dimension) return
        states[level] = payload
        driveWeather(level, payload.storms)
    }
}
