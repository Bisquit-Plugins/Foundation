package host.bisquit.foundation.world.settlement

import host.bisquit.foundation.world.asteroids.AsteroidFieldGenerator
import host.bisquit.foundation.world.asteroids.AsteroidTerrain
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.nbt.CompoundTag
import net.minecraft.util.RandomSource
import net.minecraft.world.level.levelgen.structure.BoundingBox
import net.minecraft.world.level.levelgen.structure.Structure
import java.util.Optional
import kotlin.math.sqrt

internal enum class BaseType(val height: Int, val width: Int) { HUMANOID(5, 3), AVIAN(4, 3), TUNNELER(4, 4) }
internal enum class RoomType { ENGINEERING, POWER, STORE, EMPTY, MEDICAL, CREW, CRYO, CONTROL }

internal data class BaseConfiguration(val y: Int, val baseType: BaseType, val hangar: Boolean, val roomDepth: Int,
                                      val roomsNo: Int, val roomTypes: List<RoomType>) {
    val wall by lazy { state(if (baseType == BaseType.HUMANOID) "tin_decoration_block_2" else "moon_rock") }
    val roomHeight get() = if (hangar) 6 else baseType.height
    val corridorWidth get() = if (hangar) 7 else baseType.width
    val roomsOnSide get() = if (hangar) 2 else roomsNo
    val corridorLength get() = roomsOnSide * 6 + 4
    fun room(index: Int) = roomTypes[index % roomTypes.size]
    fun save() = CompoundTag().apply {
        putInt("Y", y); putInt("Type", baseType.ordinal); putBoolean("Hangar", hangar)
        putInt("Depth", roomDepth); putInt("Rooms", roomsNo); putIntArray("RoomTypes", roomTypes.map { it.ordinal }.toIntArray())
    }
    companion object {
        fun random(y: Int, random: RandomSource): BaseConfiguration {
            val height = y - 2 + random.nextInt(5)
            val type = BaseType.entries[random.nextInt(3)]
            val hangar = random.nextInt(3) == 0
            val depth = if (hangar) 7 else random.nextInt(3) + 5
            val rooms = random.nextInt(2) + 2
            val types = MutableList(if (hangar) 8 else rooms * 6) { RoomType.entries[it % RoomType.entries.size] }
            for (i in types.lastIndex downTo 1) {
                val index = random.nextInt(i + 1)
                val swap = types[i]; types[i] = types[index]; types[index] = swap
            }
            if (hangar && types.take(4).none { it == RoomType.STORE }) types[random.nextInt(4)] = RoomType.STORE
            return BaseConfiguration(height, type, hangar, depth, rooms, types)
        }
        fun load(tag: CompoundTag) = BaseConfiguration(tag.getIntOr("Y", 0), BaseType.entries[tag.getIntOr("Type", 0)], tag.getBooleanOr("Hangar", false),
            tag.getIntOr("Depth", 0), tag.getIntOr("Rooms", 0), tag.getIntArray("RoomTypes").orElseGet { IntArray(0) }.map { RoomType.entries[it] })
    }
}

internal class AbandonedBase(settings: StructureSettings) : Structure(settings) {
    override fun type() = Settlements.ABANDONED_BASE.get()
    override fun findGenerationPoint(context: GenerationContext): Optional<GenerationStub> {
        val chunk = context.chunkPos()
        val origin = BlockPos(chunk.middleBlockX, 148, chunk.middleBlockZ)
        val generator = context.chunkGenerator() as? AsteroidFieldGenerator
        val asteroid = generator?.let {
            val terrain = AsteroidTerrain(it.field.value(), context.seed())
            (-8..8).flatMap { x -> (-8..8).flatMap { z -> terrain.centers(chunk.x + x, chunk.z + z) } }.minByOrNull { center ->
                val dx = center.position.x.toLong() - origin.x
                val dz = center.position.z.toLong() - origin.z
                dx * dx + dz * dz
            }
        }
        val anchor = asteroid?.position ?: origin
        val config = BaseConfiguration.random(if (asteroid == null) 148 else anchor.y - 10, context.random())
        return Optional.of(GenerationStub(BlockPos(anchor.x, config.y, anchor.z)) { builder ->
            BaseLayout(config, context.random(), anchor.x, anchor.z, asteroid?.let { it.radius - 5 } ?: 15).pieces.forEach(builder::addPiece)
        })
    }
    companion object { val CODEC = simpleCodec(::AbandonedBase) }
}

internal class BaseLayout(val configuration: BaseConfiguration, random: RandomSource, x: Int, z: Int, asteroidSize: Int) {
    val pieces = mutableListOf<BasePiece>()
    init {
        val size = asteroidSize.coerceAtLeast(1)
        val offset = size * sqrt(size.toDouble()).toInt() / 4 - if (configuration.hangar) 6 else 0
        val direction = listOf(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST)[random.nextInt(4)]
        deck(x + direction.stepX * offset, configuration.y, z + direction.stepZ * offset, direction, 1, random)
    }

