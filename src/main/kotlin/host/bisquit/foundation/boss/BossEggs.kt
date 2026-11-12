package host.bisquit.foundation.boss

import host.bisquit.foundation.core.registry.ContentModule
import host.bisquit.foundation.core.registry.Tab
import net.minecraft.world.item.Item
import net.neoforged.neoforge.common.DeferredSpawnEggItem

object BossEggs : ContentModule("boss_eggs") {
    val SKELETON = item("evolved_skeleton_boss_spawn_egg", Tab.ITEMS) {
        DeferredSpawnEggItem(BossFeature.SKELETON, 12698049, 4802889, Item.Properties())
    }
    val CREEPER = item("evolved_creeper_boss_spawn_egg", Tab.ITEMS) {
        DeferredSpawnEggItem(BossFeature.CREEPER, 0x003200, 0x009600, Item.Properties())
    }
    val QUEEN = item("spider_queen_spawn_egg", Tab.ITEMS) {
        DeferredSpawnEggItem(BossFeature.QUEEN, 0xb43200, 0x000200, Item.Properties())
    }
    val BLAZE = item("blaze_boss_spawn_egg", Tab.ITEMS) {
        DeferredSpawnEggItem(BossFeature.BLAZE, 0x000000, 0x800000, Item.Properties())
    }
    val GHAST = item("ghast_boss_spawn_egg", Tab.ITEMS) {
        DeferredSpawnEggItem(BossFeature.GHAST, 0x000000, 0x800000, Item.Properties())
    }
}
