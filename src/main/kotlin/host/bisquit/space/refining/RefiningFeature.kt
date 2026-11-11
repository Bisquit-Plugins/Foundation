package host.bisquit.space.refining

import host.bisquit.space.core.Feature
import host.bisquit.space.refining.client.RefiningClient
import host.bisquit.space.refining.test.RefiningGameTests
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent

/** Galacticraft fluid processing and terraforming. */
object RefiningFeature : Feature {
    override fun register(modBus: IEventBus) {
        RefiningMachines.register(modBus)
        modBus.addListener { event: RegisterCapabilitiesEvent -> RefiningMachines.registerCapabilities(event) }
        RefiningControl.register(modBus)
        if (FMLEnvironment.dist.isClient) RefiningClient.register(modBus)
    }

    override val gameTests = listOf(RefiningGameTests::class.java)
}
