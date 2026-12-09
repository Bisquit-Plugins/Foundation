package host.bisquit.foundation.utility

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.machine.MachineBlock
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import com.mojang.serialization.Codec
import net.minecraft.core.HolderLookup
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.PathfinderMob
import net.minecraft.world.entity.ai.util.DefaultRandomPos
import net.minecraft.world.entity.monster.Enemy
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.redstone.Orientation
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.CollisionContext
import kotlin.math.abs

class ArcLampBlock(properties: Properties) : UtilityBlock(properties, UtilityRegistries.ARC_LAMP) {
    init { registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP).setValue(POWERED, false)) }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) { builder.add(FACING, POWERED) }
    override fun getStateForPlacement(context: BlockPlaceContext): BlockState = defaultBlockState()
        .setValue(FACING, context.clickedFace.opposite).setValue(POWERED, context.level.hasNeighborSignal(context.clickedPos))

    override fun setPlacedBy(level: Level, pos: BlockPos, state: BlockState, placer: LivingEntity?, stack: ItemStack) {
        if (!level.isClientSide && placer != null) (level.getBlockEntity(pos) as? ArcLampBlockEntity)?.aim(placer.lookAngle)
    }

    override fun canSurvive(state: BlockState, level: LevelReader, pos: BlockPos): Boolean {
        val rear = state.getValue(FACING)
        return level.getBlockState(pos.relative(rear)).isFaceSturdy(level, pos.relative(rear), rear.opposite)
    }

    override fun neighborChanged(state: BlockState, level: Level, pos: BlockPos, block: Block, orientation: Orientation?, moving: Boolean) {
        if (level.isClientSide) return
        if (!canSurvive(state, level, pos)) level.destroyBlock(pos, true)
        else {
            level.setBlock(pos, state.setValue(POWERED, level.hasNeighborSignal(pos)), UPDATE_CLIENTS)
            (level.getBlockEntity(pos) as? ArcLampBlockEntity)?.requestLight()
        }
    }

    override fun getLightEmission(state: BlockState, level: BlockGetter, pos: BlockPos) = if (state.getValue(POWERED)) 0 else 13
    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) = SHAPES[state.getValue(FACING).ordinal]
    override fun getCollisionShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext) = COLLISION

    override fun useItemOn(stack: ItemStack, state: BlockState, level: Level, pos: BlockPos, player: Player, hand: InteractionHand,
        hit: BlockHitResult): InteractionResult {
        if (!MachineBlock.isWrench(stack)) return InteractionResult.TRY_WITH_EMPTY_HAND
        if (!level.isClientSide) (level.getBlockEntity(pos) as? ArcLampBlockEntity)?.rotateBeam()
        return InteractionResult.SUCCESS
    }

    companion object {
        val FACING = BlockStateProperties.FACING
        val POWERED = BlockStateProperties.POWERED
        private val COLLISION = box(3.2, 3.2, 3.2, 12.8, 12.8, 12.8)
        private val SHAPES = Direction.entries.map {
            when (it) {
                Direction.DOWN -> box(3.2, 0.0, 3.2, 12.8, 9.6, 12.8)
                Direction.UP -> box(3.2, 6.4, 3.2, 12.8, 16.0, 12.8)
                Direction.NORTH -> box(3.2, 3.2, 0.0, 12.8, 12.8, 9.6)
                Direction.SOUTH -> box(3.2, 3.2, 6.4, 12.8, 12.8, 16.0)
                Direction.WEST -> box(0.0, 3.2, 3.2, 9.6, 12.8, 12.8)
                Direction.EAST -> box(6.4, 3.2, 3.2, 16.0, 12.8, 12.8)
            }
        }
    }
}

/** Floods transparent space in the lamp's forward cone, lighting air next to surfaces. */
class ArcLampBlockEntity(pos: BlockPos, state: BlockState) : UtilityBlockEntity(UtilityRegistries.ARC_LAMP.get(), pos, state) {
    var rotation = 0
        private set
    private var lightRequested = true
    private val lights = BrightAir()
    val enabled get() = !blockState.getValue(ArcLampBlock.POWERED)
    val rear: Direction get() = blockState.getValue(ArcLampBlock.FACING)
    val beam: Direction get() = beam(rotation)

