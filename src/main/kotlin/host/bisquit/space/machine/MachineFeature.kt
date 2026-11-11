package host.bisquit.space.machine

import host.bisquit.space.core.Feature
import host.bisquit.space.machine.client.MachineClient
import host.bisquit.space.machine.compressor.Compressors
import host.bisquit.space.machine.furnace.Furnaces
import host.bisquit.space.machine.generator.Generators
import host.bisquit.space.machine.storage.EnergyStorageMachines
import host.bisquit.space.machine.test.MachineGameTests
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent

/** Shared machine framework and the machines built on it. */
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
        if (FMLEnvironment.dist.isClient) MachineClient.register(modBus)
    }

    override val gameTests = listOf(MachineGameTests::class.java)
}
