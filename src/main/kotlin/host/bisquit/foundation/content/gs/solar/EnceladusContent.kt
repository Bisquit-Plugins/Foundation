package host.bisquit.foundation.content.gs.solar

import host.bisquit.foundation.core.registry.ContentModule
import host.bisquit.foundation.core.registry.ToolLevel
import host.bisquit.foundation.fixture.EnceladusCrystalBlock
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.MapColor

object EnceladusContent : ContentModule("gs_enceladus") {
    val ENCELADUS_SNOW = block("enceladus_snow", Properties.of().mapColor(MapColor.STONE).strength(0.2f,
        3f).sound(SoundType.STONE).requiresCorrectToolForDrops()).shovel(ToolLevel.STONE)
    val ENCELADUS_GRUNT = block("enceladus_grunt", Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(SoundType.STONE).requiresCorrectToolForDrops()).pickaxe(ToolLevel.IRON)
    val ENCELADUS_COAL_ORE = block("enceladus_coal_ore") { SolarDropBlock(Properties.of().mapColor(MapColor.STONE).strength(3f,
        3f).sound(SoundType.STONE).requiresCorrectToolForDrops(), "minecraft:coal", base = 5, randomBonus = 1) }.drops(solarDrops).pickaxe(ToolLevel.IRON)
    val ENCELADUS_CRYSTAL = block("enceladus_crystal") { EnceladusCrystalBlock(Properties.of().mapColor(MapColor.NONE).strength(1f,
        2f).sound(SoundType.GLASS).noOcclusion().lightLevel { 15 }) }.drops(solarDrops)
}