    private fun beam(rotation: Int) = Direction.from3DDataValue(when (rear) {
        Direction.DOWN, Direction.UP -> rotation + 2
        Direction.NORTH -> if (rotation > 1) 7 - rotation else rotation
        Direction.SOUTH -> if (rotation > 1) rotation + 2 else rotation
        Direction.WEST -> rotation
        Direction.EAST -> if (rotation > 1) 5 - rotation else rotation
    })

    /** Turns the beam to whichever of its four directions is closest to [look], as when a player places the lamp. */
    fun aim(look: Vec3) {
        rotation = (0..3).maxBy { beam(it).let { d -> d.stepX * look.x + d.stepY * look.y + d.stepZ * look.z } }
        requestLight()
        sync()
    }

    override fun tick() {
        val level = level ?: return
        if (level.isClientSide) return
        if (lightRequested || refreshDue(level, worldPosition)) updateLight()
        if (enabled && level.random.nextInt(20) == 0) {
            val ranges = Direction.entries.associateWith { if (it == rear) 2.0 else if (it == beam.opposite) 4.0 else 25.0 }
            val p = worldPosition
            scareMobs(level, AABB(p.x - ranges.getValue(Direction.WEST), p.y - ranges.getValue(Direction.DOWN), p.z - ranges.getValue(Direction.NORTH),
                p.x + ranges.getValue(Direction.EAST), p.y + ranges.getValue(Direction.UP), p.z + ranges.getValue(Direction.SOUTH)), p, 28, 11, 1.3)
        }
    }

    fun rotateBeam() {
        rotation = if (rotation < 2) 3 - rotation else rotation - 2
        lights.clear(checkNotNull(level))
        updateLight()
        sync()
    }

    /** Neighbour updates coalesce into one refresh on the next tick. */
    fun requestLight() { lightRequested = true }

    fun updateLight() {
        val level = level ?: return
        if (level.isClientSide) return
        lightRequested = false
        if (!enabled) { if (lights.clear(level)) setChanged(); return }
        val origin = worldPosition
        val front = origin.relative(beam)
        var layer = mutableSetOf(origin)
        val checked = mutableSetOf<BlockPos>()
        val lit = mutableSetOf<BlockPos>()
        fun transparent(pos: BlockPos) = level.hasChunkAt(pos) && !level.isOutsideBuildHeight(pos) && level.getBlockState(pos).lightDampening < 15
        Direction.entries.filter { it.axis != rear.axis && it.axis != beam.axis }.forEach { direction ->
            origin.relative(direction).takeIf(::transparent)?.let(layer::add)
        }
        var diagonal = origin
        for (i in 0 until 4) {
            diagonal = diagonal.relative(beam)
            if (!transparent(diagonal)) break
            diagonal = diagonal.relative(rear.opposite)
            if (!transparent(diagonal)) break
            layer.add(diagonal)
        }
        repeat(14) { distance ->
            val next = mutableSetOf<BlockPos>()
            for (pos in layer) {
                if (distance > 1) {
                    val delta = pos.subtract(front)
                    val forward = delta.x * beam.stepX + delta.y * beam.stepY + delta.z * beam.stepZ
                    val outward = -(delta.x * rear.stepX + delta.y * rear.stepY + delta.z * rear.stepZ)
                    val radius = maxOf(forward, outward - 2) + 2
                    if (abs(delta.x) > radius || abs(delta.y) > radius || abs(delta.z) > radius) continue
                }
                var surface = false
                for (direction in Direction.entries) {
                    val neighbor = pos.relative(direction)
                    if (!level.hasChunkAt(neighbor) || level.isOutsideBuildHeight(neighbor)) continue
                    val fresh = checked.add(neighbor)
                    val state = level.getBlockState(neighbor)
                    val air = state.isAir || BrightAir.isAir(state)
                    if (!air) surface = true
                    if (fresh && direction != rear && direction != beam.opposite && (air || state.lightDampening == 0)) next.add(neighbor)
                }
                if (surface) lit.add(pos)
            }
            layer = next
        }
        if (lights.replace(level, lit)) setChanged()
    }

    override fun getUpdateTag(registries: HolderLookup.Provider) = CompoundTag().apply { putInt("Rotation", rotation) }

    override fun broken() { level?.let(lights::clear) }
    override fun saveAdditional(output: ValueOutput) {
        super.saveAdditional(output)
        output.putInt("Rotation", rotation)
        lights.save(output)
    }
    override fun loadAdditional(input: ValueInput) {
        super.loadAdditional(input)
        rotation = input.getIntOr("Rotation", 0).coerceIn(0, 3)
        lights.load(input)
    }
}

