package host.bisquit.foundation.space

import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.space.test.SpaceGameTests
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.registries.NewDatapackRegistryEvent

object SpaceFeature : Feature {
    override fun register(modBus: IEventBus) {
        modBus.addListener { event: NewDatapackRegistryEvent ->
            event.worldRegistry(CelestialBodies.REGISTRY, CelestialBody.CODEC, CelestialBody.CODEC)
        }
    }

    override val gameTests = listOf(SpaceGameTests::class.java)
}
