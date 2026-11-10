package host.bisquit.space.world.physics

import host.bisquit.space.core.Feature
import net.neoforged.bus.api.IEventBus

/** Applying a body's gravity and other physical properties to entities in its dimension. */
object Physics : Feature {
    override fun register(modBus: IEventBus) {}
}
