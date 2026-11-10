package host.bisquit.space.content.gs.solar

import host.bisquit.space.core.registry.ContentModule
import host.bisquit.space.core.registry.ToolLevel
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.MapColor

object CeresContent : ContentModule("gs_ceres") {
    val CERES_GRUNT = block("ceres_grunt", Properties.of().mapColor(MapColor.STONE).strength(3f, 3f).sound(SoundType.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val CERES_SUBGRUNT = block("ceres_subgrunt", Properties.of().mapColor(MapColor.STONE).strength(3f, 3f).sound(SoundType.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val CERES_DOLOMITE_ORE = block("ceres_dolomite_ore") { SolarDropBlock(Properties.of().mapColor(MapColor.STONE).strength(3f, 3f).sound(SoundType.STONE).requiresCorrectToolForDrops(), "bisquitspace:dolomite_crystal", fortune = true) }.drops(solarDrops).pickaxe(ToolLevel.IRON)
    val CERES_METEORICIRON_ORE = block("ceres_meteoriciron_ore") { SolarDropBlock(Properties.of().mapColor(MapColor.STONE).strength(3f, 3f).sound(SoundType.STONE).requiresCorrectToolForDrops(), "bisquitspace:raw_meteoric_iron", bonus = 1, fortune = true) }.drops(solarDrops).pickaxe(ToolLevel.IRON)
    val CERES_DUNGEON_TOP = block("ceres_dungeon_top", Properties.of().mapColor(MapColor.STONE).strength(3f, 3f).sound(SoundType.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val CERES_DUNGEON_FLOOR = block("ceres_dungeon_floor", Properties.of().mapColor(MapColor.STONE).strength(3f, 3f).sound(SoundType.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val CERES_BRICKS = block("ceres_bricks", Properties.of().mapColor(MapColor.STONE).strength(1f, 1f).sound(SoundType.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.DIAMOND)
    val CERES_TREASURE_CHEST = block("ceres_treasure_chest") { SolarTreasureChest(Properties.of().mapColor(MapColor.STONE).strength(100000f, 100000f).sound(SoundType.STONE).noOcclusion()) }
    val CERES_BOSS_SPAWNER = block("ceres_boss_spawner", tab = null, blockItem = null) { SolarBossSpawner(Properties.of().mapColor(MapColor.STONE).strength(1000000f, 200000f).sound(SoundType.STONE).noCollission().noOcclusion()) }.dropsNothing()
}
