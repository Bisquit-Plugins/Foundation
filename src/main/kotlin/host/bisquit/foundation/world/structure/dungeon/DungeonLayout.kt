package host.bisquit.foundation.world.structure.dungeon

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.nbt.CompoundTag
import net.minecraft.util.RandomSource
import net.minecraft.world.level.levelgen.structure.BoundingBox
import kotlin.jvm.optionals.getOrNull
import kotlin.math.max
import kotlin.math.pow

enum class DungeonPieceKind { ENTRANCE, CORRIDOR, EMPTY, SPAWNER, CHEST, BOSS, TREASURE }

data class DungeonRoom(
    val kind: DungeonPieceKind,
    val x: Int,
    val y: Int,
    val z: Int,
    val sizeX: Int,
    val sizeY: Int,
    val sizeZ: Int,
    val direction: Direction,
    val crater: Boolean = false,
    val exit: Direction? = null,
    val chest: BlockPos? = null,
    val surfaceTop: Int = 150,
) {
    fun bounds() = BoundingBox(x, y, z, x + sizeX, y + sizeY, z + sizeZ)
    fun center(height: Int) = BlockPos(x + sizeX / 2, y + height, z + sizeZ / 2)

    fun save(tag: CompoundTag) {
        tag.putString("Kind", kind.name)
        tag.putInt("X", x)
        tag.putInt("Y", y)
        tag.putInt("Z", z)
        tag.putInt("SizeX", sizeX)
        tag.putInt("SizeY", sizeY)
        tag.putInt("SizeZ", sizeZ)
        tag.putInt("Direction", direction.get2DDataValue())
        tag.putBoolean("Crater", crater)
        tag.putInt("SurfaceTop", surfaceTop)
        exit?.let { tag.putInt("Exit", it.get2DDataValue()) }
        chest?.let { tag.putLong("Chest", it.asLong()) }
    }

    companion object {
        fun load(tag: CompoundTag) = DungeonRoom(
            DungeonPieceKind.valueOf(tag.getStringOr("Kind", "")), tag.getIntOr("X", 0), tag.getIntOr("Y", 0), tag.getIntOr("Z", 0),
            tag.getIntOr("SizeX", 0), tag.getIntOr("SizeY", 0), tag.getIntOr("SizeZ", 0), Direction.from2DDataValue(tag.getIntOr("Direction", 0)),
            tag.getBooleanOr("Crater", false), tag.getInt("Exit").map(Direction::from2DDataValue).getOrNull(),
            tag.getLong("Chest").map(BlockPos::of).getOrNull(),
            tag.getIntOr("SurfaceTop", 150),
        )
    }
}

/**
 * Builds the complete chain before any chunk is placed, including the absolute treasure link. Chains that end before their
 * treasure room are retried from the same random stream; empty if none of [ATTEMPTS] completes.
 */
object DungeonLayout {
    fun build(configuration: DungeonConfiguration, random: RandomSource, x: Int, z: Int): List<DungeonRoom> {
        val rules = configuration.layout
        val entrance = configuration.entrance
        val initial = when (rules.entrance) {
            EntranceStyle.CRATER -> {
                entrance.size.sample(random)
                entrance.size.sample(random)
                random.nextInt(4)
                DungeonRoom(DungeonPieceKind.ENTRANCE, x - entrance.radius, rules.y + entrance.craterOffset, z - entrance.radius,
                    entrance.radius * 2, 150 - rules.y - entrance.craterOffset, entrance.radius * 2, Direction.SOUTH, crater = true)
            }
            EntranceStyle.SHAFT -> {
                val sx = entrance.size.sample(random)
                val sy = entrance.height.sample(random)
                val sz = entrance.size.sample(random)
                DungeonRoom(DungeonPieceKind.ENTRANCE, x - sx / 2, rules.y, z - sz / 2,
                    sx / 2 * 2, sy, sz / 2 * 2, horizontal(random))
            }
            EntranceStyle.LAVA -> DungeonRoom(DungeonPieceKind.ENTRANCE, x - entrance.size.min / 2, rules.y + entrance.floorOffset,
                z - entrance.size.min / 2, entrance.size.min, entrance.height.sample(random), entrance.size.min, horizontal(random))
        }
        repeat(ATTEMPTS) {
            val rooms = mutableListOf(initial)
            if (rules.entrance == EntranceStyle.CRATER) {
                val sx = entrance.size.sample(random)
                val sz = entrance.size.sample(random)
                rooms += DungeonRoom(DungeonPieceKind.ENTRANCE, x - sx / 2, rules.y, z - sz / 2, sx, entrance.height.sample(random), sz, horizontal(random))
            }
            while (true) {
                val previous = rooms.last()
                val next = if (previous.kind == DungeonPieceKind.CORRIDOR) {
                    nextRoom(configuration, rooms, random, x, z)
                } else if (previous.kind != DungeonPieceKind.TREASURE) {
                    corridor(configuration, rooms, random, x, z)
                } else null
                if (next == null) break
                if (previous.kind != DungeonPieceKind.CORRIDOR) rooms[rooms.lastIndex] = previous.copy(exit = next.direction.opposite)
                rooms += next
            }
            if (rooms.size >= 4 && rooms.last().kind == DungeonPieceKind.TREASURE && rooms[rooms.size - 3].kind == DungeonPieceKind.BOSS) {
                val boss = rooms.size - 3
                rooms[boss] = rooms[boss].copy(chest = rooms.last().center(1))
                return rooms
            }
        }
        return emptyList()
    }

