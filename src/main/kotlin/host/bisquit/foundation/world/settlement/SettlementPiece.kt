package host.bisquit.foundation.world.settlement

import host.bisquit.foundation.Foundation
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.util.RandomSource
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.Mob
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.level.StructureManager
import net.minecraft.world.level.WorldGenLevel
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.StairBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.chunk.ChunkGenerator
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.level.levelgen.structure.BoundingBox
import net.minecraft.world.level.levelgen.structure.StructurePiece
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext
import java.util.concurrent.ConcurrentHashMap

private val settlementBlocks = ConcurrentHashMap<String, Block>()

/** A block of this mod by id, remembered once registered; pieces look the same few up for every block they place. */
internal fun settlementBlock(id: String): Block = settlementBlocks[id]
    ?: BuiltInRegistries.BLOCK.getValue(Foundation.id(id)).also { if (it !== Blocks.AIR) settlementBlocks[id] = it }
internal fun state(id: String) = settlementBlock(id).defaultBlockState()

internal data class PieceData(
    val box: BoundingBox, val direction: Direction = Direction.NORTH, val depth: Int = 0,
    val details: CompoundTag = CompoundTag(),
) {
    companion object {
        fun load(tag: CompoundTag) = PieceData(
            tag.read("BB", BoundingBox.CODEC).orElseThrow(),
            Direction.from3DDataValue(tag.getCompoundOrEmpty("Settlement").getIntOr("Direction", 0)), tag.getIntOr("GD", 0),
            tag.getCompoundOrEmpty("Settlement"),
        )
    }
}

internal abstract class SettlementPiece(val kind: String, val data: PieceData) :
    StructurePiece(Settlements.pieceTypes.getValue(kind).get(), data.depth, data.box) {
    var grounded = data.details.getBooleanOr("Grounded", false)
    var villagersSpawned = data.details.getIntOr("Villagers", 0)
    val direction get() = data.direction
    init { orientation = direction }

    override fun addAdditionalSaveData(context: StructurePieceSerializationContext, tag: CompoundTag) {
        data.details.putBoolean("Grounded", grounded)
        data.details.putInt("Villagers", villagersSpawned)
        data.details.putInt("Direction", direction.ordinal)
        tag.put("Settlement", data.details)
    }

    override fun postProcess(level: WorldGenLevel, structures: StructureManager, generator: ChunkGenerator,
                             random: RandomSource, bounds: BoundingBox, chunk: ChunkPos, pivot: BlockPos) {
        build(Placement(level, random, bounds, this))
    }

    abstract fun build(p: Placement)

    fun position(x: Int, y: Int, z: Int): BlockPos = getWorldPos(x, y, z).immutable()

    /** Whether the column at piece coordinates [x], [z] lies inside [bounds] horizontally. */
    fun columnInside(x: Int, z: Int, bounds: BoundingBox) = getWorldX(x, z) in bounds.minX()..bounds.maxX() && getWorldZ(x, z) in bounds.minZ()..bounds.maxZ()

    /** The world box of a piece-coordinate box; pieces only translate, turn and mirror, so its corners bound it. */
    fun worldBox(x1: Int, y1: Int, z1: Int, x2: Int, y2: Int, z2: Int): BoundingBox = BoundingBox.fromCorners(getWorldPos(x1, y1, z1), getWorldPos(x2, y2, z2))
    /** Places [state] like vanilla pieces do; stairs are reshaped once their chunk is complete, so neighbouring flights form corners. */
    fun put(level: WorldGenLevel, state: BlockState, x: Int, y: Int, z: Int, bounds: BoundingBox) {
        placeBlock(level, state, x, y, z, bounds)
        val pos = getWorldPos(x, y, z)
        if (state.block is StairBlock && bounds.isInside(pos)) level.getChunk(pos).markPosForPostProcessing(pos)
    }

    /** How far above the mean ground of its footprint the piece's top sits, or null for a piece that keeps its layout height. */
    open val groundOffset: Int? get() = null

    /**
     * Moves the piece onto the mean [height] of its whole footprint. Layouts call it before any chunk is built, so every chunk
     * builds the piece at the same height whichever generates first.
     */
    fun ground(height: (x: Int, z: Int) -> Int) {
        val offset = groundOffset ?: return
        val box = boundingBox
        var sum = 0L
        // Chunk by chunk, so generators that answer from a generated chunk build each one once.
        for (cx in (box.minX() shr 4)..(box.maxX() shr 4)) for (cz in (box.minZ() shr 4)..(box.maxZ() shr 4))
            for (x in maxOf(box.minX(), cx * 16)..minOf(box.maxX(), cx * 16 + 15))
                for (z in maxOf(box.minZ(), cz * 16)..minOf(box.maxZ(), cz * 16 + 15)) sum += height(x, z)
        box.move(0, (sum / (box.xSpan * box.zSpan)).toInt() - box.maxY() + offset, 0)
        grounded = true
    }

    /** Grounds a piece saved before it was grounded on the part of its footprint in [p]'s chunk; false if none of it is there. */
    fun ground(p: Placement): Boolean {
        if (grounded) return true
        val offset = groundOffset ?: return true
        var sum = 0
        var count = 0
        for (x in boundingBox.minX()..boundingBox.maxX()) for (z in boundingBox.minZ()..boundingBox.maxZ()) {
            if (x in p.bounds.minX()..p.bounds.maxX() && z in p.bounds.minZ()..p.bounds.maxZ()) {
                sum += p.level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z)
                count++
            }
        }
        if (count == 0) return false
        boundingBox.move(0, sum / count - boundingBox.maxY() + offset, 0)
        grounded = true
        return true
    }
}

