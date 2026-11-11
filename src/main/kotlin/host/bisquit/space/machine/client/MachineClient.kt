package host.bisquit.space.machine.client

import host.bisquit.space.machine.compressor.Compressors
import host.bisquit.space.machine.compressor.client.CompressorScreen
import host.bisquit.space.machine.compressor.client.ElectricCompressorScreen
import host.bisquit.space.machine.furnace.Furnaces
import host.bisquit.space.machine.furnace.client.ElectricFurnaceScreen
import host.bisquit.space.machine.generator.Generators
import host.bisquit.space.machine.generator.client.CoalGeneratorScreen
import host.bisquit.space.machine.storage.EnergyStorageMachines
import host.bisquit.space.machine.storage.client.EnergyStorageScreen
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent

/** Screens for every machine menu. A new family adds its lines here. */
internal object MachineClient {
    fun register(modBus: IEventBus) {
        modBus.addListener { event: RegisterMenuScreensEvent ->
            event.register(Generators.COAL_GENERATOR_MENU.get(), ::CoalGeneratorScreen)
            event.register(EnergyStorageMachines.MENU.get(), ::EnergyStorageScreen)
            event.register(Furnaces.ELECTRIC_FURNACE_MENU.get(), ::ElectricFurnaceScreen)
            event.register(Furnaces.ARC_FURNACE_MENU.get(), ::ElectricFurnaceScreen)
            event.register(Compressors.COMPRESSOR_MENU.get(), ::CompressorScreen)
            event.register(Compressors.ELECTRIC_COMPRESSOR_MENU.get(), ::ElectricCompressorScreen)
        }
    }
}
