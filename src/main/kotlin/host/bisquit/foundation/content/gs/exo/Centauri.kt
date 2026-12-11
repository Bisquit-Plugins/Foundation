package host.bisquit.foundation.content.gs.exo

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.core.blocks.mineralDrop
import host.bisquit.foundation.content.core.items.dropsRaw
import host.bisquit.foundation.core.registry.BlockEntry
import host.bisquit.foundation.core.registry.ContentModule
import host.bisquit.foundation.core.registry.ToolLevel
import host.bisquit.foundation.fixture.GeyserBlock
import host.bisquit.foundation.fixture.GeyserKind
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.RotatedPillarBlock
import net.minecraft.world.level.block.sounds.BlockSoundSets
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.MapColor
import java.util.function.Supplier

/** Alpha Centauri system: the planet Proxima B. */
object Centauri : ContentModule("gs_exo_centauri") {
    val SURFACE = terrain("surface")
    val SUBSURFACE = terrain("subsurface")
    val STONE = terrain("stone")
    val ICE_SURFACE = terrain("ice_surface")
    val ASH_ROCK = terrain("ash_rock")
    val GOLD_ORE = terrain("gold_ore").dropsRaw()
    val TIN_ORE = terrain("tin_ore").dropsRaw()
    val COPPER_ORE = terrain("copper_ore").dropsRaw()
    val COAL_ORE = terrain("coal_ore").drops(mineralDrop { Items.COAL })
    val SILICON_ORE = terrain("silicon_ore").drops(mineralDrop(RAW_SILICON))
    val DIAMOND_ORE = terrain("diamond_ore").drops(mineralDrop { Items.DIAMOND })
    val ROCKY_SURFACE = terrain("rocky_surface")
    val MUSHROOM_SKIN = terrain("mushroom_skin")
    val MUSHROOM_GEYSER = block("proxima_b_mushroom_geyser") { GeyserBlock(rockProperties(3f, 3f), GeyserKind.MUSHROOM) }.pickaxe(ToolLevel.IRON)
    val MUD: BlockEntry<Block> = terrain("mud")

    val BURNT_LOG = block("proxima_b_log_1") { RotatedPillarBlock(logProperties()) }.log(ToolLevel.IRON)
    val FROZEN_LOG = block("proxima_b_log_2") { RotatedPillarBlock(logProperties()) }.log(ToolLevel.IRON)
    val MUSHROOM_LOG = block("proxima_b_mushroom_log") { RotatedPillarBlock(logProperties()) }.log(ToolLevel.IRON)

    val GRASS: BlockEntry<ExoGrassBlock> = block("proxima_b_grass") {
        ExoGrassBlock(MUD, TALLGRASS_2, null, Properties.of().mapColor(MapColor.GRASS).strength(0.8f).sound(BlockSoundSets.GRAVEL).randomTicks())
    }.shovel().drops(host.bisquit.foundation.content.core.blocks.mineralDrop(MUD))
    private val soil = soilOf(GRASS)
    private val grassSoil = soilOf(GRASS, Supplier { BuiltInRegistries.BLOCK.getValue(Foundation.id("proxima_b_surface")) })
    val TALLGRASS = block("proxima_b_tallgrass") { ExoPlantBlock(grassSoil, plantProperties().replaceable()) }.dropsNothing()
    val TALLGRASS_2: BlockEntry<ExoPlantBlock> = block("proxima_b_tallgrass_2") { ExoPlantBlock(soil, plantProperties().replaceable()) }.dropsNothing()

    private fun terrain(name: String) = block("proxima_b_$name", rockProperties(3f, 3f)).pickaxe(ToolLevel.IRON)
}
