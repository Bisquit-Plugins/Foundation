package host.bisquit.space.map

import host.bisquit.space.core.Feature
import host.bisquit.space.map.client.MapClient
import host.bisquit.space.map.test.MapGameTests
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.player.PlayerEvent

/** The celestial map screen: browsing bodies and choosing a destination. See [CelestialMap] for the travel API. */
object MapFeature : Feature {
    override fun register(modBus: IEventBus) {
        modBus.addListener(MapNetwork::register)
        NeoForge.EVENT_BUS.addListener { event: PlayerEvent.PlayerLoggedOutEvent -> CelestialMap.forget(event.entity.uuid) }
        if (FMLEnvironment.dist.isClient) MapClient.register(modBus)
    }

    override val gameTests = listOf(MapGameTests::class.java)
}
