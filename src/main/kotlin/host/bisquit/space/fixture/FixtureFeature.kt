package host.bisquit.space.fixture

import host.bisquit.space.core.Feature
import net.neoforged.bus.api.IEventBus

/** Functional blocks that belong to no larger system: vacuum glass, grating, lighting panels, geysers, torches that need oxygen, and others. */
object FixtureFeature : Feature {
    override fun register(modBus: IEventBus) {}
}
