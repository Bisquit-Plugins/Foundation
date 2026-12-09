package host.bisquit.foundation.devtour

import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.devtour.client.TourDriver
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.common.NeoForge
import java.nio.file.Path

/**
 * A development tool: when the JVM property `foundation.tour` names a script file, the client plays it once the
 * player is in a world (see [TourDriver] for the commands). A dedicated server started with
 * `-Dfoundation.tourCommands=true` adds the `/tour` command a driver connected to it needs ([TourServer]). Does
 * nothing otherwise. `tools/client_tour.sh` runs it.
 */
object DevTourFeature : Feature {
    override fun register(modBus: IEventBus) {
        if (System.getProperty("foundation.tourCommands") == "true") NeoForge.EVENT_BUS.addListener(TourServer::register)
        val script = System.getProperty("foundation.tour") ?: return
        if (FMLEnvironment.getDist().isClient) TourDriver.start(Path.of(script), Path.of(System.getProperty("foundation.tour.out", "tour")))
    }
}