/** All writes, including inventories and entities, are limited to the current structure chunk. */
internal class Placement(val level: WorldGenLevel, val random: RandomSource, val bounds: BoundingBox, val piece: SettlementPiece) {
    val direction get() = piece.direction
    fun put(state: BlockState, x: Int, y: Int, z: Int) = piece.put(level, state, x, y, z, bounds)
    fun columnInside(x: Int, z: Int) = piece.columnInside(x, z, bounds)
    fun points(state: BlockState, vararg coordinates: Int) {
        for (i in coordinates.indices step 3) put(state, coordinates[i], coordinates[i + 1], coordinates[i + 2])
    }
    fun fill(x1: Int, y1: Int, z1: Int, x2: Int, y2: Int, z2: Int, outside: BlockState, inside: BlockState = outside) {
        if (x1 > x2 || y1 > y2 || z1 > z2 || !piece.worldBox(x1, y1, z1, x2, y2, z2).intersects(bounds)) return
        for (y in y1..y2) for (x in x1..x2) for (z in z1..z2)
            put(if (x == x1 || x == x2 || y == y1 || y == y2 || z == z1 || z == z2) outside else inside, x, y, z)
    }
    fun air(x1: Int, y1: Int, z1: Int, x2: Int, y2: Int, z2: Int) = fill(x1, y1, z1, x2, y2, z2, Blocks.AIR.defaultBlockState())
    fun clearUp(x: Int, y: Int, z: Int) {
        var pos = piece.position(x, y, z)
        if (!bounds.isInside(pos)) return
        while (pos.y <= level.maxY && !level.isEmptyBlock(pos)) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2)
            pos = pos.above()
        }
    }
    fun fillDown(state: BlockState, x: Int, y: Int, z: Int) {
        var pos = piece.position(x, y, z)
        if (!bounds.isInside(pos)) return
        while (pos.y > level.minY + 1 && (level.isEmptyBlock(pos) || !level.getFluidState(pos).isEmpty)) {
            level.setBlock(pos, state, 2)
            pos = pos.below()
        }
    }
    fun villagers(x: Int, y: Int, z: Int, count: Int) {
        while (piece.villagersSpawned < count) {
            val pos = piece.position(x + piece.villagersSpawned, y, z).offset(random.nextInt(3) - 1, 0, random.nextInt(3) - 1)
            if (!bounds.isInside(pos)) break
            val entity = BuiltInRegistries.ENTITY_TYPE.getValue(Foundation.id("alien_villager")).create(level.level, EntitySpawnReason.STRUCTURE) ?: return
            entity.snapTo(pos.x + 0.5, pos.y.toDouble(), pos.z + 0.5, 0f, 0f)
            if (entity is Mob) entity.setPersistenceRequired()
            level.addFreshEntity(entity)
            piece.villagersSpawned++
        }
    }
}
