package host.bisquit.foundation.content.mars

import host.bisquit.foundation.content.core.blocks.stairs
import host.bisquit.foundation.content.core.items.dropsRaw
import host.bisquit.foundation.core.registry.ContentModule
import host.bisquit.foundation.core.registry.SpaceRarity
import host.bisquit.foundation.core.registry.Tab
import host.bisquit.foundation.core.registry.ToolLevel
import net.minecraft.world.item.BlockItem
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.StairBlock
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.MapColor

abstract class MarsBlockModule(name: String) : ContentModule(name) {
    protected fun <T : Block> marsBlock(id: String, tab: Tab = Tab.BLOCKS, factory: () -> T) =
        block(id, tab, { block, properties -> BlockItem(block, properties.rarity(SpaceRarity.SPACE)) }, factory)

    protected fun marsBlock(id: String, properties: Properties) = marsBlock(id) { Block(properties) }
}

object MarsTerrain : MarsBlockModule("mars_terrain") {
    private fun rock() = Properties.of().mapColor(MapColor.COLOR_RED).strength(2.2f).requiresCorrectToolForDrops()
    val COPPER_ORE = marsBlock("mars_copper_ore", rock()).pickaxe(ToolLevel.STONE).dropsRaw()
    val TIN_ORE = marsBlock("mars_tin_ore", rock()).pickaxe(ToolLevel.STONE).dropsRaw()
    val DESH_ORE = marsBlock("mars_desh_ore") { DeshOreBlock(rock()) }.pickaxe(ToolLevel.DIAMOND).dropsOther(MarsItems.RAW_DESH)
    val IRON_ORE = marsBlock("mars_iron_ore", rock()).pickaxe(ToolLevel.STONE).dropsRaw()
    val COBBLESTONE = marsBlock("mars_cobblestone", rock()).pickaxe()
    val SURFACE = marsBlock("mars_fine_regolith", Properties.of().mapColor(MapColor.DIRT).strength(2.2f).requiresCorrectToolForDrops()).shovel()
    val MIDDLE = marsBlock("mars_regolith", Properties.of().mapColor(MapColor.COLOR_RED).strength(2.2f).requiresCorrectToolForDrops()).shovel()
    val DUNGEON_BRICK = marsBlock("mars_dungeon_brick", Properties.of().mapColor(MapColor.COLOR_GREEN).strength(4f,
        40f).requiresCorrectToolForDrops()).pickaxe(ToolLevel.DIAMOND)
    val DESH_BLOCK = marsBlock("desh_block", Properties.of().mapColor(MapColor.COLOR_RED).strength(2.2f, 60f).requiresCorrectToolForDrops()).pickaxe()
    val STONE = marsBlock("mars_stone") { MarsStoneBlock(rock()) }.pickaxe(ToolLevel.STONE).dropsOther(COBBLESTONE)
    val COBBLESTONE_STAIRS = marsBlock("mars_cobblestone_stairs") { StairBlock(COBBLESTONE.get().defaultBlockState(),
        Properties.of().mapColor(MapColor.COLOR_RED).strength(1.5f, 2.2f).requiresCorrectToolForDrops()) }.pickaxe().stairs()
    val BRICK_STAIRS = marsBlock("mars_dungeon_brick_stairs") { StairBlock(DUNGEON_BRICK.get().defaultBlockState(),
        Properties.of().mapColor(MapColor.COLOR_GREEN).strength(4f, 2.2f).requiresCorrectToolForDrops()) }.pickaxe().stairs()
}

val marsModules: List<ContentModule> = listOf(MarsTerrain, MarsItems, MarsBlocks)
