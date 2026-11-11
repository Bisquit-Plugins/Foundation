package host.bisquit.space.tool

import host.bisquit.space.core.Feature
import net.neoforged.bus.api.IEventBus

/** Handheld items with their own behavior, and client ambience: space music, sound in thin air, footprints, sensor glasses. */
object ToolFeature : Feature {
    override fun register(modBus: IEventBus) {}
}
