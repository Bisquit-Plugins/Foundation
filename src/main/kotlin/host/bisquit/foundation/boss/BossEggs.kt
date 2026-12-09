package host.bisquit.foundation.boss

import host.bisquit.foundation.core.registry.ContentModule
import host.bisquit.foundation.core.registry.Tab
import host.bisquit.foundation.mob.SpawnEggs

object BossEggs : ContentModule("boss_eggs") {
    val SKELETON = item("evolved_skeleton_boss_spawn_egg", Tab.ITEMS) { SpawnEggs.item(BossFeature.SKELETON) }
    val CREEPER = item("evolved_creeper_boss_spawn_egg", Tab.ITEMS) { SpawnEggs.item(BossFeature.CREEPER) }
    val QUEEN = item("spider_queen_spawn_egg", Tab.ITEMS) { SpawnEggs.item(BossFeature.QUEEN) }
    val BLAZE = item("blaze_boss_spawn_egg", Tab.ITEMS) { SpawnEggs.item(BossFeature.BLAZE) }
    val GHAST = item("ghast_boss_spawn_egg", Tab.ITEMS) { SpawnEggs.item(BossFeature.GHAST) }
}
