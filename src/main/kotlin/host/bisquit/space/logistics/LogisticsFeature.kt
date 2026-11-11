package host.bisquit.space.logistics

import host.bisquit.space.core.Feature
import net.neoforged.bus.api.IEventBus

/** Cargo rockets, the launch controller, cargo loaders and unloaders. */
object LogisticsFeature : Feature {
    override fun register(modBus: IEventBus) {}
}
