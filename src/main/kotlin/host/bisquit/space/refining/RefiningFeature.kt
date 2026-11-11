package host.bisquit.space.refining

import host.bisquit.space.core.Feature
import net.neoforged.bus.api.IEventBus

/** Machines that process fluids and gases: refinery, fuel loader, gas liquefier, methane synthesizer, electrolyzer. */
object RefiningFeature : Feature {
    override fun register(modBus: IEventBus) {}
}
