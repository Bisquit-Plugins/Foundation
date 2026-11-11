package host.bisquit.space.display

import host.bisquit.space.core.Feature
import net.neoforged.bus.api.IEventBus

/** The display screen block and what it shows: world maps, celestial bodies and telemetry. */
object DisplayFeature : Feature {
    override fun register(modBus: IEventBus) {}
}
