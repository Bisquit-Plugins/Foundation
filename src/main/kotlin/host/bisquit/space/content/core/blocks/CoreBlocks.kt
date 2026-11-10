package host.bisquit.space.content.core.blocks

import host.bisquit.space.BisquitSpace
import host.bisquit.space.core.registry.BlockEntry
import host.bisquit.space.core.registry.ContentModule
import host.bisquit.space.core.registry.Drops
import host.bisquit.space.core.registry.ToolLevel
import net.minecraft.core.Direction
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.util.RandomSource
import net.minecraft.util.valueproviders.UniformInt
import net.minecraft.world.item.Item
import net.minecraft.world.item.StandingAndWallBlockItem
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.DropExperienceBlock
import net.minecraft.world.level.block.RepeaterBlock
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
import net.minecraft.core.BlockPos
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.Shapes
import net.minecraft.world.phys.shapes.VoxelShape
import java.util.function.Supplier

/** Galacticraft core blocks, including the Moon's. */
val coreBlockModules: List<ContentModule> = listOf(CoreBlocks, MoonBlocks, CoreMachines, CoreTechnical)

/** An item owned by another group, looked up by id when it is first needed. */
internal fun foreignItem(id: String) = Supplier<Item> { BuiltInRegistries.ITEM.get(BisquitSpace.id(id)) }

/** Stone-like block that needs a pickaxe to drop anything. */
internal fun rock(hardness: Float, resistance: Float): Properties =
    Properties.of().mapColor(MapColor.STONE).strength(hardness, resistance).requiresCorrectToolForDrops()

/** Metal block that needs a pickaxe to drop anything. */
internal fun metal(hardness: Float, resistance: Float): Properties =
    Properties.of().mapColor(MapColor.METAL).strength(hardness, resistance).sound(SoundType.METAL).requiresCorrectToolForDrops()

private fun vacuumGlass(hardness: Float, resistance: Float): Properties = Properties.of()
    .strength(hardness, resistance).sound(SoundType.GLASS).noOcclusion()
    .isValidSpawn { _, _, _, _ -> false }.isRedstoneConductor { _, _, _ -> false }
    .isSuffocating { _, _, _ -> false }.isViewBlocking { _, _, _ -> false }

private fun lightingPanel(light: Int): Properties = metal(1f, 1.5f).lightLevel { light }

private fun glowstoneTorch(): Properties = Properties.of().noCollission().instabreak().sound(SoundType.WOOD).lightLevel { 12 }.pushReaction(PushReaction.DESTROY)

/** Decoration, ores, storage blocks and the other plain building blocks of Galacticraft core. */
object CoreBlocks : ContentModule("core_blocks") {
    val TIN_DECORATION_BLOCK_1 = block("tin_decoration_block_1", rock(1f, 2f)).pickaxe()
    val TIN_DECORATION_BLOCK_2 = block("tin_decoration_block_2", rock(1f, 2f)).pickaxe()
    val COPPER_ORE = block("copper_ore", rock(5f, 3f)).pickaxe(ToolLevel.STONE)
    val TIN_ORE = block("tin_ore", rock(5f, 3f)).pickaxe(ToolLevel.STONE)
    val ALUMINUM_ORE = block("aluminum_ore", rock(6f, 3f)).pickaxe(ToolLevel.STONE)
    val SILICON_ORE = block("silicon_ore") { DropExperienceBlock(UniformInt.of(2, 5), rock(3f, 3f)) }
        .pickaxe(ToolLevel.IRON).dropsOre(foreignItem("raw_silicon"))
    val COPPER_BLOCK = block("copper_block", rock(1f, 6f)).pickaxe()
    val TIN_BLOCK = block("tin_block", rock(1f, 6f)).pickaxe()
    val ALUMINUM_BLOCK = block("aluminum_block", rock(1f, 6f)).pickaxe()
    val METEORIC_IRON_BLOCK = block("meteoric_iron_block", rock(1f, 8f)).pickaxe()
    val SILICON_BLOCK = block("silicon_block", rock(1f, 6f)).pickaxe()

    val TIN_DECORATION_SLAB_1 = block("tin_decoration_slab_1") { SlabBlock(rock(2f, 2f)) }.pickaxe(ToolLevel.STONE).drops(Drops.Custom(::slabLoot))
    val TIN_DECORATION_SLAB_2 = block("tin_decoration_slab_2") { SlabBlock(rock(2f, 2f)) }.pickaxe(ToolLevel.STONE).drops(Drops.Custom(::slabLoot))
    val MARS_COBBLESTONE_SLAB = block("mars_cobblestone_slab") { SlabBlock(rock(2f, 2f)) }.pickaxe(ToolLevel.STONE).drops(Drops.Custom(::slabLoot))
    val MARS_DUNGEON_BRICK_SLAB = block("mars_dungeon_brick_slab") { SlabBlock(rock(2f, 2f)) }.pickaxe(ToolLevel.DIAMOND).drops(Drops.Custom(::slabLoot))
    val DARK_DECORATION_SLAB = block("dark_decoration_slab") { SlabBlock(rock(2f, 2f)) }.pickaxe(ToolLevel.STONE).drops(Drops.Custom(::slabLoot))

