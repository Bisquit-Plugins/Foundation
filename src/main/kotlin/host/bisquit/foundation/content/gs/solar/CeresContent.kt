package host.bisquit.foundation.content.gs.solar

import host.bisquit.foundation.core.registry.ContentModule
import host.bisquit.foundation.core.registry.ToolLevel
import host.bisquit.foundation.dungeon.DungeonChestBlock
import host.bisquit.foundation.dungeon.DungeonSpawnerBlock
import host.bisquit.foundation.dungeon.DungeonTier
import net.minecraft.world.level.block.sounds.BlockSoundSets
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.MapColor

object CeresContent : ContentModule("gs_ceres") {
    val CERES_GRUNT = block("ceres_grunt", Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val CERES_SUBGRUNT = block("ceres_subgrunt", Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val CERES_DOLOMITE_ORE = block("ceres_dolomite_ore") { SolarDropBlock(Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops(), "foundation:dolomite_crystal", fortune = true) }.drops(solarDrops).pickaxe(ToolLevel.IRON)
    val CERES_METEORICIRON_ORE = block("ceres_meteoriciron_ore") { SolarDropBlock(Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops(), "foundation:raw_meteoric_iron", bonus = 1,
        fortune = true) }.drops(solarDrops).pickaxe(ToolLevel.IRON)
    val CERES_DUNGEON_TOP = block("ceres_dungeon_top", Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val CERES_DUNGEON_FLOOR = block("ceres_dungeon_floor", Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val CERES_BRICKS = block("ceres_bricks", Properties.of().mapColor(MapColor.STONE).strength(1f,
        1f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.DIAMOND)
    val CERES_TREASURE_CHEST = block("ceres_treasure_chest") { DungeonChestBlock(DungeonTier.CERES) }
    val CERES_BOSS_SPAWNER = block("ceres_boss_spawner", tab = null, blockItem = null) { DungeonSpawnerBlock(DungeonTier.CERES) }.dropsNothing()
}
