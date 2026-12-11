package host.bisquit.foundation.content.gs.solar

import host.bisquit.foundation.content.core.items.dropsRaw
import host.bisquit.foundation.core.registry.ContentModule
import host.bisquit.foundation.core.registry.ToolLevel
import host.bisquit.foundation.dungeon.DungeonChestBlock
import host.bisquit.foundation.dungeon.DungeonSpawnerBlock
import host.bisquit.foundation.dungeon.DungeonTier
import host.bisquit.foundation.fixture.GeyserBlock
import host.bisquit.foundation.fixture.GeyserKind
import net.minecraft.world.level.block.sounds.BlockSoundSets
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.MapColor

object IoContent : ContentModule("gs_io") {
    val IO_GRUNT = block("io_grunt", Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val IO_STONE = block("io_stone", Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val IO_ASH = block("io_ash") { IoAshBlock(Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()) }.pickaxe(ToolLevel.IRON)
    val IO_COPPER_ORE = block("io_copper_ore", Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON).dropsRaw()
    val IO_SULFUR_ORE = block("io_sulfur_ore") { SolarDropBlock(Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops(), "foundation:sulfur") }.drops(solarDrops).pickaxe(ToolLevel.IRON)
    val IO_VOLCANIC_ORE = block("io_volcanic_ore") { SolarDropBlock(Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops(), "foundation:volcanic_stone") }.drops(solarDrops).pickaxe(ToolLevel.IRON)
    val IO_LAVA_GEYSER = block("io_lava_geyser") { GeyserBlock(Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops(), GeyserKind.IO_LAVA) }.pickaxe(ToolLevel.IRON)
    val IO_SULFUR_GEYSER = block("io_sulfur_geyser") { GeyserBlock(Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops(), GeyserKind.IO_SULFUR) }.pickaxe(ToolLevel.IRON)
    val IO_TOP = block("io_top", Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val IO_FLOOR = block("io_floor", Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val IO_DUNGEON_BRICKS = block("io_dungeon_bricks", Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val IO_BRICKS = block("io_bricks", Properties.of().mapColor(MapColor.STONE).strength(1f,
        1f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.DIAMOND)
    val IO_TREASURE_CHEST = block("io_treasure_chest") { DungeonChestBlock(DungeonTier.IO) }
    val IO_BOSS_SPAWNER = block("io_boss_spawner", tab = null, blockItem = null) { DungeonSpawnerBlock(DungeonTier.IO) }.dropsNothing()
}
