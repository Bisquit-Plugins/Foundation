package host.bisquit.foundation.boss

import host.bisquit.foundation.core.registry.ContentModule
import host.bisquit.foundation.core.registry.Tab
import host.bisquit.foundation.mob.SpawnEggs
import net.minecraft.client.data.models.BlockModelGenerators
import net.minecraft.client.data.models.ItemModelGenerators

object BossEggs : ContentModule("boss_eggs") {
    val SKELETON = item("evolved_skeleton_boss_spawn_egg", Tab.ITEMS) { SpawnEggs.item(BossFeature.SKELETON) }
    val CREEPER = item("evolved_creeper_boss_spawn_egg", Tab.ITEMS) { SpawnEggs.item(BossFeature.CREEPER) }
    val QUEEN = item("spider_queen_spawn_egg", Tab.ITEMS) { SpawnEggs.item(BossFeature.QUEEN) }
    val BLAZE = item("blaze_boss_spawn_egg", Tab.ITEMS) { SpawnEggs.item(BossFeature.BLAZE) }
    val GHAST = item("ghast_boss_spawn_egg", Tab.ITEMS) { SpawnEggs.item(BossFeature.GHAST) }

    override fun models(blocks: BlockModelGenerators, items: ItemModelGenerators) {
        SpawnEggs.tint(items, SKELETON.get(), 12698049, 4802889)
        SpawnEggs.tint(items, CREEPER.get(), 0x003200, 0x009600)
        SpawnEggs.tint(items, QUEEN.get(), 0xb43200, 0x000200)
        SpawnEggs.tint(items, BLAZE.get(), 0x000000, 0x800000)
        SpawnEggs.tint(items, GHAST.get(), 0x000000, 0x800000)
    }
}
