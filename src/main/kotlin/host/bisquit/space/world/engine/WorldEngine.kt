package host.bisquit.space.world.engine

import host.bisquit.space.core.Feature
import net.neoforged.bus.api.IEventBus

/** The height-field chunk generator behind the GalaxySpace planets that used World Engine in 1.12, and those planets' dimensions. */
object WorldEngine : Feature {
    override fun register(modBus: IEventBus) {}
}