    val TIN_DECORATION_STAIRS_1 = block("tin_decoration_stairs_1") { StairBlock(TIN_DECORATION_BLOCK_1.get().defaultBlockState(), rock(2f, 2f)) }
        .pickaxe(ToolLevel.STONE)
    val TIN_DECORATION_STAIRS_2 = block("tin_decoration_stairs_2") { StairBlock(TIN_DECORATION_BLOCK_2.get().defaultBlockState(), rock(2f, 2f)) }
        .pickaxe()

    val TIN_DECORATION_WALL_1 = block("tin_decoration_wall_1") { WallBlock(rock(1.5f, 1.5f)) }.pickaxe(ToolLevel.STONE)
    val TIN_DECORATION_WALL_2 = block("tin_decoration_wall_2") { WallBlock(rock(1.5f, 1.5f)) }.pickaxe(ToolLevel.STONE)
    val MARS_COBBLESTONE_WALL = block("mars_cobblestone_wall") { WallBlock(rock(1.5f, 1.5f)) }.pickaxe()
    val MARS_DUNGEON_BRICK_WALL = block("mars_dungeon_brick_wall") { WallBlock(rock(1.5f, 1.5f)) }.pickaxe(ToolLevel.DIAMOND)

    val VACUUM_GLASS = block("vacuum_glass") { SpaceGlassBlock(vacuumGlass(0.3f, 1.8f)) }
    val CLEAR_VACUUM_GLASS = block("clear_vacuum_glass") { SpaceGlassBlock(vacuumGlass(0.3f, 1.8f)) }
    val STRONG_VACUUM_GLASS = block("strong_vacuum_glass") { SpaceGlassBlock(vacuumGlass(4f, 21f)) }
    val TIN_VACUUM_GLASS = block("tin_vacuum_glass") { SpaceGlassBlock(vacuumGlass(0.3f, 2.4f)) }
    val TIN_CLEAR_VACUUM_GLASS = block("tin_clear_vacuum_glass") { SpaceGlassBlock(vacuumGlass(0.3f, 2.4f)) }
    val TIN_STRONG_VACUUM_GLASS = block("tin_strong_vacuum_glass") { SpaceGlassBlock(vacuumGlass(4f, 21f)) }

    val GRATING = block("grating") {
        GratingBlock(Properties.of().mapColor(MapColor.METAL).strength(0.5f, 3f).sound(SoundType.METAL).noOcclusion())
    }.pickaxe()

    val CONCEALED_REDSTONE = block("concealed_redstone") { ConcealedRedstoneBlock(metal(1f, 3f)) }.pickaxe()
    val CONCEALED_REPEATER = block("concealed_repeater") {
        object : RepeaterBlock(metal(1f, 3f)) {
            override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape = Shapes.block()
        }
    }.pickaxe()
    val CONCEALED_DETECTOR = block("concealed_detector") { ConcealedDetectorBlock(metal(1f, 3f)) }.pickaxe().dropsNothing()

    val FALLEN_METEOR = block("fallen_meteor") { FallenMeteorBlock(rock(40f, 40f).noOcclusion()) }
        .pickaxe(ToolLevel.DIAMOND).dropsOre(foreignItem("raw_meteoric_iron"))

    val SQUARE_LIGHTING_PANEL = block("square_lighting_panel", lightingPanel(11)).pickaxe()
    val SPOTLIGHT_LIGHTING_PANEL = block("spotlight_lighting_panel", lightingPanel(7)).pickaxe()
    val LINEAR_LIGHTING_PANEL = block("linear_lighting_panel", lightingPanel(9)).pickaxe()
    val DARK_LIGHTING_PANEL = block("dark_lighting_panel", lightingPanel(2)).pickaxe()
    val DARK_DIAGONAL_LIGHTING_PANEL = block("dark_diagonal_lighting_panel", lightingPanel(2)).pickaxe()

    val GLOWSTONE_WALL_TORCH = block("glowstone_wall_torch", tab = null, blockItem = null) {
        object : WallTorchBlock(ParticleTypes.FLAME, glowstoneTorch()) {
            override fun animateTick(state: BlockState, level: Level, pos: BlockPos, random: RandomSource) {}
        }
    }.dropsOther(Supplier { GLOWSTONE_TORCH.get() })
    val GLOWSTONE_TORCH: BlockEntry<TorchBlock> = block(
        "glowstone_torch",
        blockItem = { block, properties -> StandingAndWallBlockItem(block, GLOWSTONE_WALL_TORCH.get(), properties, Direction.DOWN) },
    ) {
        object : TorchBlock(ParticleTypes.FLAME, glowstoneTorch()) {
            override fun animateTick(state: BlockState, level: Level, pos: BlockPos, random: RandomSource) {}
        }
    }
}
