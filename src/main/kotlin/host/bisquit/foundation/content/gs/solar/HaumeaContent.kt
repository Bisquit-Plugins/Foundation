package host.bisquit.foundation.content.gs.solar

import host.bisquit.foundation.content.core.items.dropsRaw
import host.bisquit.foundation.core.registry.ContentModule
import host.bisquit.foundation.core.registry.ToolLevel
import net.minecraft.world.level.block.sounds.BlockSoundSets
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.MapColor

object HaumeaContent : ContentModule("gs_haumea") {
    val HAUMEA_COBBLESTONE = block("haumea_cobblestone", Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val HAUMEA_GROUND = block("haumea_ground", Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val HAUMEA_STONE = block("haumea_stone") { SolarDropBlock(Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops(), "foundation:haumea_cobblestone") }.drops(solarDrops).pickaxe(ToolLevel.IRON)
    val HAUMEA_ALUMINUM_ORE = block("haumea_aluminum_ore", Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON).dropsRaw()
}
