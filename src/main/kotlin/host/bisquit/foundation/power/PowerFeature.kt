package host.bisquit.foundation.power

import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.power.client.PowerClient
import host.bisquit.foundation.power.test.PowerGameTests
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent

object PowerFeature : Feature {
    override fun register(modBus: IEventBus) {
        PowerMachines.register(modBus)
        modBus.addListener { event: RegisterCapabilitiesEvent -> PowerMachines.registerCapabilities(event) }
        if (FMLEnvironment.getDist().isClient) PowerClient.register(modBus)
    }

    override val gameTests = listOf(PowerGameTests::class.java)
}
