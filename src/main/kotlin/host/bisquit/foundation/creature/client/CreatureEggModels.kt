package host.bisquit.foundation.creature.client

import host.bisquit.foundation.creature.CreatureEggs
import host.bisquit.foundation.mob.client.SpawnEggModels
import net.minecraft.client.data.models.BlockModelGenerators
import net.minecraft.client.data.models.ItemModelGenerators

fun creatureEggModels(blocks: BlockModelGenerators, items: ItemModelGenerators) {
    SpawnEggModels.tint(items, CreatureEggs.ALIEN_VILLAGER.get(), 0x6791b5, 12422002)
    SpawnEggModels.tint(items, CreatureEggs.ASTRO_WOLF.get(), 0x000000, 0x800000)
}
