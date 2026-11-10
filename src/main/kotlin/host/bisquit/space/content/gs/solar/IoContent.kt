package host.bisquit.space.content.gs.solar

import host.bisquit.space.core.registry.ContentModule
import host.bisquit.space.core.registry.ToolLevel
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.MapColor

object IoContent : ContentModule("gs_io") {
    val IO_GRUNT = block("io_grunt", Properties.of().mapColor(MapColor.STONE).strength(3f, 3f).sound(SoundType.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val IO_STONE = block("io_stone", Properties.of().mapColor(MapColor.STONE).strength(3f, 3f).sound(SoundType.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val IO_ASH = block("io_ash") { IoAshBlock(Properties.of().mapColor(MapColor.STONE).strength(3f, 3f).sound(SoundType.STONE).requiresCorrectToolForDrops()) }.pickaxe(ToolLevel.IRON)
    val IO_COPPER_ORE = block("io_copper_ore", Properties.of().mapColor(MapColor.STONE).strength(3f, 3f).sound(SoundType.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val IO_SULFUR_ORE = block("io_sulfur_ore") { SolarDropBlock(Properties.of().mapColor(MapColor.STONE).strength(3f, 3f).sound(SoundType.STONE).requiresCorrectToolForDrops(), "bisquitspace:sulfur") }.drops(solarDrops).pickaxe(ToolLevel.IRON)
    val IO_VOLCANIC_ORE = block("io_volcanic_ore") { SolarDropBlock(Properties.of().mapColor(MapColor.STONE).strength(3f, 3f).sound(SoundType.STONE).requiresCorrectToolForDrops(), "bisquitspace:volcanic_stone") }.drops(solarDrops).pickaxe(ToolLevel.IRON)
    val IO_LAVA_GEYSER = block("io_lava_geyser") { IoGeyserBlock(Properties.of().mapColor(MapColor.STONE).strength(3f, 3f).sound(SoundType.STONE).requiresCorrectToolForDrops(), poison = false) }.pickaxe(ToolLevel.IRON)
    val IO_SULFUR_GEYSER = block("io_sulfur_geyser") { IoGeyserBlock(Properties.of().mapColor(MapColor.STONE).strength(3f, 3f).sound(SoundType.STONE).requiresCorrectToolForDrops(), poison = true) }.pickaxe(ToolLevel.IRON)
    val IO_TOP = block("io_top", Properties.of().mapColor(MapColor.STONE).strength(3f, 3f).sound(SoundType.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val IO_FLOOR = block("io_floor", Properties.of().mapColor(MapColor.STONE).strength(3f, 3f).sound(SoundType.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val IO_DUNGEON_BRICKS = block("io_dungeon_bricks", Properties.of().mapColor(MapColor.STONE).strength(3f, 3f).sound(SoundType.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val IO_BRICKS = block("io_bricks", Properties.of().mapColor(MapColor.STONE).strength(1f, 1f).sound(SoundType.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.DIAMOND)
    val IO_TREASURE_CHEST = block("io_treasure_chest") { SolarTreasureChest(Properties.of().mapColor(MapColor.STONE).strength(100000f, 100000f).sound(SoundType.STONE).noOcclusion()) }
    val IO_BOSS_SPAWNER = block("io_boss_spawner", tab = null, blockItem = null) { SolarBossSpawner(Properties.of().mapColor(MapColor.STONE).strength(1000000f, 200000f).sound(SoundType.STONE).noCollission().noOcclusion()) }.dropsNothing()
}
