package host.bisquit.space.player

import host.bisquit.space.core.Feature
import net.neoforged.bus.api.IEventBus

/** Per-player state: space gear, oxygen supply, thermal level, unlocked schematics. */
object PlayerFeature : Feature {
    override fun register(modBus: IEventBus) {}
}
