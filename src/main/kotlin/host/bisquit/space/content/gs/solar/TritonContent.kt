package host.bisquit.space.content.gs.solar

import host.bisquit.space.core.registry.ContentModule
import host.bisquit.space.core.registry.ToolLevel
import host.bisquit.space.fixture.GeyserBlock
import host.bisquit.space.fixture.GeyserKind
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.MapColor

object TritonContent : ContentModule("gs_triton") {
    val TRITON_GRUNT = block("triton_grunt", Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(SoundType.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val TRITON_SUBGRUNT = block("triton_subgrunt", Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(SoundType.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val TRITON_STONE = block("triton_stone", Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(SoundType.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val TRITON_GEYSER = block("triton_geyser") { GeyserBlock(Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(SoundType.STONE).requiresCorrectToolForDrops(), GeyserKind.TRITON) }.pickaxe(ToolLevel.IRON)
    val TRITON_GEYSER_2 = block("triton_geyser_2") { GeyserBlock(Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(SoundType.STONE).requiresCorrectToolForDrops(), GeyserKind.TRITON_JET) }.pickaxe(ToolLevel.IRON)
}
