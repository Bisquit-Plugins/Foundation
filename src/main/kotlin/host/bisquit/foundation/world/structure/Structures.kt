package host.bisquit.foundation.world.structure

import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.world.structure.dungeon.DungeonStructures
import host.bisquit.foundation.world.structure.test.DungeonStructureGameTests
import net.neoforged.bus.api.IEventBus

/** Boss dungeons, the Moon village, abandoned bases and other generated structures. */
object Structures : Feature {
    override fun register(modBus: IEventBus) = DungeonStructures.register(modBus)

    override val gameTests = listOf(DungeonStructureGameTests::class.java)
}
