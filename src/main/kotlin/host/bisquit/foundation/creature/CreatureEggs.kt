package host.bisquit.foundation.creature

import host.bisquit.foundation.core.registry.ContentModule
import host.bisquit.foundation.core.registry.Tab
import host.bisquit.foundation.mob.SpawnEggs

object CreatureEggs : ContentModule("creature_eggs") {
    val ALIEN_VILLAGER = item("alien_villager_spawn_egg", Tab.ITEMS) { SpawnEggs.item(CreatureFeature.alienVillager) }
    val ASTRO_WOLF = item("astro_wolf_spawn_egg", Tab.ITEMS) { SpawnEggs.item(CreatureFeature.astroWolf) }
}
