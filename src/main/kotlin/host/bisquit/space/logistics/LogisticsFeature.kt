package host.bisquit.space.logistics

import host.bisquit.space.core.Feature
import host.bisquit.space.BisquitSpace
import host.bisquit.space.logistics.client.LogisticsClient
import host.bisquit.space.logistics.test.LogisticsTests
import net.neoforged.bus.api.EventPriority
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent
import net.neoforged.neoforge.common.world.chunk.TicketController

/** Cargo rockets, the launch controller, cargo loaders and unloaders. */
object LogisticsFeature : Feature {
    val tickets = TicketController(BisquitSpace.id("launch_controller")) { level, helper ->
        helper.blockTickets.forEach { (pos, savedTickets) ->
            val controller = level.getBlockEntity(pos) as? LaunchController
            if (controller == null || controller.disabled) helper.removeAllTickets(pos)
            else controller.restoreTickets(savedTickets.ticking())
        }
    }

    override fun register(modBus: IEventBus) {
        LogisticsMachines.register(modBus)
        modBus.addListener { event: RegisterCapabilitiesEvent -> LogisticsMachines.registerCapabilities(event) }
        modBus.addListener { event: RegisterTicketControllersEvent -> event.register(tickets) }
        modBus.addListener(LogisticsNetwork::register)
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, AutomatedFlight::leaveAtmosphere)
        if (FMLEnvironment.dist.isClient) LogisticsClient.register(modBus)
    }

    override val gameTests = listOf(LogisticsTests::class.java)
}
