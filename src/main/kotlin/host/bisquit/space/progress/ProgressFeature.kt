package host.bisquit.space.progress

import host.bisquit.space.core.Feature
import host.bisquit.space.progress.test.ProgressGameTests
import net.neoforged.bus.api.IEventBus

object ProgressFeature : Feature {
    override val gameTests = listOf(ProgressGameTests::class.java)

    override fun register(modBus: IEventBus) {
        ProgressTriggers.register(modBus)
    }
}
