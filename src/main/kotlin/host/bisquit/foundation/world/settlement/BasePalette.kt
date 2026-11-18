package host.bisquit.foundation.world.settlement

import net.minecraft.core.Direction
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.AttachFace
import net.minecraft.world.level.block.state.properties.BlockStateProperties as P
import net.minecraft.world.level.block.state.properties.BooleanProperty
import net.minecraft.world.level.block.state.properties.Half
import net.minecraft.world.level.block.state.properties.SlabType

private val STAIR_FACINGS = listOf(Direction.EAST, Direction.WEST, Direction.SOUTH, Direction.NORTH)
private val WIRES = listOf("aluminum_wire", "heavy_aluminum_wire", "switchable_aluminum_wire", "switchable_heavy_aluminum_wire")
private val SLABS = listOf("tin_decoration_slab_1", "tin_decoration_slab_2", "moon_rock_slab", "moon_dungeon_brick_slab",
    "mars_cobblestone_slab", "mars_dungeon_brick_slab", "steel_decoration_slab")
private val WALLS = listOf("tin_decoration_wall_1", "tin_decoration_wall_2", "moon_rock_wall", "moon_dungeon_brick_wall")

internal fun stairs(id: String, meta: Int) = state(id)
    .setValue(P.HORIZONTAL_FACING, STAIR_FACINGS[meta and 3])
    .setValue(P.HALF, if ((meta and 4) == 0) Half.BOTTOM else Half.TOP)
internal fun horizontal(id: String, meta: Int) = state(id).setValue(P.HORIZONTAL_FACING, Direction.from2DDataValue(meta and 3))
internal fun cargo(meta: Int) = horizontal(if (meta < 4) "cargo_loader" else "cargo_unloader", meta)
internal fun storage(meta: Int) = horizontal(if (meta < 8) "energy_storage_module" else "energy_storage_cluster", meta)
internal fun wire(meta: Int) = state(WIRES[meta])
internal fun baseSlab(meta: Int) = state(SLABS[meta and 7])
    .setValue(P.SLAB_TYPE, if ((meta and 8) == 0) SlabType.BOTTOM else SlabType.TOP)
internal fun baseWall(meta: Int) = state(WALLS[meta])
internal fun lamp(meta: Int) = state("arc_lamp").setValue(P.FACING, Direction.from3DDataValue(meta))
internal fun screen(meta: Int) = state("display_screen").setValue(P.FACING, Direction.from3DDataValue(meta))
internal fun concealedRedstone(meta: Int) = state("concealed_redstone").setValue(P.POWER, meta)
internal fun concealedDetector(meta: Int) = horizontal("concealed_detector", meta)
    .withFlag("moon", (meta and 4) != 0).withFlag("detected", (meta and 8) != 0)

/** Sets a boolean property by name if the block has it; the detector's class belongs to another feature. */
private fun BlockState.withFlag(name: String, value: Boolean): BlockState =
    (block.stateDefinition.getProperty(name) as? BooleanProperty)?.let { setValue(it, value) } ?: this
internal fun concealedRepeater(meta: Int) = horizontal("concealed_repeater", meta).setValue(P.POWERED, true)
internal fun baseTrapdoor(meta: Int) = Blocks.IRON_TRAPDOOR.defaultBlockState()
    .setValue(P.OPEN, (meta and 4) != 0).setValue(P.HALF, if ((meta and 8) == 0) Half.BOTTOM else Half.TOP)
internal fun baseLever(meta: Int) = Blocks.LEVER.defaultBlockState().setValue(P.ATTACH_FACE, AttachFace.WALL)
    .setValue(P.HORIZONTAL_FACING, if (meta == 4) Direction.NORTH else Direction.SOUTH)
