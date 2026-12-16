package host.bisquit.foundation.progress

import host.bisquit.foundation.core.Feature
import net.neoforged.bus.api.IEventBus

object ProgressFeature : Feature {
    override fun register(modBus: IEventBus) {
        ProgressTriggers.register(modBus)
    }
}
