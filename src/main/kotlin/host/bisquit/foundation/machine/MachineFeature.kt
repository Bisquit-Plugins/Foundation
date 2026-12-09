package host.bisquit.foundation.machine

import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.machine.client.MachineClient
import host.bisquit.foundation.machine.compressor.Compressors
import host.bisquit.foundation.machine.furnace.Furnaces
import host.bisquit.foundation.machine.generator.Generators
import host.bisquit.foundation.machine.storage.EnergyStorageMachines
import host.bisquit.foundation.machine.test.MachineGameTests
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent

object MachineFeature : Feature {
    /**
     * The kit's own reference families. A family that lives in another feature is not listed here: that
     * feature registers it itself, the same way [register] does below, and registers its screens in its
     * own client object, so features never share this file.
     */
    val families: List<MachineFamily> = listOf(Generators, EnergyStorageMachines, Furnaces, Compressors)

    override fun register(modBus: IEventBus) {
        families.forEach { it.register(modBus) }
        modBus.addListener { event: RegisterCapabilitiesEvent -> families.forEach { it.registerCapabilities(event) } }
        if (FMLEnvironment.getDist().isClient) MachineClient.register(modBus)
    }

    override val gameTests = listOf(MachineGameTests::class.java)
}
