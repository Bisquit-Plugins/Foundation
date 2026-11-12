package host.bisquit.foundation.weather.client

import host.bisquit.foundation.weather.WeatherPayload
import host.bisquit.foundation.weather.driveWeather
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
            if (event.level.isClientSide) states[event.level]?.let { driveWeather(event.level, it.storms) }
        }
    }

    fun update(payload: WeatherPayload) {
        val level = Minecraft.getInstance().level ?: return
        if (level.dimension().location() != payload.dimension) return
        states[level] = payload
        driveWeather(level, payload.storms)
    }
}
