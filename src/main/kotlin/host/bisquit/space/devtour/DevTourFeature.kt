package host.bisquit.space.devtour

import host.bisquit.space.core.Feature
import host.bisquit.space.devtour.client.TourDriver
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.common.NeoForge
import java.nio.file.Path

/**
 * A development tool: when the JVM property `bisquitspace.tour` names a script file, the client plays it once the
 * player is in a world (see [TourDriver] for the commands). A dedicated server started with
 * `-Dbisquitspace.tourCommands=true` adds the `/tour` command a driver connected to it needs ([TourServer]). Does
 * nothing otherwise. `tools/client_tour.sh` runs it.
 */
object DevTourFeature : Feature {
    override fun register(modBus: IEventBus) {
        if (System.getProperty("bisquitspace.tourCommands") == "true") NeoForge.EVENT_BUS.addListener(TourServer::register)
        val script = System.getProperty("bisquitspace.tour") ?: return
        if (FMLEnvironment.dist.isClient) TourDriver.start(Path.of(script), Path.of(System.getProperty("bisquitspace.tour.out", "tour")))
    }
}
