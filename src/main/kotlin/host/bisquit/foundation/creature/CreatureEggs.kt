package host.bisquit.foundation.creature

import host.bisquit.foundation.core.registry.ContentModule
import host.bisquit.foundation.core.registry.Tab
import host.bisquit.foundation.mob.SpawnEggs
import net.minecraft.client.data.models.BlockModelGenerators
import net.minecraft.client.data.models.ItemModelGenerators

object CreatureEggs : ContentModule("creature_eggs") {
    val ALIEN_VILLAGER = item("alien_villager_spawn_egg", Tab.ITEMS) { SpawnEggs.item(CreatureFeature.alienVillager) }
    val ASTRO_WOLF = item("astro_wolf_spawn_egg", Tab.ITEMS) { SpawnEggs.item(CreatureFeature.astroWolf) }

    override fun models(blocks: BlockModelGenerators, items: ItemModelGenerators) {
        SpawnEggs.tint(items, ALIEN_VILLAGER.get(), 0x6791b5, 12422002)
        SpawnEggs.tint(items, ASTRO_WOLF.get(), 0x000000, 0x800000)
    }
}
