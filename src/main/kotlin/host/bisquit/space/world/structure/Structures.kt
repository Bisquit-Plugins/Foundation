package host.bisquit.space.world.structure

import host.bisquit.space.core.Feature
import host.bisquit.space.world.structure.dungeon.DungeonStructures
import host.bisquit.space.world.structure.test.DungeonStructureGameTests
import net.neoforged.bus.api.IEventBus

/** Boss dungeons, the Moon village, abandoned bases and other generated structures. */
object Structures : Feature {
    override fun register(modBus: IEventBus) = DungeonStructures.register(modBus)

    override val gameTests = listOf(DungeonStructureGameTests::class.java)
}
