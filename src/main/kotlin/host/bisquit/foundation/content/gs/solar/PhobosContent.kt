package host.bisquit.foundation.content.gs.solar

import host.bisquit.foundation.content.core.items.dropsRaw
import host.bisquit.foundation.core.registry.ContentModule
import host.bisquit.foundation.core.registry.ToolLevel
import net.minecraft.world.level.block.sounds.BlockSoundSets
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.MapColor

object PhobosContent : ContentModule("gs_phobos") {
    val PHOBOS_REGOLITE = block("phobos_regolite", Properties.of().mapColor(MapColor.STONE).strength(2f,
        2f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).shovel(ToolLevel.STONE)
    val PHOBOS_STONE = block("phobos_stone", Properties.of().mapColor(MapColor.STONE).strength(2f,
        2f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val PHOBOS_IRON_ORE = block("phobos_iron_ore") { SolarDropBlock(Properties.of().mapColor(MapColor.STONE).strength(2f,
        2f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops(), "foundation:iron_shard", fortune = true) }.drops(solarDrops).pickaxe(ToolLevel.IRON)
    val PHOBOS_METEORICIRON_ORE = block("phobos_meteoriciron_ore") { SolarDropBlock(Properties.of().mapColor(MapColor.STONE).strength(2f,
        2f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops(), "foundation:raw_meteoric_iron",
        fortune = true) }.drops(solarDrops).pickaxe(ToolLevel.DIAMOND)
    val PHOBOS_NICKEL_ORE = block("phobos_nickel_ore", Properties.of().mapColor(MapColor.STONE).strength(2f,
        2f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON).dropsRaw()
    val PHOBOS_DESH_ORE = block("phobos_desh_ore") { SolarDropBlock(Properties.of().mapColor(MapColor.STONE).strength(2f,
        2f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops(), "foundation:raw_desh", fortune = true) }.drops(solarDrops).pickaxe(ToolLevel.DIAMOND)
}
