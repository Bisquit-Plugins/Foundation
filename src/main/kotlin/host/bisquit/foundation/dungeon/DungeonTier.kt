package host.bisquit.foundation.dungeon

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.registry.ModSounds
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.world.level.storage.loot.LootTable
import net.minecraft.world.phys.AABB

enum class DungeonTier(
    val spawnerId: String,
    val chestId: String,
    val bossId: String,
    val keyId: String,
    val texture: String,
) {
    MOON("boss_spawner", "tier_1_treasure_chest", "evolved_skeleton_boss", "tier_1_dungeon_key", "treasure"),
    MARS("mars_boss_spawner", "tier_2_treasure_chest", "evolved_creeper_boss", "tier_2_dungeon_key", "treasure_planets"),
    VENUS("venus_boss_spawner", "tier_3_treasure_chest", "spider_queen", "tier_3_dungeon_key", "treasure_venus"),
    CERES("ceres_boss_spawner", "ceres_treasure_chest", "blaze_boss", "dungeon_key_tier_4", "treasure_ceres"),
    IO("io_boss_spawner", "io_treasure_chest", "ghast_boss", "dungeon_key_tier_5", "treasure_io");

    val number get() = ordinal + 1
    val bossType get() = BuiltInRegistries.ENTITY_TYPE.getValue(Foundation.id(bossId))
    val key get() = BuiltInRegistries.ITEM.getValue(Foundation.id(keyId))
    val spawnerBlock get() = BuiltInRegistries.BLOCK.getValue(Foundation.id(spawnerId))
    val chestBlock get() = BuiltInRegistries.BLOCK.getValue(Foundation.id(chestId))
    val spawnSound get() = if (this == MOON) null else ModSounds.AMBIENCE_SCARYSCAPE.get()
    val lootTable: ResourceKey<LootTable> get() = ResourceKey.create(Registries.LOOT_TABLE, Foundation.id("chests/dungeon_tier_$number"))

    /** Hand-placed spawners use 15-block search bounds. */
    fun defaultRoom(pos: BlockPos) = AABB(
        pos.x - 15.0, pos.y - 15.0, pos.z - 15.0,
        pos.x + 15.0, pos.y + 15.0, pos.z + 15.0,
    )
}
