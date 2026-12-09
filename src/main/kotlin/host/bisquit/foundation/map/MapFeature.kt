package host.bisquit.foundation.map

import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.map.client.MapClient
import host.bisquit.foundation.map.test.MapGameTests
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.player.PlayerEvent

object MapFeature : Feature {
    override fun register(modBus: IEventBus) {
        modBus.addListener(MapNetwork::register)
        NeoForge.EVENT_BUS.addListener { event: PlayerEvent.PlayerLoggedOutEvent -> CelestialMap.forget(event.entity.uuid) }
        if (FMLEnvironment.getDist().isClient) MapClient.register(modBus)
    }

    override val gameTests = listOf(MapGameTests::class.java)
}
