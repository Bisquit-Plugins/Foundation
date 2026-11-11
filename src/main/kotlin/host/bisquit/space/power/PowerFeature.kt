package host.bisquit.space.power

import host.bisquit.space.core.Feature
import host.bisquit.space.power.client.PowerClient
import host.bisquit.space.power.test.PowerGameTests
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent

/** Generators beyond the coal generator: solar panels and arrays, wind, geothermal. */
object PowerFeature : Feature {
    override fun register(modBus: IEventBus) {
        PowerMachines.register(modBus)
        modBus.addListener { event: RegisterCapabilitiesEvent -> PowerMachines.registerCapabilities(event) }
        if (FMLEnvironment.dist.isClient) PowerClient.register(modBus)
    }

    override val gameTests = listOf(PowerGameTests::class.java)
}
