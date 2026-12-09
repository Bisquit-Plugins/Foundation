package host.bisquit.foundation.content.core.blocks

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.core.items.dropsRaw
import host.bisquit.foundation.core.registry.BlockEntry
import host.bisquit.foundation.core.registry.ContentModule
import host.bisquit.foundation.core.registry.Drops
import host.bisquit.foundation.core.registry.SpaceRarity
import host.bisquit.foundation.core.registry.Tab
import host.bisquit.foundation.core.registry.ToolLevel
import host.bisquit.foundation.fixture.FallenMeteorBlock
import host.bisquit.foundation.fixture.GratingBlock
import host.bisquit.foundation.fixture.LightingPanelBlock
import host.bisquit.foundation.fixture.LightingPanelItem
import host.bisquit.foundation.fixture.VacuumGlassBlock
import host.bisquit.foundation.utility.ConcealedRedstoneBlock
import host.bisquit.foundation.utility.ConcealedRepeaterBlock
import host.bisquit.foundation.utility.PlayerDetectorBlock
import net.minecraft.client.data.models.BlockModelGenerators
import net.minecraft.client.data.models.ItemModelGenerators
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.data.recipes.RecipeOutput
import net.minecraft.util.RandomSource
import net.minecraft.util.valueproviders.UniformInt
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.Item
import net.minecraft.world.item.StandingAndWallBlockItem
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.DropExperienceBlock
import net.minecraft.world.level.block.SlabBlock
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.StairBlock
import net.minecraft.world.level.block.TorchBlock
import net.minecraft.world.level.block.WallBlock
import net.minecraft.world.level.block.WallTorchBlock
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.material.MapColor
import net.minecraft.world.level.material.PushReaction
import java.util.function.Supplier

val coreBlockModules: List<ContentModule> = listOf(CoreBlocks, MoonBlocks, CoreMachines, CoreTechnical, DecorationSealables)

/** Block items share the blue Space rarity, including custom block item classes. */
abstract class GalacticraftBlocks(name: String) : ContentModule(name) {
    protected fun <T : Block> spaceBlock(
        id: String, tab: Tab? = Tab.BLOCKS, blockItem: ((T, Item.Properties) -> BlockItem)? = ::BlockItem, factory: () -> T,
    ) = block(id, tab, blockItem?.let { create -> { block, properties -> create(block, properties.rarity(SpaceRarity.SPACE)) } }, factory)

    protected fun spaceBlock(id: String, properties: Properties, tab: Tab? = Tab.BLOCKS) = spaceBlock(id, tab) { Block(properties) }
}

/** An item owned by another group, looked up by id when it is first needed. */
internal fun foreignItem(id: String) = Supplier<Item> { BuiltInRegistries.ITEM.getValue(Foundation.id(id)) }

/** Stone-like block that needs a pickaxe to drop anything. */
internal fun rock(hardness: Float, resistance: Float): Properties =
    Properties.of().mapColor(MapColor.STONE).strength(hardness, resistance).requiresCorrectToolForDrops()

/** Deepslate counterpart of an Overworld ore, harder by the same margin as vanilla's. */
private fun deepslate(hardness: Float): Properties = rock(hardness, 3f).mapColor(MapColor.DEEPSLATE).sound(SoundType.DEEPSLATE)

/** Metal block that needs a pickaxe to drop anything. */
internal fun metal(hardness: Float, resistance: Float): Properties =
    Properties.of().mapColor(MapColor.METAL).strength(hardness, resistance).sound(SoundType.METAL).requiresCorrectToolForDrops()

private fun vacuumGlass(hardness: Float, resistance: Float): Properties = Properties.of()
    .strength(hardness, resistance).sound(SoundType.GLASS).noOcclusion()
    .isValidSpawn { _, _, _, _ -> false }.isRedstoneConductor { _, _, _ -> false }
    .isSuffocating { _, _, _ -> false }.isViewBlocking { _, _, _, _ -> false }

private fun lightingPanel(light: Int): Properties = metal(1f, 1f).lightLevel { light }

private fun glowstoneTorch(): Properties = Properties.of().noCollision().instabreak().sound(SoundType.WOOD)
    .lightLevel { 12 }.pushReaction(PushReaction.POPPED)

