package host.bisquit.space.space

import host.bisquit.space.core.Feature
import host.bisquit.space.space.test.SpaceGameTests
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.registries.DataPackRegistryEvent

object SpaceFeature : Feature {
    override fun register(modBus: IEventBus) {
        modBus.addListener { event: DataPackRegistryEvent.NewRegistry ->
            event.dataPackRegistry(CelestialBodies.REGISTRY, CelestialBody.CODEC, CelestialBody.CODEC)
        }
    }

    override val gameTests = listOf(SpaceGameTests::class.java)
}
