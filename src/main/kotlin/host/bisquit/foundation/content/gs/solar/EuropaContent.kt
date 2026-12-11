package host.bisquit.foundation.content.gs.solar

import host.bisquit.foundation.content.core.items.dropsRaw
import host.bisquit.foundation.core.registry.ContentModule
import host.bisquit.foundation.core.registry.ToolLevel
import host.bisquit.foundation.fixture.GeyserBlock
import host.bisquit.foundation.fixture.GeyserKind
import net.minecraft.world.level.block.sounds.BlockSoundSets
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.MapColor

object EuropaContent : ContentModule("gs_europa") {
    val EUROPA_GRUNT = block("europa_grunt", Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val EUROPA_STONE = block("europa_stone", Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val EUROPA_BROWN_ICE = block("europa_brown_ice", Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops().friction(0.8f)).pickaxe(ToolLevel.IRON)
    val EUROPA_EMERALD_ORE = block("europa_emerald_ore") { SolarDropBlock(Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops(), "minecraft:emerald") }.drops(solarDrops).pickaxe(ToolLevel.IRON)
    val EUROPA_SILICON_ORE = block("europa_silicon_ore") { SolarDropBlock(Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops(), "foundation:raw_silicon") }.drops(solarDrops).pickaxe(ToolLevel.IRON)
    val EUROPA_ALUMINUM_ORE = block("europa_aluminum_ore", Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON).dropsRaw()
    val EUROPA_SURFACE_ICE_2 = block("europa_surface_ice_2", Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val EUROPA_GEYSER = block("europa_geyser") { GeyserBlock(Properties.of().mapColor(MapColor.GRASS).strength(0.5f, 0.5f).sound(BlockSoundSets.GLASS),
        GeyserKind.EUROPA) }
    val EUROPA_UWGEYSER = block("europa_uwgeyser") { GeyserBlock(Properties.of().mapColor(MapColor.GRASS).strength(0.5f, 0.5f).sound(BlockSoundSets.GLASS),
        GeyserKind.EUROPA_UNDERWATER) }
}