    private const val REACH = 8
    private const val ATTEMPTS = 100

    private fun horizontal(random: RandomSource) = arrayOf(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST)[random.nextInt(4)]

    private fun initialBounds(configuration: DungeonConfiguration, initial: DungeonRoom, x: Int, z: Int) = when (configuration.layout.entrance) {
        EntranceStyle.CRATER -> initial.bounds()
        EntranceStyle.SHAFT -> configuration.entrance.radius.let { radius -> BoundingBox(x - radius, configuration.layout.y, z - radius, x + radius, 150,
            z + radius) }
        EntranceStyle.LAVA -> configuration.entrance.radius.let { radius -> BoundingBox(x - radius,
            configuration.layout.y + configuration.entrance.floorOffset, z - radius, x + radius - 1, 150, z + radius) }
    }

    /**
     * Whether [candidate] cannot be placed: it overlaps an earlier room, or leaves the chunks within [REACH] of the start chunk,
     * the only ones vanilla builds a structure's pieces in.
     */
    private fun blocked(configuration: DungeonConfiguration, rooms: List<DungeonRoom>, candidate: BoundingBox, x: Int, z: Int): Boolean {
        val chunkX = x shr 4
        val chunkZ = z shr 4
        if (candidate.minX() < (chunkX - REACH) * 16 || candidate.maxX() > (chunkX + REACH) * 16 + 15 ||
            candidate.minZ() < (chunkZ - REACH) * 16 || candidate.maxZ() > (chunkZ + REACH) * 16 + 15) return true
        return rooms.dropLast(1).withIndex().any { (index, room) ->
            val bounds = if (index == 0) initialBounds(configuration, room, x, z) else room.bounds()
            if (configuration.layout.style == LayoutStyle.ASMODEUS) bounds.intersects(candidate.minX(), candidate.minZ(), candidate.maxX(), candidate.maxZ())
            else bounds.intersects(candidate)
        }
    }

    private fun extension(room: DungeonRoom, direction: Direction, length: Int, width: Int, y: Int, height: Int): BoundingBox {
        val sx = if (direction.axis == Direction.Axis.X) length else width
        val sz = if (direction.axis == Direction.Axis.Z) length else width
        val x = when (direction) {
            Direction.EAST -> room.x + room.sizeX
            Direction.WEST -> room.x - sx
            else -> room.x + room.sizeX / 2 - sx / 2
        }
        val z = when (direction) {
            Direction.SOUTH -> room.z + room.sizeZ
            Direction.NORTH -> room.z - sz
            else -> room.z + room.sizeZ / 2 - sz / 2
        }
        return BoundingBox(x, y, z, x + sx, y + height, z + sz)
    }

