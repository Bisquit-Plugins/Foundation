package host.bisquit.space.world

import host.bisquit.space.core.Feature
import host.bisquit.space.world.asteroids.AsteroidFields
import host.bisquit.space.world.engine.WorldEngine
import host.bisquit.space.world.exo.ExoWorlds
import host.bisquit.space.world.physics.Physics
import host.bisquit.space.world.settlement.Settlements
import host.bisquit.space.world.station.Stations
import host.bisquit.space.world.spawning.Spawning
import host.bisquit.space.world.structure.Structures
import host.bisquit.space.world.terrain.SurfaceWorlds
import host.bisquit.space.world.travel.Travel
import host.bisquit.space.world.zerog.ZeroG
import net.neoforged.bus.api.IEventBus

/** Dimensions, world generation, structures and travel between worlds. Each part is its own [Feature] in a subpackage. */
object WorldFeature : Feature {
    private val parts = listOf(WorldEngine, ExoWorlds, SurfaceWorlds, AsteroidFields, Structures, Settlements, Travel, Stations, Physics, Spawning, ZeroG)

    override fun register(modBus: IEventBus) = parts.forEach { it.register(modBus) }

    override val gameTests: List<Class<*>> get() = parts.flatMap { it.gameTests }
}
