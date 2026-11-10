package host.bisquit.space.world.station

import host.bisquit.space.core.Feature
import net.neoforged.bus.api.IEventBus

/** Space stations: one shared void dimension with a region per station. */
object Stations : Feature {
    override fun register(modBus: IEventBus) {}
}
