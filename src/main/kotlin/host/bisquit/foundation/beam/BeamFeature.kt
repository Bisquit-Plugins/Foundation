package host.bisquit.foundation.beam

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.beam.client.BeamClient
import host.bisquit.foundation.beam.test.BeamGameTests
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.power.PowerPartBlockEntity
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent

object BeamFeature : Feature {
    override fun register(modBus: IEventBus) {
        BeamMachines.register(modBus)
        modBus.addListener { event: RegisterCapabilitiesEvent ->
            BeamMachines.registerCapabilities(event)
            event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, BeamMachines.PART.get()) { part, side -> part.energy(side) }
            event.registerBlock(Capabilities.EnergyStorage.BLOCK, { level, pos, _, entity, side ->
                val main = (entity as? PowerPartBlockEntity)?.main
                val pad = main?.takeIf { level.hasChunkAt(it) }?.let { level.getBlockEntity(it) as? Telepad }
                if (pad != null && pos == main.above(2) && side == Direction.UP) pad.energy.input else null
            }, BuiltInRegistries.BLOCK.get(Foundation.id("multiblock_part")))
        }
        modBus.addListener(BeamNetwork::register)
        modBus.addListener(BeamDamage::generate)
        if (FMLEnvironment.dist.isClient) BeamClient.register(modBus)
    }

    override val gameTests = listOf(BeamGameTests::class.java)
}
