package host.bisquit.foundation.content.gs.solar

import host.bisquit.foundation.core.registry.ContentModule
import host.bisquit.foundation.core.registry.ToolLevel
import host.bisquit.foundation.fixture.GeyserBlock
import host.bisquit.foundation.fixture.GeyserKind
import net.minecraft.world.level.block.sounds.BlockSoundSets
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.MapColor

object TritonContent : ContentModule("gs_triton") {
    val TRITON_GRUNT = block("triton_grunt", Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val TRITON_SUBGRUNT = block("triton_subgrunt", Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val TRITON_STONE = block("triton_stone", Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val TRITON_GEYSER = block("triton_geyser") { GeyserBlock(Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops(), GeyserKind.TRITON) }.pickaxe(ToolLevel.IRON)
    val TRITON_GEYSER_2 = block("triton_geyser_2") { GeyserBlock(Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(BlockSoundSets.STONE).requiresCorrectToolForDrops(), GeyserKind.TRITON_JET) }.pickaxe(ToolLevel.IRON)
}
