package host.bisquit.foundation.content.mars

import host.bisquit.foundation.content.core.blocks.decorationLadder
import host.bisquit.foundation.content.core.blocks.decorationShapes
import host.bisquit.foundation.content.core.blocks.ladder
import host.bisquit.foundation.content.core.blocks.ladderOf
import host.bisquit.foundation.content.core.blocks.shapeId
import host.bisquit.foundation.content.core.blocks.slab
import host.bisquit.foundation.content.core.blocks.slabOf
import host.bisquit.foundation.content.core.blocks.stairs
import host.bisquit.foundation.content.core.blocks.stairsOf
import host.bisquit.foundation.content.core.blocks.wall
import host.bisquit.foundation.content.core.blocks.wallOf
import host.bisquit.foundation.content.core.items.dropsRaw
import host.bisquit.foundation.core.registry.ContentModule
import host.bisquit.foundation.core.registry.SpaceRarity
import host.bisquit.foundation.core.registry.Tab
import host.bisquit.foundation.core.registry.ToolLevel
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.core.blocks.simpleBlock
import net.minecraft.advancements.triggers.InventoryChangeTrigger
import net.minecraft.client.data.models.BlockModelGenerators
import net.minecraft.client.data.models.ItemModelGenerators
import net.minecraft.core.registries.Registries
import net.minecraft.data.recipes.RecipeCategory
import net.minecraft.data.recipes.RecipeOutput
import net.minecraft.data.recipes.ShapedRecipeBuilder
import net.minecraft.resources.Identifier
import net.minecraft.tags.TagKey
import net.minecraft.world.item.BlockItem
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.StairBlock
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.MapColor
import net.neoforged.neoforge.common.Tags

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

    val DESH_DECORATION_BLOCKS = (1..2).map {
        marsBlock("desh_decoration_block_$it", Properties.of().mapColor(MapColor.COLOR_BLACK).strength(2.2f, 60f).requiresCorrectToolForDrops()).pickaxe()
    }
    val DESH_DECORATION_SHAPES = DESH_DECORATION_BLOCKS.associateWith { base ->
        listOf(
            marsBlock(base.shapeId("slab")) { slabOf(base) }.pickaxe().slab(),
            marsBlock(base.shapeId("stairs")) { stairsOf(base) }.pickaxe().stairs(),
            marsBlock(base.shapeId("wall")) { wallOf(base) }.pickaxe().wall(),
        )
    }

    val DESH_DECORATION_LADDER = marsBlock("desh_decoration_ladder") { ladderOf(DESH_DECORATION_BLOCKS[0]) }.pickaxe().ladder()

    private val deshRecipePatterns = listOf(listOf("XX ", "XXY"), listOf("XX ", "XX ", " Y "))

    override fun recipes(output: RecipeOutput) {
        DESH_DECORATION_BLOCKS.zip(deshRecipePatterns).forEach { (base, pattern) ->
            ShapedRecipeBuilder.shaped(output.lookup(Registries.ITEM), RecipeCategory.BUILDING_BLOCKS, base, 4)
                .define('X', Tags.Items.STONES).define('Y', TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", "plates/desh")))
                .apply { pattern.forEach(::pattern) }
                .unlockedBy("has_desh", InventoryChangeTrigger.TriggerInstance.hasItems(MarsItems.COMPRESSED_DESH)).save(output)
        }
        DESH_DECORATION_SHAPES.forEach { (base, shapes) -> output.decorationShapes(base, *shapes.toTypedArray()) }
        output.decorationLadder(DESH_DECORATION_LADDER, *DESH_DECORATION_BLOCKS.toTypedArray())
    }

    override fun models(blocks: BlockModelGenerators, items: ItemModelGenerators) {
        DESH_DECORATION_SHAPES.forEach { (base, shapes) ->
            val model = Foundation.id("block/${base.id.path}")
            blocks.simpleBlock(base.get(), model)
            blocks.registerSimpleItemModel(base.get(), model)
            blocks.decorationShapes(model, *shapes.toTypedArray())
        }
        blocks.decorationLadder(DESH_DECORATION_LADDER)
    }
}

val marsModules: List<ContentModule> = listOf(MarsTerrain, MarsItems, MarsBlocks)
