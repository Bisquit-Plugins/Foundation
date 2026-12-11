package host.bisquit.foundation.content.gs.solar

import host.bisquit.foundation.content.core.items.dropsRaw
import host.bisquit.foundation.core.registry.ContentModule
import host.bisquit.foundation.core.registry.ToolLevel
import net.minecraft.world.level.block.sounds.BlockSoundSets
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.MapColor

object GanymedeContent : ContentModule("gs_ganymede") {
    val GANYMEDE_GRUNT = block("ganymede_grunt", Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val GANYMEDE_STONE = block("ganymede_stone", Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val GANYMEDE_MAGNESIUM_ORE = block("ganymede_magnesium_ore", Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON).dropsRaw()
    val GANYMEDE_TITANIUM_ORE = block("ganymede_titanium_ore") { SolarDropBlock(Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops(), "foundation:titanium_shard") }.drops(solarDrops).pickaxe(ToolLevel.IRON)
}