    private fun deck(x: Int, y: Int, z: Int, direction: Direction, tier: Int, random: RandomSource) {
        val ns = direction.axis == Direction.Axis.Z
        var sx = if (ns) configuration.corridorWidth + 1 else configuration.corridorLength
        var sz = if (ns) configuration.corridorLength else configuration.corridorWidth + 1
        val sy = configuration.roomHeight + 1
        var minX = x - sx / 2
        var minZ = z - sz / 2
        val largeA = random.nextInt(configuration.roomsOnSide - 1)
        val largeB = largeA + 1 + random.nextInt(configuration.roomsOnSide - largeA - 1)
        // Upper decks are drawn before the lower deck's rooms.
        val upper = if (tier == 1) {
            val saved = pieces.toList()
            pieces.clear()
            if (configuration.hangar) deck(x, y + sy + 1, z, direction, 6, random)
            else { deck(x, y + sy, z, direction, 0, random); deck(x, y + sy * 2, z, direction, 2, random) }
            pieces.toList().also { pieces.clear(); pieces.addAll(saved) }
        } else emptyList()
        if ((tier and 4) == 4) {
            if (ns) sx += 4 else sz += 4
            minX = x - sx / 2; minZ = z - sz / 2
            when (direction) {
                Direction.NORTH -> sz++
                Direction.SOUTH -> { minZ--; sz++ }
                Direction.WEST -> sx++
                else -> { minX--; sx++ }
            }
        }
        val data = baseData(configuration, BoundingBox(minX, y, minZ, minX + sx, y + sy, minZ + sz), direction, sx, sy, sz)
        data.details.putInt("Tier", tier); data.details.putInt("LargeA", largeA); data.details.putInt("LargeB", largeB)
        val deck = if (tier == 1) BaseStart(data) else BaseDeck(data)
        pieces.add(deck)
        var index = when (tier) { 1 -> 0; 2 -> configuration.roomsOnSide * 4; else -> configuration.roomsOnSide * 2 }
        val depth = configuration.roomDepth + (if (tier == 0) 1 else 0) - (if ((tier and 4) == 4) 2 else 0)
        var leftX = if (ns) minX + sx + 1 else minX
        var leftZ = if (ns) minZ else minZ + sz + 1
        var rightX = if (ns) minX - depth - 1 else minX
        var rightZ = if (ns) minZ else minZ - depth - 1
        if ((tier and 4) == 4 && direction == Direction.SOUTH) { leftZ++; rightZ++ }
        if ((tier and 4) == 4 && direction == Direction.EAST) { leftX++; rightX++ }
        for (i in 0 until configuration.roomsOnSide) {
            val length = if (i == largeA || i == largeB) 8 else 6
            for (left in listOf(true, false)) {
                val entrance = if (ns) { if (left) Direction.WEST else Direction.EAST } else { if (left) Direction.SOUTH else Direction.NORTH }
                val rx = if (left) leftX else rightX
                val rz = if (left) leftZ else rightZ
                val rsx = if (ns) depth else length
                val rsz = if (ns) length else depth
                val room = baseData(configuration, BoundingBox(rx, y, rz, rx + rsx, y + sy, rz + rsz), entrance.opposite, rsx, sy, rsz)
                room.details.putInt("Room", configuration.room(index).ordinal)
                room.details.putInt("Tier", tier)
                room.details.putBoolean("Near", if (left) index == 0 else index == configuration.roomsOnSide - 1)
                room.details.putBoolean("Far", if (left) index == configuration.roomsOnSide - 1 else index == 0)
                pieces.add(BaseRoom(room)); index++
            }
            if (ns) { leftZ += length; rightZ += length } else { leftX += length; rightX += length }
        }
        if (configuration.hangar && tier == 1) {
            val hx = when (direction) { Direction.NORTH, Direction.SOUTH -> minX + (sx - 26) / 2; Direction.WEST -> minX + sx + 1; else -> minX - 43 }
            val hz = when (direction) { Direction.NORTH -> minZ + sz + 1; Direction.SOUTH -> minZ - 43; else -> minZ + (sz - 26) / 2 }
            val hsx = if (ns) 26 else 42
            val hsz = if (ns) 42 else 26
            pieces.add(BaseHangar(baseData(configuration, BoundingBox(hx, y, hz, hx + hsx, y + 15, hz + hsz), direction.opposite, hsx, 15, hsz)))
        }
        if ((configuration.hangar || configuration.baseType == BaseType.HUMANOID) && tier == 1) {
            var px = minX; var pz = minZ; var psx = sx; var psz = sz
            when (direction) {
                Direction.NORTH -> { pz++; psz--; if (!configuration.hangar) psz-- }
                Direction.SOUTH -> { psz--; if (!configuration.hangar) { pz++; psz-- } }
                Direction.WEST -> { px++; psx--; if (!configuration.hangar) psx-- }
                else -> { psx--; if (!configuration.hangar) { px++; psx-- } }
            }
            pieces.add(BasePlate(baseData(configuration, BoundingBox(px, y - 1, pz, px + psx, y - 1, pz + psz), direction, psx, 1, psz)))
        }
        pieces.addAll(upper)
    }
}

internal fun baseData(config: BaseConfiguration, box: BoundingBox, direction: Direction, sx: Int, sy: Int, sz: Int) =
    PieceData(box, direction, details = CompoundTag().apply {
        put("Config", config.save()); putIntArray("Size", intArrayOf(sx, sy, sz))
    })
