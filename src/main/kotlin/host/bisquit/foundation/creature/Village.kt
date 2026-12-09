package host.bisquit.foundation.creature

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.tags.BlockTags
import net.minecraft.world.entity.ai.goal.Goal
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation
import net.minecraft.world.entity.ai.util.DefaultRandomPos
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.DoorBlock
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf
import net.minecraft.world.phys.Vec3
import java.util.EnumSet
import kotlin.math.sqrt

/** A wooden door with more roof on one side than the other; [inside] points to the roofed side. */
internal data class VillageDoor(val pos: BlockPos, val inside: Direction) {
    val insidePos: BlockPos get() = pos.relative(inside)

    fun isInside(x: Int, z: Int) = (x - pos.x) * inside.stepX + (z - pos.z) * inside.stepZ >= 0
}

/**
 * The village doors an alien villager knows, as villages were made of doors in 1.12. Their middle is the home the
 * villager keeps to, and at night it goes through the nearest one. Moon villages are built without doors, so this
 * only starts once a player adds some.
 */
internal class Village private constructor(val doors: List<VillageDoor>) {
    val center = BlockPos(doors.sumOf { it.pos.x } / doors.size, doors.sumOf { it.pos.y } / doors.size, doors.sumOf { it.pos.z } / doors.size)
    val radius = maxOf(32, sqrt(doors.maxOf { it.pos.distSqr(center) }).toInt() + 1)

    fun near(pos: BlockPos, reach: Int) = center.distSqr(pos) <= (reach + radius).let { it * it }

    fun nearestDoor(pos: BlockPos) = doors.minByOrNull { it.pos.distSqr(pos) }

    fun passableDoor(level: Level, pos: BlockPos): VillageDoor? {
        fun passable(at: BlockPos) = level.getBlockState(at).getCollisionShape(level, at).isEmpty
        return doors.filter { passable(it.insidePos) && passable(it.pos.relative(it.inside.opposite)) }.minByOrNull { it.pos.distSqr(pos) }
    }

    companion object {
        /** The village for a villager at [pos]: the doors it [known] before that still stand, and those within 16 blocks. */
        fun around(level: Level, pos: BlockPos, known: Village?): Village? {
            val kept = known?.doors.orEmpty().mapNotNull { if (level.isLoaded(it.pos)) door(level, it.pos) else null }
            val found = if (!level.hasChunksAt(pos.x - 16, pos.z - 16, pos.x + 15, pos.z + 15)) emptyList()
                else scan(level, pos.offset(-16, -4, -16), pos.offset(15, 3, 15))
            val doors = (kept + found).distinct()
            return if (doors.isEmpty()) null else Village(doors).takeIf { it.near(pos, 32) }
        }

        /** Doors between [from] and [to], skipping chunk sections whose palette holds no wooden door. */
        private fun scan(level: Level, from: BlockPos, to: BlockPos): List<VillageDoor> {
            val doors = mutableListOf<VillageDoor>()
            for (chunkX in (from.x shr 4)..(to.x shr 4)) for (chunkZ in (from.z shr 4)..(to.z shr 4)) {
                val chunk = level.getChunk(chunkX, chunkZ)
                for (sectionY in (from.y shr 4)..(to.y shr 4)) {
                    val section = chunk.sections.getOrNull(level.getSectionIndexFromSectionY(sectionY)) ?: continue
                    if (section.hasOnlyAir() || !section.maybeHas { it.`is`(BlockTags.WOODEN_DOORS) }) continue
                    BlockPos.betweenClosed(
                        maxOf(from.x, chunkX shl 4), maxOf(from.y, sectionY shl 4), maxOf(from.z, chunkZ shl 4),
                        minOf(to.x, (chunkX shl 4) + 15), minOf(to.y, (sectionY shl 4) + 15), minOf(to.z, (chunkZ shl 4) + 15),
                    ).mapNotNullTo(doors) { door(level, it) }
                }
            }
            return doors
        }

        private fun door(level: Level, pos: BlockPos): VillageDoor? {
            val state = level.getBlockState(pos)
            if (!state.`is`(BlockTags.WOODEN_DOORS) || state.block !is DoorBlock || state.getValue(DoorBlock.HALF) != DoubleBlockHalf.LOWER) return null
            val facing = state.getValue(DoorBlock.FACING)
            fun open(side: Direction) = (1..5).count { level.canSeeSky(pos.relative(side, it)) }
            val front = open(facing)
            val back = open(facing.opposite)
            return if (front == back) null else VillageDoor(pos.immutable(), if (front < back) facing else facing.opposite)
        }
    }
}

/** At night a villager near its village walks to the roofed side of the nearest door. */
internal class MoveIndoorsGoal(private val villager: AlienVillager) : Goal() {
    private var door: VillageDoor? = null
    private var reached: BlockPos? = null

    init { flags = EnumSet.of(Flag.MOVE) }

    override fun canUse(): Boolean {
        val level = villager.level()
        if (level.isBrightOutside || !level.dimensionType().hasSkyLight() || villager.random.nextInt(50) != 0) return false
        if (reached?.let { villager.distanceToSqr(it.x.toDouble(), villager.y, it.z.toDouble()) < 4.0 } == true) return false
        val pos = villager.blockPosition()
        door = villager.village?.takeIf { it.near(pos, 14) }?.passableDoor(level, pos)
        return door != null
    }

    override fun canContinueToUse() = !villager.navigation.isDone

    override fun start() {
        reached = null
        val inside = door?.insidePos ?: return
        val target = Vec3.atBottomCenterOf(inside)
        val step = if (villager.blockPosition().distSqr(inside) > 256) DefaultRandomPos.getPosTowards(villager, 14, 3, target, Math.PI / 2) else target
        if (step != null) villager.navigation.moveTo(step.x, step.y, step.z, 1.0)
    }

    override fun stop() {
        reached = door?.insidePos
        door = null
    }
}

/** At night a villager standing just inside a village door stops using doors, so it stays in. */
internal class RestrictOpenDoorGoal(private val villager: AlienVillager) : Goal() {
    private var door: VillageDoor? = null

    override fun canUse(): Boolean {
        if (villager.level().isBrightOutside) return false
        val pos = villager.blockPosition()
        door = villager.village?.takeIf { it.near(pos, 16) }?.nearestDoor(pos)
        return door?.let { it.insidePos.distSqr(pos) < 2.25 } == true
    }

    override fun canContinueToUse() = !villager.level().isBrightOutside &&
        door?.let { villager.village?.doors?.contains(it) == true && it.isInside(villager.blockX, villager.blockZ) } == true

    override fun start() = useDoors(false)

    override fun stop() {
        useDoors(true)
        door = null
    }

    private fun useDoors(allowed: Boolean) {
        val navigation = villager.navigation as? GroundPathNavigation ?: return
        navigation.setCanOpenDoors(allowed)
        navigation.nodeEvaluator.setCanPassDoors(allowed)
    }
}
