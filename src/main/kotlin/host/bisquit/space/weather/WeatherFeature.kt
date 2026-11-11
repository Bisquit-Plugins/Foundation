package host.bisquit.space.weather

import host.bisquit.space.core.Feature
import net.neoforged.bus.api.IEventBus

/** Storms and other weather on the planets, and what they do. */
object WeatherFeature : Feature {
    override fun register(modBus: IEventBus) {}
}
