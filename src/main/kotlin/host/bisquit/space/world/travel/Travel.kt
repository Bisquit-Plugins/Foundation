package host.bisquit.space.world.travel

import host.bisquit.space.core.Feature
import net.neoforged.bus.api.IEventBus

/** Moving players, rockets and cargo between dimensions, and landing. */
object Travel : Feature {
    override fun register(modBus: IEventBus) {}
}
