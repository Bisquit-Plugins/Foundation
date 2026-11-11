package host.bisquit.space.power

import host.bisquit.space.core.Feature
import net.neoforged.bus.api.IEventBus

/** Generators beyond the coal generator: solar panels and arrays, wind, geothermal. */
object PowerFeature : Feature {
    override fun register(modBus: IEventBus) {}
}
