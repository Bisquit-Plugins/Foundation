package host.bisquit.space.sky

import host.bisquit.space.core.Feature
import host.bisquit.space.sky.client.SkyClient
import host.bisquit.space.sky.test.SkyGameTests
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment

/** Sky, fog and weather rendering for each dimension. */
object SkyFeature : Feature {
    override fun register(modBus: IEventBus) {
        if (FMLEnvironment.dist.isClient) SkyClient.register(modBus)
    }

    override val gameTests = listOf(SkyGameTests::class.java)
}
