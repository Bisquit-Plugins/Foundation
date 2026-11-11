package host.bisquit.space.vehicle

import host.bisquit.space.core.Feature
import net.neoforged.bus.api.IEventBus

/** Ground vehicles: the buggy and the Mars rover, with their fueling pads. */
object VehicleFeature : Feature {
    override fun register(modBus: IEventBus) {}
}
