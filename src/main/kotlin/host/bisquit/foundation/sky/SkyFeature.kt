package host.bisquit.foundation.sky

import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.sky.client.SkyClient
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment

object SkyFeature : Feature {
    override fun register(modBus: IEventBus) {
        if (FMLEnvironment.getDist().isClient) SkyClient.register(modBus)
    }
}
