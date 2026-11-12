package host.bisquit.space.oxygen

import host.bisquit.space.core.Feature
import host.bisquit.space.oxygen.test.BreathabilityGameTests
import host.bisquit.space.oxygen.test.OxygenMachineGameTests
import net.neoforged.bus.api.IEventBus
import host.bisquit.space.machine.MachineTank
import host.bisquit.space.oxygen.client.OxygenClient
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.Level
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.level.BlockEvent
import net.neoforged.neoforge.event.level.LevelEvent
import net.neoforged.neoforge.event.tick.LevelTickEvent

/** Oxygen production, storage, distribution and room sealing, and [Breathability], the question of where air is breathable. */
object OxygenFeature : Feature {
    override fun register(modBus: IEventBus) {
        OxygenMachines.register(modBus)
        MachineTank.register(modBus)
        SealableBlocks.registerTags()
        modBus.addListener { event: RegisterCapabilitiesEvent -> OxygenMachines.registerCapabilities(event) }
        modBus.addListener(OxygenControl::register)
        modBus.addListener(OxygenNetwork::register)
        Breathability.register { level, pos -> if (OxygenBubbles.contains(level, pos)) Air.BREATHABLE else Air.NONE }
        Breathability.register(RoomSealing::airAt)
        NeoForge.EVENT_BUS.addListener { event: LevelTickEvent.Post ->
            (event.level as? ServerLevel)?.let(RoomSealing::tick)
        }
        NeoForge.EVENT_BUS.addListener { event: BlockEvent.NeighborNotifyEvent ->
            val level = event.level as? ServerLevel ?: return@addListener
            RoomSealing.changed(level, event.pos)
            OxygenTorches.update(level, event.pos)
        }
        NeoForge.EVENT_BUS.addListener { event: LevelEvent.Unload ->
            (event.level as? Level)?.let { RoomSealing.clear(it); OxygenBubbles.clear(it) }
        }
        if (FMLEnvironment.dist.isClient) OxygenClient.register(modBus)
    }

    override val gameTests = listOf(BreathabilityGameTests::class.java, OxygenMachineGameTests::class.java)
}
