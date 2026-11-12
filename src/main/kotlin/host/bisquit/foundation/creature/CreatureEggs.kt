package host.bisquit.foundation.creature

import host.bisquit.foundation.core.registry.ContentModule
import host.bisquit.foundation.core.registry.Tab
import net.minecraft.world.item.Item
import net.neoforged.neoforge.common.DeferredSpawnEggItem

object CreatureEggs : ContentModule("creature_eggs") {
    val ALIEN_VILLAGER = item("alien_villager_spawn_egg", Tab.ITEMS) {
        DeferredSpawnEggItem(CreatureFeature.alienVillager, 0x6791b5, 12422002, Item.Properties())
    }
    val SLIMELING = item("slimeling_spawn_egg", Tab.ITEMS) {
        DeferredSpawnEggItem(CreatureFeature.slimeling, 0x003200, 0x009600, Item.Properties())
    }
    val ASTRO_WOLF = item("astro_wolf_spawn_egg", Tab.ITEMS) {
        DeferredSpawnEggItem(CreatureFeature.astroWolf, 0x000000, 0x800000, Item.Properties())
    }
}
