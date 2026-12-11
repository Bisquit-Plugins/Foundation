package host.bisquit.foundation.world.settlement

import host.bisquit.foundation.admin.AdminConfig
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.util.RandomSource
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.level.levelgen.structure.BoundingBox
import net.minecraft.world.level.levelgen.structure.Structure
import java.util.Optional
import kotlin.math.abs
import kotlin.math.max

internal class MoonVillage(settings: StructureSettings) : Structure(settings) {
    override fun type() = Settlements.MOON_VILLAGE.get()
    override fun findGenerationPoint(context: GenerationContext): Optional<GenerationStub> {
        if (AdminConfig.disableMoonVillages.get()) return Optional.empty()
        val x = context.chunkPos().minBlockX + 2
        val z = context.chunkPos().minBlockZ + 2
        return Optional.of(GenerationStub(BlockPos(x, 64, z)) { builder ->
            VillageLayout(context.random(), x, z).pieces.forEach { piece ->
                piece.ground { bx, bz ->
                    context.chunkGenerator().getFirstFreeHeight(bx, bz, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState())
                }
                builder.addPiece(piece)
            }
        })
    }
    companion object { val CODEC = simpleCodec(::MoonVillage) }
}

internal data class VillageWeight(val kind: String, val limit: Int, var count: Int = 0)

internal class VillageLayout(private val random: RandomSource, x: Int, z: Int) {
    val weights = listOf(
        VillageWeight("moon_wood_hut", ((2 + random.nextInt(4)) / 1.5).toInt()),
        VillageWeight("moon_field", ((3 + random.nextInt(3)) / 1.5).toInt()),
        VillageWeight("moon_field_2", ((3 + random.nextInt(3)) / 1.5).toInt()),
        VillageWeight("moon_house", ((3 + random.nextInt(2)) / 1.5).toInt()),
    )
    private val available = weights.toMutableList()
    private var previous: VillageWeight? = null
    private val roads = mutableListOf<VillagePath>()
    val start = VillageStart(PieceData(BoundingBox(x, 64, z, x + 5, 78, z + 5),
        Direction.from2DDataValue(random.nextInt(4))))
    val pieces = mutableListOf<SettlementPiece>(start)

    init {
        val b = start.boundingBox
        road(b.minX() - 1, b.maxY() - 4, b.minZ() + 1, Direction.WEST, 0)
        road(b.maxX() + 1, b.maxY() - 4, b.minZ() + 1, Direction.EAST, 0)
        road(b.minX() + 1, b.maxY() - 4, b.minZ() - 1, Direction.NORTH, 0)
        road(b.minX() + 1, b.maxY() - 4, b.maxZ() + 1, Direction.SOUTH, 0)
        while (roads.isNotEmpty()) branch(roads.removeAt(random.nextInt(roads.size)))
    }

    private fun inside(x: Int, z: Int) = abs(x - start.boundingBox.minX()) <= 112 && abs(z - start.boundingBox.minZ()) <= 112
    private fun free(box: BoundingBox) = pieces.none { it.boundingBox.intersects(box) }
    private fun box(x: Int, y: Int, z: Int, width: Int, height: Int, length: Int, direction: Direction) =
        BoundingBox.orientBox(x, y, z, 0, 0, 0, width, height, length, direction)

    private fun building(x: Int, y: Int, z: Int, direction: Direction, depth: Int): SettlementPiece? {
        if (depth > 50 || !inside(x, z) || available.none { it.count < it.limit }) return null
        repeat(5) {
            var draw = random.nextInt(available.size * 5)
            for (weight in available.toList()) {
                draw -= 5
                if (draw >= 0) continue
                if (weight.count >= weight.limit || weight === previous && available.size > 1) break
                val house = weight.kind == "moon_house" || weight.kind == "moon_wood_hut"
                val b = if (house) box(x, y, z, 17, 9, 17, direction) else box(x, y, z, 13, 4, 9, direction)
                if (free(b) && (weight.kind != "moon_field_2" || b.minY() > 10)) {
                    val data = PieceData(b, direction, depth + 1)
                    val piece = when (weight.kind) {
                        "moon_house" -> VillageHouse(data)
                        "moon_wood_hut" -> VillageWoodHut(data)
                        "moon_field" -> VillageField(data)
                        else -> VillageField2(data.apply { details.putIntArray("Crops", IntArray(4) { random.nextInt(5) }) })
                    }
                    weight.count++
                    previous = weight
                    if (weight.count >= weight.limit) available.remove(weight)
                    pieces.add(piece)
                    return piece
                }
            }
        }
        val b = box(x, y, z, 3, 4, 2, direction)
        return if (free(b)) VillageTorch(PieceData(b, direction, depth + 1)).also(pieces::add) else null
    }

    private fun road(x: Int, y: Int, z: Int, direction: Direction, depth: Int) {
        if (depth > 3 || !inside(x, z)) return
        var length = 7 * (3 + random.nextInt(3))
        while (length >= 7) {
            val b = box(x, y, z, 3, 3, length, direction)
            if (free(b) && b.minY() > 10) {
                val piece = VillagePath(PieceData(b, direction, depth))
                pieces.add(piece)
                roads.add(piece)
                return
            }
            length -= 7
        }
    }

    private fun branch(path: VillagePath) {
        val b = path.boundingBox
        val ns = path.direction.axis == Direction.Axis.Z
        var hasBuilding = false
        for (side in 0..1) {
            var offset = random.nextInt(5)
            while (offset < max(b.xSpan, b.zSpan) - 8) {
                val next = if (ns) building(if (side == 0) b.minX() - 1 else b.maxX() + 1, b.minY(), b.minZ() + offset,
                    if (side == 0) Direction.WEST else Direction.EAST, path.genDepth)
                else building(b.minX() + offset, b.minY(), if (side == 0) b.minZ() - 1 else b.maxZ() + 1,
                    if (side == 0) Direction.NORTH else Direction.SOUTH, path.genDepth)
                if (next != null) { offset += max(next.boundingBox.xSpan, next.boundingBox.zSpan); hasBuilding = true }
                offset += 2 + random.nextInt(5)
            }
        }
        for (side in 0..1) if (hasBuilding && random.nextInt(3) > 0) {
            when (path.direction) {
                Direction.SOUTH -> road(if (side == 0) b.minX() - 1 else b.maxX() + 1, b.minY(), b.maxZ() - 2,
                    if (side == 0) Direction.WEST else Direction.EAST, path.genDepth)
                Direction.WEST -> road(b.minX(), b.minY(), if (side == 0) b.minZ() - 1 else b.maxZ() + 1,
                    if (side == 0) Direction.NORTH else Direction.SOUTH, path.genDepth)
                Direction.NORTH -> road(if (side == 0) b.minX() - 1 else b.maxX() + 1, b.minY(), b.minZ(),
                    if (side == 0) Direction.WEST else Direction.EAST, path.genDepth)
                Direction.EAST -> road(b.maxX() - 2, b.minY(), if (side == 0) b.minZ() - 1 else b.maxZ() + 1,
                    if (side == 0) Direction.NORTH else Direction.SOUTH, path.genDepth)
                else -> Unit
            }
        }
    }
}
