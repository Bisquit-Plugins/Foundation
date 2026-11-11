package host.bisquit.space.fixture

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.util.StringRepresentable
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.LevelAccessor
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.EnumProperty
import net.minecraft.world.phys.shapes.CollisionContext

enum class GlassModel : StringRepresentable {
    STANDARD, CORNER, JOINT, JOINX, STANDARDS1, STANDARDS1B, STANDARDS1BB, STANDARDS2, STANDARDS2A, STANDARDS2B, STANDARDS3, STANDARDS4,
    CORNER_S, CORNER_S2, JOINT_S, JOINT_S2, JOINX_S, JOINX_S2;
    override fun getSerializedName() = name.lowercase()
}

enum class GlassRotation(private val id: String) : StringRepresentable {
    N("0"), E("y"), S("yy"), W("yyy"), UN("u"), UE("uyyy"), US("uyy"), UW("uy"), UUN("uuyy"), UUE("uuyyy"), UUS("uu"), UUW("uuy"), DN("d"), DE("dy"), DS("dyy"), DW("dyyy");
    override fun getSerializedName() = id
}

/** Double panes share their frame with matching glass, including corners, junctions and changes of plane above or below. */
class VacuumGlassBlock(properties: Properties) : Block(properties.dynamicShape()) {
    init { registerDefaultState(stateDefinition.any().setValue(MODEL, GlassModel.STANDARDS4).setValue(ROTATION, GlassRotation.N)) }
    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) { builder.add(MODEL, ROTATION) }
    override fun getStateForPlacement(context: BlockPlaceContext) = connected(context.level, context.clickedPos)
    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, oldState: BlockState, moving: Boolean) {
        val next = connected(level, pos)
        if (next != state) level.setBlockAndUpdate(pos, next)
    }
    override fun updateShape(state: BlockState, side: Direction, neighbor: BlockState, level: LevelAccessor, pos: BlockPos, neighborPos: BlockPos) = connected(level, pos)
    override fun propagatesSkylightDown(state: BlockState, level: BlockGetter, pos: BlockPos) = true
    override fun getShadeBrightness(state: BlockState, level: BlockGetter, pos: BlockPos) = 1f

    fun connections(level: BlockGetter, pos: BlockPos) = Direction.Plane.HORIZONTAL.filter { level.getBlockState(pos.relative(it)).`is`(this) }.toSet()
    private fun mask(level: BlockGetter, pos: BlockPos) = connections(level, pos).sumOf { bit(it) }
    private fun bit(side: Direction) = when (side) { Direction.NORTH -> 8; Direction.SOUTH -> 4; Direction.WEST -> 2; Direction.EAST -> 1; else -> 0 }

    private fun preferredEW(level: BlockGetter, pos: BlockPos): Boolean {
        // Another kind of vacuum glass beside this one would ask this block's shape back: glass is never a solid side.
        fun solid(side: Direction) = pos.relative(side).let { level.getBlockState(it).run { block !is VacuumGlassBlock && isFaceSturdy(level, it, side.opposite) } }
        return listOf(Direction.WEST, Direction.EAST).count(::solid) > listOf(Direction.NORTH, Direction.SOUTH).count(::solid)
    }

    private fun columnPlane(level: BlockGetter, pos: BlockPos, side: Direction): Int? {
        var next = pos.relative(side)
        while (level.getBlockState(next).`is`(this)) {
            val mask = mask(level, next)
            if (mask != 0) return when { mask and 12 == 0 -> 3; mask and 3 == 0 -> 12; else -> null }
            val following = next.relative(side)
            if (!level.getBlockState(following).`is`(this)) return if (side == Direction.DOWN && preferredEW(level, next)) 3 else if (side == Direction.DOWN) 12 else null
            next = following
        }
        return null
    }

    private fun plane(level: BlockGetter, pos: BlockPos): Int {
        mask(level, pos).takeIf { it != 0 }?.let { return it }
        val below = columnPlane(level, pos, Direction.DOWN)
        val above = columnPlane(level, pos, Direction.UP)
        return when { below == 3 || above == 3 -> 3; below == 12 || above == 12 -> 12; preferredEW(level, pos) -> 3; else -> 12 }
    }

    private fun verticalFrame(level: BlockGetter, pos: BlockPos, side: Direction): Boolean {
        val other = pos.relative(side)
        if (!level.getBlockState(other).`is`(this)) return true
        val hereMask = mask(level, pos)
        val thereMask = mask(level, other)
        val here = plane(level, pos)
        val there = plane(level, other)
        if (hereMask == 0 && thereMask == 0) return false
        if (hereMask == 0 && ((there and 3 == 0 && here != 3) || (there and 12 == 0 && here == 3))) return false
        if (thereMask == 0 && ((here and 3 == 0 && there != 3) || (here and 12 == 0 && there == 3))) return false
        fun axes(mask: Int) = (if (mask and 3 != 0) 2 else 0) + (if (mask and 12 != 0) 1 else 0)
        if (axes(hereMask) != axes(thereMask)) return true
        if (here in listOf(1, 2, 4, 8) || there in listOf(1, 2, 4, 8)) return false
        return listOf(7, 11, 13, 14).any { here and it != there and it }
    }

    fun connected(level: BlockGetter, pos: BlockPos): BlockState {
        val sides = connections(level, pos)
        val n = Direction.NORTH in sides
        val s = Direction.SOUTH in sides
        val w = Direction.WEST in sides
        val e = Direction.EAST in sides
        val down = verticalFrame(level, pos, Direction.DOWN)
        val up = verticalFrame(level, pos, Direction.UP)
        var rotation = 0
        var corners = 0
        if (sides.size == 4) return model(4, rotation, down, false, false, up, 0)
        if (sides.size == 3) {
            rotation = when { !e -> 2; !n -> 1; !s -> 3; else -> 0 }
            return model(3, rotation, down, false, false, up, 0)
        }
        if (sides.isEmpty()) return model(1, if (plane(level, pos) == 3) 1 else 0, down, true, true, up, 0)
        if (w && e || sides.size == 1 && (w || e)) {
            rotation = 1
            if (w && !up && verticalFrame(level, pos.west(), Direction.UP)) corners++
            if (w && !down && verticalFrame(level, pos.west(), Direction.DOWN)) corners += 5
            if (e && !up && verticalFrame(level, pos.east(), Direction.UP)) { corners++; if (w) rotation = 3 }
            if (e && !down && verticalFrame(level, pos.east(), Direction.DOWN)) { corners += 5; if (w) rotation = 3 }
            return model(1, rotation, down, !w, !e, up, corners)
        }
        if (n && s || sides.size == 1) {
            if (n && !up && verticalFrame(level, pos.north(), Direction.UP)) {
                corners = corners or if (s) 1 else 5
                if (s || !down) rotation = 2
            }
            if (n && !down && verticalFrame(level, pos.north(), Direction.DOWN)) { corners++; if (s) rotation = 2 }
            if (s && !up && verticalFrame(level, pos.south(), Direction.UP)) {
                if (corners == 0 && !down) { corners = 5; rotation = 2 } else if (corners and 3 < 2) corners++
            }
            if (s && !down && verticalFrame(level, pos.south(), Direction.DOWN)) { if (corners and 3 < 2) corners++ else corners = corners or 5 }
            return model(1, rotation, down, !s, !n, up, corners)
        }
        rotation = when { w && s -> 2; s && e -> 1; n && w -> 3; else -> 0 }
        return model(2, rotation, down, false, false, up, 0)
    }

    private fun model(kind: Int, rotation: Int, down: Boolean, left: Boolean, right: Boolean, up: Boolean, corners: Int): BlockState {
        var y = if (rotation % 2 == 1) rotation xor 2 else rotation
        var x = 0
        val solids = listOf(down, left, right, up).count { it }
        val model = if (kind == 1) when {
            solids == 4 -> GlassModel.STANDARDS4
            solids == 3 -> {
                when { !down -> x = if (y % 2 == 1) 3 else 1; !right -> { x = 2; y = y xor 2 }; !up -> x = if (y % 2 == 1) 1 else 3 }
                GlassModel.STANDARDS3
            }
            down && up -> GlassModel.STANDARDS2A
            left && right -> { x = 1; GlassModel.STANDARDS2A }
            (down || up) && (right || left) -> {
                if (left) y = y xor 2
                if (up) x = 2
                if (corners > 0) GlassModel.STANDARDS2B else GlassModel.STANDARDS2
            }
            up || down || right || left -> {
                if (up || down) x = if (up || corners > 4) 2 else 0
                else { if (left) y = y xor 2; x = 1 + if (corners > 4) 2 else 0 }
                when { corners and 2 == 2 -> GlassModel.STANDARDS1BB; corners > 0 -> GlassModel.STANDARDS1B; else -> GlassModel.STANDARDS1 }
            }
            else -> GlassModel.STANDARD
        } else {
            val models = when (kind) {
                2 -> listOf(GlassModel.CORNER, GlassModel.CORNER_S, GlassModel.CORNER_S2)
                3 -> listOf(GlassModel.JOINT, GlassModel.JOINT_S, GlassModel.JOINT_S2)
                else -> listOf(GlassModel.JOINX, GlassModel.JOINX_S, GlassModel.JOINX_S2)
            }
            when {
                down && up -> models[2]
                down -> models[1]
                up -> { y = if (kind == 2) (y + 3) % 4 else y xor 2; x = 2; models[1] }
                else -> models[0]
            }
        }
        return defaultBlockState().setValue(MODEL, model).setValue(ROTATION, GlassRotation.entries[y + 4 * x])
    }

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): net.minecraft.world.phys.shapes.VoxelShape {
        val sides = connections(level, pos)
        val ew = sides.any { it.axis == Direction.Axis.X } || sides.isEmpty() && plane(level, pos) == 3
        val ns = sides.any { it.axis == Direction.Axis.Z } || sides.isEmpty() && !ew
        val wide = verticalFrame(level, pos, Direction.DOWN) || verticalFrame(level, pos, Direction.UP)
        val min = if (wide) 3.6 else 6.0
        val max = 16.0 - min
        return box(if (ew && (Direction.WEST in sides || sides.isEmpty())) 0.0 else min, 0.0, if (ns && (Direction.NORTH in sides || sides.isEmpty())) 0.0 else min,
            if (ew && (Direction.EAST in sides || sides.isEmpty())) 16.0 else max, 16.0, if (ns && (Direction.SOUTH in sides || sides.isEmpty())) 16.0 else max)
    }

    companion object {
        val MODEL: EnumProperty<GlassModel> = EnumProperty.create("modeltype", GlassModel::class.java)
        val ROTATION: EnumProperty<GlassRotation> = EnumProperty.create("rot", GlassRotation::class.java)
    }
}
