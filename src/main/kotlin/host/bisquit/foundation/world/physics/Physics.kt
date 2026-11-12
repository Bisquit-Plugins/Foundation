package host.bisquit.foundation.world.physics

import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.world.physics.test.GravityGameTests
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.common.NeoForge

/** Applying a body's gravity and other physical properties to entities in its dimension. */
object Physics : Feature {
    override fun register(modBus: IEventBus) {
        NeoForge.EVENT_BUS.addListener(GravityEvents::onJoin)
        NeoForge.EVENT_BUS.addListener(GravityEvents::onDimensionChange)
        NeoForge.EVENT_BUS.addListener(GravityEvents::onTick)
        NeoForge.EVENT_BUS.addListener(GravityEvents::onFall)
    }

    override val gameTests = listOf(GravityGameTests::class.java)
}
