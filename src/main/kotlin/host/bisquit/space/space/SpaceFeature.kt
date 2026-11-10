package host.bisquit.space.space

import host.bisquit.space.core.Feature
import net.neoforged.bus.api.IEventBus

/** Celestial bodies: the data model for stars, planets, moons and stations, and their physical properties. */
object SpaceFeature : Feature {
    override fun register(modBus: IEventBus) {}
}