object CoreBlocks : GalacticraftBlocks("core_blocks") {
    val TIN_DECORATION_BLOCK_1 = spaceBlock("tin_decoration_block_1", rock(1f, 2f)).pickaxe()
    val TIN_DECORATION_BLOCK_2 = spaceBlock("tin_decoration_block_2", rock(1f, 2f)).pickaxe()
    val TIN_ORE = spaceBlock("tin_ore", rock(5f, 3f)).pickaxe(ToolLevel.STONE).dropsRaw()
    val ALUMINUM_ORE = spaceBlock("aluminum_ore", rock(6f, 3f)).pickaxe(ToolLevel.STONE).dropsRaw()
    val SILICON_ORE = spaceBlock("silicon_ore") { DropExperienceBlock(UniformInt.of(2, 5), rock(3f, 3f)) }
        .pickaxe(ToolLevel.IRON).dropsOre(foreignItem("raw_silicon"))
    val DEEPSLATE_TIN_ORE = spaceBlock("deepslate_tin_ore", deepslate(6.5f)).pickaxe(ToolLevel.STONE).dropsRaw()
    val DEEPSLATE_ALUMINUM_ORE = spaceBlock("deepslate_aluminum_ore", deepslate(7.5f)).pickaxe(ToolLevel.STONE).dropsRaw()
    val DEEPSLATE_SILICON_ORE = spaceBlock("deepslate_silicon_ore") { DropExperienceBlock(UniformInt.of(2, 5), deepslate(4.5f)) }
        .pickaxe(ToolLevel.IRON).dropsOre(foreignItem("raw_silicon"))
    val COPPER_BLOCK = spaceBlock("copper_block", rock(1f, 6f)).pickaxe()
    val TIN_BLOCK = spaceBlock("tin_block", rock(1f, 6f)).pickaxe()
    val ALUMINUM_BLOCK = spaceBlock("aluminum_block", rock(1f, 6f)).pickaxe()
    val METEORIC_IRON_BLOCK = spaceBlock("meteoric_iron_block", rock(1f, 8f)).pickaxe()
    val SILICON_BLOCK = spaceBlock("silicon_block", rock(1f, 6f)).pickaxe()

    val TIN_DECORATION_SLAB_1 = spaceBlock("tin_decoration_slab_1") { SlabBlock(rock(2f, 0f)) }.pickaxe(ToolLevel.STONE).slab()
    val TIN_DECORATION_SLAB_2 = spaceBlock("tin_decoration_slab_2") { SlabBlock(rock(2f, 0f)) }.pickaxe(ToolLevel.STONE).slab()
    val MARS_COBBLESTONE_SLAB = spaceBlock("mars_cobblestone_slab") { SlabBlock(rock(2f, 0f)) }.pickaxe(ToolLevel.STONE).slab()
    val MARS_DUNGEON_BRICK_SLAB = spaceBlock("mars_dungeon_brick_slab") { SlabBlock(rock(2f, 0f)) }.pickaxe(ToolLevel.DIAMOND).slab()
    val STEEL_DECORATION_SLAB = spaceBlock("steel_decoration_slab") { SlabBlock(rock(2f, 0f)) }.pickaxe(ToolLevel.STONE).slab()

    val TIN_DECORATION_STAIRS_1 = spaceBlock("tin_decoration_stairs_1") { StairBlock(TIN_DECORATION_BLOCK_1.get().defaultBlockState(), rock(2f, 2f)) }
        .pickaxe(ToolLevel.STONE).stairs()
    val TIN_DECORATION_STAIRS_2 = spaceBlock("tin_decoration_stairs_2") { StairBlock(TIN_DECORATION_BLOCK_2.get().defaultBlockState(), rock(2f, 2f)) }
        .pickaxe().stairs()

    val TIN_DECORATION_WALL_1 = spaceBlock("tin_decoration_wall_1") { WallBlock(rock(1.5f, 1.5f)) }.pickaxe(ToolLevel.STONE).wall()
    val TIN_DECORATION_WALL_2 = spaceBlock("tin_decoration_wall_2") { WallBlock(rock(1.5f, 1.5f)) }.pickaxe(ToolLevel.STONE).wall()
    val TIN_DECORATION_LADDER = spaceBlock("tin_decoration_ladder") { ladderOf(TIN_DECORATION_BLOCK_1) }.pickaxe(ToolLevel.STONE).ladder()
    val MARS_COBBLESTONE_WALL = spaceBlock("mars_cobblestone_wall") { WallBlock(rock(1.5f, 1.5f)) }.pickaxe().wall()
    val MARS_DUNGEON_BRICK_WALL = spaceBlock("mars_dungeon_brick_wall") { WallBlock(rock(1.5f, 1.5f)) }.shovel().wall()

