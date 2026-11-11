package host.bisquit.space.admin

import host.bisquit.space.core.Feature
import net.neoforged.bus.api.IEventBus

/** Server configuration, commands and game rules. */
object AdminFeature : Feature {
    override fun register(modBus: IEventBus) {}
}
