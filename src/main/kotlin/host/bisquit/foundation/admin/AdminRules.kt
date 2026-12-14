package host.bisquit.foundation.admin

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.mob.MobEntities
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.util.random.Weighted
import net.minecraft.util.valueproviders.ConstantInt
import net.minecraft.world.entity.MobCategory
import net.minecraft.world.level.biome.MobSpawnSettings
import net.neoforged.neoforge.event.level.BlockDropsEvent
import net.neoforged.neoforge.event.level.LevelEvent

internal object AdminRules {
    fun onDrops(event: BlockDropsEvent) {
        if (!AdminConfig.quickMode.get() || BuiltInRegistries.BLOCK.getKey(event.state.block) != Foundation.id("silicon_ore")) return
        event.drops.firstOrNull { BuiltInRegistries.ITEM.getKey(it.item.item) == Foundation.id("raw_silicon") }?.item?.grow(1)
    }

    fun onSpawns(event: LevelEvent.PotentialSpawns) {
        if (!AdminConfig.challenge(2) || event.mobCategory != MobCategory.MONSTER ||
            event.level.getBiome(event.pos).unwrapKey().orElse(null)?.identifier() != Foundation.id("asteroids")) return
        if (event.spawnerDataList.none { it.value().type == MobEntities.EVOLVED_ENDERMAN.get() })
            event.addSpawnerData(Weighted(MobSpawnSettings.SpawnerData(MobEntities.EVOLVED_ENDERMAN.get(), ConstantInt.of(1)), 250))
    }
}
