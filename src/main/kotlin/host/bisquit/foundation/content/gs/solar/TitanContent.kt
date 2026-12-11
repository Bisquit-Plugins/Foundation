package host.bisquit.foundation.content.gs.solar

import host.bisquit.foundation.core.registry.ContentModule
import host.bisquit.foundation.core.registry.ToolLevel
import net.minecraft.world.level.block.sounds.BlockSoundSets
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.MapColor

object TitanContent : ContentModule("gs_titan") {
    val TITAN_GRUNT = block("titan_grunt", Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val TITAN_SUBGRUNT = block("titan_subgrunt", Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val TITAN_STONE = block("titan_stone", Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val TITAN_SAPPHIRE_ORE = block("titan_sapphire_ore") { SolarDropBlock(Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops(), "foundation:lunar_sapphire", bonus = 2, fortune = true,
        randomBonus = 2) }.drops(solarDrops).pickaxe(ToolLevel.IRON)
    val TITAN_EMERALD_ORE = block("titan_emerald_ore") { SolarDropBlock(Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops(), "minecraft:emerald", fortune = true) }.drops(solarDrops).pickaxe(ToolLevel.IRON)
    val TITAN_DIAMOND_ORE = block("titan_diamond_ore") { SolarDropBlock(Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops(), "minecraft:diamond", fortune = true) }.drops(solarDrops).pickaxe(ToolLevel.IRON)
    val TITAN_COAL_ORE = block("titan_coal_ore") { SolarDropBlock(Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops(), "minecraft:coal", fortune = true) }.drops(solarDrops).pickaxe(ToolLevel.IRON)
    val TITAN_LAPIS_ORE = block("titan_lapis_ore") { SolarDropBlock(Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops(), "minecraft:lapis_lazuli", base = 9, bonus = 2, fortune = true,
        randomBonus = 2) }.drops(solarDrops).pickaxe(ToolLevel.IRON)
    val TITAN_REDSTONE_ORE = block("titan_redstone_ore") { SolarDropBlock(Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops(), "minecraft:redstone", base = 5, bonus = 2, fortune = true,
        randomBonus = 2) }.drops(solarDrops).pickaxe(ToolLevel.IRON)
}
