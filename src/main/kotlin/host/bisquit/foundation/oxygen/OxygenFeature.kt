package host.bisquit.foundation.oxygen

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.machine.MachineTank
import host.bisquit.foundation.oxygen.client.OxygenClient
import host.bisquit.foundation.oxygen.test.BreathabilityGameTests
import host.bisquit.foundation.oxygen.test.OxygenMachineGameTests
import net.minecraft.core.registries.Registries
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.Level
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension
import net.neoforged.neoforge.event.level.BlockEvent
import net.neoforged.neoforge.event.level.ChunkEvent
import net.neoforged.neoforge.event.level.LevelEvent
import net.neoforged.neoforge.event.tick.LevelTickEvent
import net.neoforged.neoforge.registries.DeferredRegister

object OxygenFeature : Feature {
    private val menus = DeferredRegister.create(Registries.MENU, Foundation.ID)
    val detectorMenu = menus.register("oxygen_detector") { ->
        IMenuTypeExtension.create { id, inventory, buffer -> OxygenDetectorMenu(id, inventory, buffer.readBlockPos()) }
    }

    override fun register(modBus: IEventBus) {
        menus.register(modBus)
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
            OxygenTorches.update(level, event.pos, event.state)
        }
        NeoForge.EVENT_BUS.addListener { event: LevelEvent.Unload ->
            (event.level as? Level)?.let { RoomSealing.clear(it); OxygenBubbles.clear(it) }
        }
        NeoForge.EVENT_BUS.addListener { event: ChunkEvent.Load -> RoomSealing.chunkChanged(event.level, event.chunk.pos) }
        NeoForge.EVENT_BUS.addListener { event: ChunkEvent.Unload -> RoomSealing.chunkChanged(event.level, event.chunk.pos) }
        if (FMLEnvironment.getDist().isClient) OxygenClient.register(modBus)
    }

    override val gameTests = listOf(BreathabilityGameTests::class.java, OxygenMachineGameTests::class.java)
}
