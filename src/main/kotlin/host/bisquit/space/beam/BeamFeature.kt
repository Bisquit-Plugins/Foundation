package host.bisquit.space.beam

import host.bisquit.space.core.Feature
import host.bisquit.space.BisquitSpace
import host.bisquit.space.beam.client.BeamClient
import host.bisquit.space.beam.test.BeamGameTests
import host.bisquit.space.power.PowerPartBlockEntity
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent

/** Asteroids and Venus technology: energy beam reflectors and receivers, the short range telepad, the laser turret. */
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
            }, BuiltInRegistries.BLOCK.get(BisquitSpace.id("multiblock_part")))
        }
        modBus.addListener(BeamNetwork::register)
        modBus.addListener(BeamDamage::generate)
        if (FMLEnvironment.dist.isClient) BeamClient.register(modBus)
    }

    override val gameTests = listOf(BeamGameTests::class.java)
}
