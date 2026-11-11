package host.bisquit.space.content.core.blocks

import host.bisquit.space.core.registry.ContentModule
import host.bisquit.space.core.registry.Drops
import host.bisquit.space.core.registry.ToolLevel
import net.minecraft.util.valueproviders.UniformInt
import net.minecraft.world.level.block.DropExperienceBlock
import net.minecraft.world.level.block.SlabBlock
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.StairBlock
import net.minecraft.world.level.block.WallBlock
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.MapColor
import net.minecraft.world.level.material.PushReaction

private fun moonSoil(): Properties = Properties.of().mapColor(MapColor.STONE).strength(0.5f)

/** The Moon's surface, ores and dungeon blocks. */
object MoonBlocks : GalacticraftBlocks("moon_blocks") {
    val MOON_COPPER_ORE = spaceBlock("moon_copper_ore", rock(5f, 3f)).pickaxe(ToolLevel.STONE)
    val MOON_TIN_ORE = spaceBlock("moon_tin_ore", rock(5f, 3f)).pickaxe(ToolLevel.STONE)
    val MOON_CHEESE_ORE = spaceBlock("moon_cheese_ore") { DropExperienceBlock(UniformInt.of(2, 5), rock(3f, 3f)) }
        .pickaxe(ToolLevel.STONE).drops(Drops.WithLookup { block, lookup -> ContentLoot(lookup).cheese(block, foreignItem("cheese_curd").get()) })
    val MOON_DIRT = spaceBlock("moon_dirt", moonSoil()).shovel()
    val MOON_ROCK = spaceBlock("moon_rock", rock(1.5f, 6f)).pickaxe()
    val MOON_TURF = spaceBlock("moon_turf", moonSoil()).shovel()
    val MOON_SAPPHIRE_ORE = spaceBlock("moon_sapphire_ore") { DropExperienceBlock(UniformInt.of(3, 6), rock(5f, 3f)) }
        .pickaxe().drops(mineralDrop(foreignItem("lunar_sapphire")))
    val MOON_DUNGEON_BRICK = spaceBlock("moon_dungeon_brick", rock(4f, 40f)).pickaxe(ToolLevel.DIAMOND)

    val MOON_ROCK_STAIRS = spaceBlock("moon_rock_stairs") { StairBlock(MOON_ROCK.get().defaultBlockState(), rock(1.5f, 1.5f)) }.pickaxe(ToolLevel.STONE)
    val MOON_DUNGEON_BRICK_STAIRS = spaceBlock("moon_dungeon_brick_stairs") { StairBlock(MOON_DUNGEON_BRICK.get().defaultBlockState(), rock(4f, 4f)) }
        .pickaxe(ToolLevel.DIAMOND)
    val MOON_ROCK_SLAB = spaceBlock("moon_rock_slab") { SlabBlock(rock(1.5f, 0f)) }.pickaxe(ToolLevel.STONE).drops(Drops.Custom(::slabLoot))
    val MOON_DUNGEON_BRICK_SLAB = spaceBlock("moon_dungeon_brick_slab") { SlabBlock(rock(1.5f, 0f)) }
        .pickaxe(ToolLevel.DIAMOND).drops(Drops.Custom(::slabLoot))
    val MOON_ROCK_WALL = spaceBlock("moon_rock_wall") { WallBlock(rock(1.5f, 1.5f)) }.pickaxe(ToolLevel.STONE)
    val MOON_DUNGEON_BRICK_WALL = spaceBlock("moon_dungeon_brick_wall") { WallBlock(rock(1.5f, 1.5f)) }.pickaxe(ToolLevel.DIAMOND)

    val CHEESE_BLOCK = spaceBlock("cheese_block") {
        CheeseBlock(Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.5f).sound(SoundType.WOOL).pushReaction(PushReaction.DESTROY))
    }.dropsNothing()
}
