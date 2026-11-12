package host.bisquit.foundation.world

import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.world.asteroids.AsteroidFields
import host.bisquit.foundation.world.engine.WorldEngine
import host.bisquit.foundation.world.exo.ExoWorlds
import host.bisquit.foundation.world.physics.Physics
import host.bisquit.foundation.world.settlement.Settlements
import host.bisquit.foundation.world.spawning.Spawning
import host.bisquit.foundation.world.station.Stations
import host.bisquit.foundation.world.structure.Structures
import host.bisquit.foundation.world.terrain.SurfaceWorlds
import host.bisquit.foundation.world.travel.Travel
import host.bisquit.foundation.world.zerog.ZeroG
import net.neoforged.bus.api.IEventBus

object WorldFeature : Feature {
    private val parts = listOf(WorldEngine, ExoWorlds, SurfaceWorlds, AsteroidFields, Structures, Settlements, Travel, Stations, Physics, Spawning, ZeroG)

    override fun register(modBus: IEventBus) = parts.forEach { it.register(modBus) }

    override val gameTests: List<Class<*>> get() = parts.flatMap { it.gameTests }
}
