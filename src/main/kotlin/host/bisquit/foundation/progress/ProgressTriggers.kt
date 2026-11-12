package host.bisquit.foundation.progress

import host.bisquit.foundation.Foundation
import net.minecraft.advancements.critereon.PlayerTrigger
import net.minecraft.core.registries.Registries
import net.minecraft.server.level.ServerPlayer
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.registries.DeferredRegister

object ProgressTriggers {
    private val triggers = DeferredRegister.create(Registries.TRIGGER_TYPE, Foundation.ID)
    private val launchRocket = triggers.register("launch_rocket", ::PlayerTrigger)
    private val bossMoon = triggers.register("boss_moon", ::PlayerTrigger)
    private val createSpaceStation = triggers.register("create_space_station", ::PlayerTrigger)

    internal fun register(modBus: IEventBus) {
        triggers.register(modBus)
    }

    /** Call for the first passenger of a rocket that has reached its launched phase. */
    fun rocketLaunched(player: ServerPlayer) {
        launchRocket.get().trigger(player)
    }

    /** Call when a nonspectating player is less than 20 blocks from an evolved skeleton boss. */
    fun moonBossFound(player: ServerPlayer) {
        bossMoon.get().trigger(player)
    }

    /** Call after the player successfully creates and owns a space station. */
    fun spaceStationCreated(player: ServerPlayer) {
        createSpaceStation.get().trigger(player)
    }
}
