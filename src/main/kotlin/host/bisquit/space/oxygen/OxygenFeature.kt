package host.bisquit.space.oxygen

import host.bisquit.space.core.Feature
import host.bisquit.space.oxygen.test.BreathabilityGameTests
import net.neoforged.bus.api.IEventBus

/** Oxygen production, storage, distribution and room sealing, and [Breathability], the question of where air is breathable. */
object OxygenFeature : Feature {
    override fun register(modBus: IEventBus) {}

    override val gameTests = listOf(BreathabilityGameTests::class.java)
}
