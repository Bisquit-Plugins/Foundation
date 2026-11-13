package host.bisquit.foundation.machine.client

import host.bisquit.foundation.content.core.blocks.CoreMachines
import host.bisquit.foundation.machine.compressor.Compressors
import host.bisquit.foundation.machine.compressor.client.CompressorScreen
import host.bisquit.foundation.machine.compressor.client.ElectricCompressorScreen
import host.bisquit.foundation.machine.furnace.Furnaces
import host.bisquit.foundation.machine.furnace.client.ElectricFurnaceScreen
import host.bisquit.foundation.machine.generator.Generators
import host.bisquit.foundation.machine.generator.client.CoalGeneratorScreen
import host.bisquit.foundation.machine.storage.EnergyStorageMachines
import host.bisquit.foundation.machine.storage.client.EnergyStorageScreen
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent

internal object MachineClient {
    fun register(modBus: IEventBus) {
        modBus.addListener { event: RegisterColorHandlersEvent.Block ->
            event.register({ _, _, _, _ -> 0xFF8CA9D5.toInt() }, CoreMachines.ELECTRIC_ARC_FURNACE.get())
        }
        modBus.addListener { event: RegisterColorHandlersEvent.Item ->
            event.register({ _, _ -> 0xFF8CA9D5.toInt() }, CoreMachines.ELECTRIC_ARC_FURNACE.get())
        }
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