/** Remembers only air changed by this light, preserving the oxygen block variant on removal. */
internal class BrightAir {
    private val positions = mutableSetOf<BlockPos>()

    /** Returns whether the remembered positions changed. */
    fun replace(level: Level, wanted: Set<BlockPos>): Boolean {
        val unwanted = positions.filter { it !in wanted && level.hasChunkAt(it) }
        unwanted.forEach { darken(level, it) }
        var changed = positions.removeAll(unwanted.toSet())
        for (pos in wanted) {
            if (!level.hasChunkAt(pos) || level.isOutsideBuildHeight(pos)) continue
            val state = level.getBlockState(pos)
            val bright = when {
                state.`is`(Blocks.AIR) || state.`is`(Blocks.CAVE_AIR) -> brightAir
                state.`is`(breathableAir) -> brightBreathableAir
                else -> continue
            }
            level.setBlock(pos, bright.defaultBlockState(), Block.UPDATE_CLIENTS)
            if (positions.add(pos.immutable())) changed = true
        }
        return changed
    }

    fun clear(level: Level): Boolean {
        if (positions.isEmpty()) return false
        val loaded = positions.filter(level::hasChunkAt)
        loaded.forEach { darken(level, it) }
        positions.removeAll(loaded.toSet())
        return loaded.isNotEmpty()
    }

    private fun darken(level: Level, pos: BlockPos) {
        if (!level.hasChunkAt(pos)) return
        val state = level.getBlockState(pos)
        val dark = when {
            state.`is`(brightAir) -> Blocks.AIR
            state.`is`(brightBreathableAir) -> breathableAir
            else -> return
        }
        level.setBlock(pos, dark.defaultBlockState(), Block.UPDATE_CLIENTS)
    }

    fun save(output: ValueOutput) = output.store("BrightAir", Codec.LONG_STREAM, positions.stream().mapToLong(BlockPos::asLong))
    fun load(input: ValueInput) {
        positions.clear()
        input.read("BrightAir", Codec.LONG_STREAM).ifPresent { stream -> stream.forEach { positions.add(BlockPos.of(it)) } }
    }

    companion object {
        private val brightAir: Block by lazy { BuiltInRegistries.BLOCK.getValue(Foundation.id("bright_air")) }
        private val breathableAir: Block by lazy { BuiltInRegistries.BLOCK.getValue(Foundation.id("breathable_air")) }
        private val brightBreathableAir: Block by lazy { BuiltInRegistries.BLOCK.getValue(Foundation.id("bright_breathable_air")) }
        fun isAir(state: BlockState) = state.`is`(brightAir) || state.`is`(breathableAir) || state.`is`(brightBreathableAir)
    }
}

/** Lamps refill their light every five seconds, spread over the period by position so they do not all flood on one tick. */
internal fun refreshDue(level: Level, pos: BlockPos) = Math.floorMod(level.gameTime + pos.hashCode(), 100L) == 0L

/** Sends up to [SCARED_PER_PASS] hostile mobs in [area] away from [pos]; each pass picks a random few so crowds are not pathfound at once. */
internal fun scareMobs(level: Level, area: AABB, pos: BlockPos, horizontal: Int, vertical: Int, speed: Double, fallback: Pair<Int, Int>? = null,
    accepts: (PathfinderMob) -> Boolean = { true }) {
    val center = Vec3.atCenterOf(pos)
    val corner = Vec3.atLowerCornerOf(pos)
    val mobs = level.getEntitiesOfClass(PathfinderMob::class.java, area) { it is Enemy && accepts(it) }
    for (mob in if (mobs.size > SCARED_PER_PASS) mobs.shuffled().take(SCARED_PER_PASS) else mobs) {
        val target = DefaultRandomPos.getPosAway(mob, horizontal, vertical, center)
            ?: fallback?.let { DefaultRandomPos.getPosAway(mob, it.first, it.second, center) } ?: continue
        val distance = mob.position().distanceToSqr(corner)
        val oldTarget = mob.navigation.path?.takeUnless { it.isDone }?.getNextEntityPos(mob)
        if (target.distanceToSqr(corner) > distance && (oldTarget == null || distance > oldTarget.distanceToSqr(corner))) {
            mob.navigation.moveTo(target.x, target.y, target.z, speed)
        }
    }
}

private const val SCARED_PER_PASS = 4
