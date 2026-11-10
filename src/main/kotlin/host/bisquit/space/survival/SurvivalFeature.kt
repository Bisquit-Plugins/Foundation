package host.bisquit.space.survival

import host.bisquit.space.core.Feature
import net.neoforged.bus.api.IEventBus

/** What a hostile environment does to players and mobs: suffocation, heat and cold, pressure, radiation, and the HUD for them. */
object SurvivalFeature : Feature {
    override fun register(modBus: IEventBus) {}
}