    val VACUUM_GLASS = spaceBlock("vacuum_glass") { VacuumGlassBlock(vacuumGlass(0.3f, 1.8f)) }
    val CLEAR_VACUUM_GLASS = spaceBlock("clear_vacuum_glass") { VacuumGlassBlock(vacuumGlass(0.3f, 1.8f)) }
    val STRONG_VACUUM_GLASS = spaceBlock("strong_vacuum_glass") { VacuumGlassBlock(vacuumGlass(4f, 21f)) }
    val TIN_VACUUM_GLASS = spaceBlock("tin_vacuum_glass") { VacuumGlassBlock(vacuumGlass(0.3f, 2.4f)) }
    val TIN_CLEAR_VACUUM_GLASS = spaceBlock("tin_clear_vacuum_glass") { VacuumGlassBlock(vacuumGlass(0.3f, 2.4f)) }
    val TIN_STRONG_VACUUM_GLASS = spaceBlock("tin_strong_vacuum_glass") { VacuumGlassBlock(vacuumGlass(4f, 21f)) }

    val GRATING = spaceBlock("grating") {
        GratingBlock(Properties.of().mapColor(MapColor.METAL).strength(0.5f, 3f).sound(SoundType.METAL).noOcclusion())
    }.pickaxe()

    val CONCEALED_REDSTONE = spaceBlock("concealed_redstone") { ConcealedRedstoneBlock(metal(1f, 3f)) }.pickaxe()
    val CONCEALED_REPEATER = spaceBlock("concealed_repeater") {
        ConcealedRepeaterBlock(metal(1f, 3f))
    }.pickaxe()
    val CONCEALED_DETECTOR = spaceBlock("concealed_detector") { PlayerDetectorBlock(metal(1f, 3f)) }.pickaxe().dropsNothing()

    val FALLEN_METEOR = spaceBlock("fallen_meteor") { FallenMeteorBlock(rock(40f, 40f).noOcclusion()) }
        .pickaxe(ToolLevel.DIAMOND).drops(Drops.WithLookup { block, lookup -> ContentLoot(lookup).meteor(block, foreignItem("raw_meteoric_iron").get()) })

    val SQUARE_LIGHTING_PANEL = spaceBlock("square_lighting_panel", blockItem = { block, properties -> LightingPanelItem(block,
        properties) }) { LightingPanelBlock(lightingPanel(11), 11) }.pickaxe()
    val SPOTLIGHT_LIGHTING_PANEL = spaceBlock("spotlight_lighting_panel", blockItem = { block, properties -> LightingPanelItem(block,
        properties) }) { LightingPanelBlock(lightingPanel(7), 7) }.pickaxe()
    val LINEAR_LIGHTING_PANEL = spaceBlock("linear_lighting_panel", blockItem = { block, properties -> LightingPanelItem(block,
        properties) }) { LightingPanelBlock(lightingPanel(9), 9) }.pickaxe()
    val DARK_LIGHTING_PANEL = spaceBlock("dark_lighting_panel", blockItem = { block, properties -> LightingPanelItem(block,
        properties) }) { LightingPanelBlock(lightingPanel(2), 2) }.pickaxe()
    val DARK_DIAGONAL_LIGHTING_PANEL = spaceBlock("dark_diagonal_lighting_panel", blockItem = { block, properties -> LightingPanelItem(block,
        properties) }) { LightingPanelBlock(lightingPanel(2), 2) }.pickaxe()

    val GLOWSTONE_WALL_TORCH = spaceBlock("glowstone_wall_torch", tab = null, blockItem = null) {
        object : WallTorchBlock(ParticleTypes.FLAME, glowstoneTorch()) {
            override fun animateTick(state: BlockState, level: Level, pos: BlockPos, random: RandomSource) {}
        }
    }.dropsOther(Supplier { GLOWSTONE_TORCH.get() })
    val GLOWSTONE_TORCH: BlockEntry<TorchBlock> = spaceBlock(
        "glowstone_torch",
        blockItem = { block, properties -> StandingAndWallBlockItem(block, GLOWSTONE_WALL_TORCH.get(), Direction.DOWN, properties) },
    ) {
        object : TorchBlock(ParticleTypes.FLAME, glowstoneTorch()) {
            override fun animateTick(state: BlockState, level: Level, pos: BlockPos, random: RandomSource) {}
        }
    }

    override fun recipes(output: RecipeOutput) {
        output.decorationShapes(TIN_DECORATION_BLOCK_1, TIN_DECORATION_SLAB_1, TIN_DECORATION_STAIRS_1, TIN_DECORATION_WALL_1, crafting = false)
        output.decorationShapes(TIN_DECORATION_BLOCK_2, TIN_DECORATION_SLAB_2, TIN_DECORATION_STAIRS_2, TIN_DECORATION_WALL_2, crafting = false)
        output.decorationLadder(TIN_DECORATION_LADDER, TIN_DECORATION_BLOCK_1, TIN_DECORATION_BLOCK_2)
    }

    override fun models(blocks: BlockModelGenerators, items: ItemModelGenerators) = blocks.decorationLadder(TIN_DECORATION_LADDER)
}
