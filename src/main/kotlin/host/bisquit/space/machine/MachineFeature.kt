package host.bisquit.space.machine

import host.bisquit.space.core.Feature
import net.neoforged.bus.api.IEventBus

/** Shared machine framework and the machines built on it. */
object MachineFeature : Feature {
    override fun register(modBus: IEventBus) {}
}
