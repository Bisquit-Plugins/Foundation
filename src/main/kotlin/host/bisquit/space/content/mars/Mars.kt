package host.bisquit.space.content.mars

import host.bisquit.space.core.registry.ContentModule
import host.bisquit.space.core.registry.ToolLevel
import net.minecraft.world.item.Item
import net.minecraft.world.level.block.StairBlock
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.MapColor

object MarsTerrain : ContentModule("mars_terrain") {
    private fun rock() = Properties.of().mapColor(MapColor.COLOR_RED).strength(2.2f).requiresCorrectToolForDrops()
    val RAW_DESH = item("raw_desh")
    val DESH_STICK = item("desh_stick")
    val DESH_INGOT = item("desh_ingot")
    val HEAVY_DUTY_PLATE_T2 = item("heavy_duty_plate_t2")
    val SLIMELING_CARGO = item("slimeling_cargo")
    val COMPRESSED_DESH = item("compressed_desh")
    val FLUID_MANIPULATOR = item("fluid_manipulator")
    val CARBON_FRAGMENTS = item("carbon_fragments")
    val DUNGEON_KEY = item("tier_2_dungeon_key", Item.Properties().stacksTo(1))
    val SLUDGE_BUCKET = item("bacterial_sludge_bucket", Item.Properties().stacksTo(1))

    val COPPER_ORE = block("mars_copper_ore", rock()).pickaxe(ToolLevel.STONE)
    val TIN_ORE = block("mars_tin_ore", rock()).pickaxe(ToolLevel.STONE)
    val DESH_ORE = block("mars_desh_ore", rock()).pickaxe(ToolLevel.DIAMOND).dropsOre(RAW_DESH)
    val IRON_ORE = block("mars_iron_ore", rock()).pickaxe(ToolLevel.STONE)
    val COBBLESTONE = block("mars_cobblestone", rock()).pickaxe()
    val SURFACE = block("mars_fine_regolith", Properties.of().mapColor(MapColor.DIRT).strength(2.2f).requiresCorrectToolForDrops()).shovel()
    val MIDDLE = block("mars_regolith", Properties.of().mapColor(MapColor.COLOR_RED).strength(2.2f).requiresCorrectToolForDrops()).shovel()
    val DUNGEON_BRICK = block("mars_dungeon_brick", Properties.of().mapColor(MapColor.COLOR_GREEN).strength(4f, 40f).requiresCorrectToolForDrops()).pickaxe(ToolLevel.DIAMOND)
    val DESH_BLOCK = block("desh_block", Properties.of().mapColor(MapColor.COLOR_RED).strength(2.2f, 60f).requiresCorrectToolForDrops()).pickaxe()
    val STONE = block("mars_stone", rock()).pickaxe(ToolLevel.STONE).dropsOther(COBBLESTONE)
    val COBBLESTONE_STAIRS = block("mars_cobblestone_stairs") { StairBlock(COBBLESTONE.get().defaultBlockState(), Properties.of().mapColor(MapColor.COLOR_RED).strength(1.5f).requiresCorrectToolForDrops()) }.pickaxe()
    val BRICK_STAIRS = block("mars_dungeon_brick_stairs") { StairBlock(DUNGEON_BRICK.get().defaultBlockState(), Properties.of().mapColor(MapColor.COLOR_GREEN).strength(4f, 40f).requiresCorrectToolForDrops()) }.pickaxe(ToolLevel.DIAMOND)
}

val marsModules: List<ContentModule> = listOf(MarsTerrain)
