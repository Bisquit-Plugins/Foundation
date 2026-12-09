package host.bisquit.foundation.refining

import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.refining.client.RefiningClient
import host.bisquit.foundation.refining.test.RefiningGameTests
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent

object RefiningFeature : Feature {
    override fun register(modBus: IEventBus) {
        RefiningMachines.register(modBus)
        modBus.addListener { event: RegisterCapabilitiesEvent -> RefiningMachines.registerCapabilities(event) }
        RefiningControl.register(modBus)
        if (FMLEnvironment.getDist().isClient) RefiningClient.register(modBus)
    }

    override val gameTests = listOf(RefiningGameTests::class.java)
}
