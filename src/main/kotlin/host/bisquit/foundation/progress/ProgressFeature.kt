package host.bisquit.foundation.progress

import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.progress.test.ProgressGameTests
import net.neoforged.bus.api.IEventBus

object ProgressFeature : Feature {
    override val gameTests = listOf(ProgressGameTests::class.java)

    override fun register(modBus: IEventBus) {
        ProgressTriggers.register(modBus)
    }
}
