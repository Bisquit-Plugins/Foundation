package host.bisquit.space.content.gs.exo

import host.bisquit.space.BisquitSpace
import host.bisquit.space.core.registry.ContentModule
import net.minecraft.core.registries.BuiltInRegistries
import java.util.function.Supplier
import net.minecraft.world.level.block.Block
import host.bisquit.space.core.registry.BlockEntry
import host.bisquit.space.core.registry.ToolLevel
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.RotatedPillarBlock
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.MapColor

/** Alpha Centauri system: the planet Proxima B. */
object Centauri : ContentModule("gs_exo_centauri") {
    val SURFACE = terrain("surface")
    val SUBSURFACE = terrain("subsurface")
    val STONE = terrain("stone")
    val ICE_SURFACE = terrain("ice_surface")
    val ASH_ROCK = terrain("ash_rock")
    val GOLD_ORE = terrain("gold_ore")
    val TIN_ORE = terrain("tin_ore")
    val COPPER_ORE = terrain("copper_ore")
    val COAL_ORE = terrain("coal_ore").drops(host.bisquit.space.content.core.blocks.mineralDrop { Items.COAL })
    val SILICON_ORE = terrain("silicon_ore").drops(host.bisquit.space.content.core.blocks.mineralDrop(RAW_SILICON))
    val DIAMOND_ORE = terrain("diamond_ore").drops(host.bisquit.space.content.core.blocks.mineralDrop { Items.DIAMOND })
    val ROCKY_SURFACE = terrain("rocky_surface")
    val MUSHROOM_SKIN = terrain("mushroom_skin")
    val MUSHROOM_GEYSER = block("proxima_b_mushroom_geyser") { host.bisquit.space.fixture.GeyserBlock(rockProperties(3f, 3f), host.bisquit.space.fixture.GeyserKind.MUSHROOM) }.pickaxe(ToolLevel.IRON)
    val MUD: BlockEntry<Block> = terrain("mud")

    val BURNT_LOG = block("proxima_b_log_1") { RotatedPillarBlock(logProperties()) }.log(ToolLevel.IRON)
    val FROZEN_LOG = block("proxima_b_log_2") { RotatedPillarBlock(logProperties()) }.log(ToolLevel.IRON)
    val MUSHROOM_LOG = block("proxima_b_mushroom_log") { RotatedPillarBlock(logProperties()) }.log(ToolLevel.IRON)

    val GRASS: BlockEntry<ExoGrassBlock> = block("proxima_b_grass") {
        ExoGrassBlock(MUD, TALLGRASS_2, null, Properties.of().mapColor(MapColor.GRASS).strength(0.8f).sound(SoundType.GRAVEL).randomTicks())
    }.shovel().drops(host.bisquit.space.content.core.blocks.mineralDrop(MUD))
    private val soil = soilOf(GRASS)
    private val grassSoil = soilOf(GRASS, Supplier { BuiltInRegistries.BLOCK.get(BisquitSpace.id("proxima_b_surface")) })
    val TALLGRASS = block("proxima_b_tallgrass") { ExoPlantBlock(grassSoil, plantProperties().replaceable()) }.dropsNothing()
    val TALLGRASS_2: BlockEntry<ExoPlantBlock> = block("proxima_b_tallgrass_2") { ExoPlantBlock(soil, plantProperties().replaceable()) }.dropsNothing()

    private fun terrain(name: String) = block("proxima_b_$name", rockProperties(3f, 3f)).pickaxe(ToolLevel.IRON)
}
