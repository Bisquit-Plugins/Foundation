package host.bisquit.foundation.boss.client

import host.bisquit.foundation.boss.BossEggs
import host.bisquit.foundation.mob.client.SpawnEggModels
import net.minecraft.client.data.models.BlockModelGenerators
import net.minecraft.client.data.models.ItemModelGenerators

fun bossEggModels(blocks: BlockModelGenerators, items: ItemModelGenerators) {
    SpawnEggModels.tint(items, BossEggs.SKELETON.get(), 12698049, 4802889)
    SpawnEggModels.tint(items, BossEggs.CREEPER.get(), 0x003200, 0x009600)
    SpawnEggModels.tint(items, BossEggs.QUEEN.get(), 0xb43200, 0x000200)
    SpawnEggModels.tint(items, BossEggs.BLAZE.get(), 0x000000, 0x800000)
    SpawnEggModels.tint(items, BossEggs.GHAST.get(), 0x000000, 0x800000)
}