    private fun corridor(configuration: DungeonConfiguration, rooms: List<DungeonRoom>, random: RandomSource, x: Int, z: Int): DungeonRoom? {
        val rules = configuration.layout
        val parent = rooms.last()
        val entrance = parent.kind == DungeonPieceKind.ENTRANCE
        val small = parent.kind == DungeonPieceKind.BOSS
        val width = if (entrance) rules.entranceWidth else if (small) rules.treasureWidth else rules.width
        var randomDirection = if (rules.style == LayoutStyle.GALACTICRAFT) random.nextInt(3) else 0
        repeat(if (entrance) configuration.entrance.corridorAttempts else 10) {
            val direction = if (rules.style == LayoutStyle.GALACTICRAFT) {
                Direction.from2DDataValue((parent.direction.opposite.get2DDataValue() + 1 + randomDirection++) % 4)
            } else {
                val roll = random.nextInt(4)
                Direction.from2DDataValue((if (roll == parent.direction.opposite.get2DDataValue()) roll + 1 else roll) % 4)
            }
            val bounds = extension(parent, direction, rules.length.sample(random), width, rules.y, rules.hallwayHeight)
            if (!blocked(configuration, rooms, bounds, x, z)) return DungeonRoom(
                DungeonPieceKind.CORRIDOR, bounds.minX(), rules.y, bounds.minZ(), bounds.maxX() - bounds.minX(),
                if (small) rules.treasureHeight else rules.hallwayHeight, bounds.maxZ() - bounds.minZ(), direction,
            )
        }
        return null
    }

    private fun nextRoom(configuration: DungeonConfiguration, rooms: List<DungeonRoom>, random: RandomSource, x: Int, z: Int): DungeonRoom? {
        val rules = configuration.layout
        val parent = rooms.last()
        val count = rooms.size - 1
        val treasure = count > (if (rules.style == LayoutStyle.GALACTICRAFT) 10 else 2) && rooms[rooms.size - 2].kind == DungeonPieceKind.BOSS
        val boss = !treasure && if (rules.style == LayoutStyle.GALACTICRAFT) {
            count > 25 || count > 10 && random.nextInt(max((20.0 / (count - 10)).toInt(), 1)) == 0
        } else random.nextInt(max((1.0 / (count / 55.0).pow(2)).toInt(), 5)) == 0
        var sx: Int
        var sy: Int
        var sz: Int
        val kind: DungeonPieceKind
        if (boss || treasure) {
            kind = if (boss) DungeonPieceKind.BOSS else DungeonPieceKind.TREASURE
            sx = if (boss) configuration.boss.size.sample(random) else random.nextInt(4) + 6
            sy = if (boss) configuration.boss.height.sample(random) else rules.roomHeight
            sz = if (boss) configuration.boss.size.sample(random) else random.nextInt(4) + 6
        } else {
            sx = rules.roomSize.sample(random)
            sz = rules.roomSize.sample(random)
            val preliminary = extension(parent, parent.direction, sx, sz, rules.y, rules.hallwayHeight)
            if (blocked(configuration, rooms, preliminary, x, z)) return null
            kind = if (rules.alternatingSpawners) {
                if (rooms.getOrNull(rooms.size - 2)?.kind != DungeonPieceKind.SPAWNER) DungeonPieceKind.SPAWNER
                else if (random.nextInt(2) == 0) DungeonPieceKind.EMPTY else DungeonPieceKind.CHEST
            } else when (random.nextInt(3)) {
                0 -> DungeonPieceKind.SPAWNER
                1 -> DungeonPieceKind.CHEST
                else -> DungeonPieceKind.EMPTY
            }
            sy = rules.roomHeight
            if (rules.style == LayoutStyle.ASMODEUS && !rules.alternatingSpawners) {
                val size = when (kind) {
                    DungeonPieceKind.SPAWNER -> rules.spawnerSize
                    DungeonPieceKind.CHEST -> rules.chestSize
                    else -> rules.roomSize
                }
                sx = size.sample(random)
                sz = size.sample(random)
            } else {
                return DungeonRoom(kind, preliminary.minX(), rules.y, preliminary.minZ(),
                    preliminary.maxX() - preliminary.minX(), sy, preliminary.maxZ() - preliminary.minZ(), parent.direction)
            }
        }
        val bounds = extension(parent, parent.direction, if (parent.direction.axis == Direction.Axis.X) sx else sz,
            if (parent.direction.axis == Direction.Axis.X) sz else sx, rules.y, rules.hallwayHeight)
        if (blocked(configuration, rooms, bounds, x, z)) return null
        return DungeonRoom(kind, bounds.minX(), rules.y + if (boss) configuration.boss.floorOffset else 0,
            bounds.minZ(), sx, sy, sz, parent.direction)
    }
}
