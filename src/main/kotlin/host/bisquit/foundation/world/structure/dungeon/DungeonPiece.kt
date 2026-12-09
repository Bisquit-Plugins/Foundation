package host.bisquit.foundation.world.structure.dungeon

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtOps
import net.minecraft.resources.ResourceKey
import net.minecraft.util.RandomSource
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.level.StructureManager
import net.minecraft.world.level.WorldGenLevel
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.ChestBlock
import net.minecraft.world.level.block.Mirror
import net.minecraft.world.level.block.entity.ChestBlockEntity
import net.minecraft.world.level.block.entity.SpawnerBlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.chunk.ChunkGenerator
import net.minecraft.world.level.levelgen.structure.BoundingBox
import net.minecraft.world.level.levelgen.structure.StructurePiece
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext
import host.bisquit.foundation.dungeon.DungeonChestBlockEntity

abstract class DungeonPiece(val configuration: DungeonConfiguration, val room: DungeonRoom) :
    StructurePiece(DungeonStructures.type(room.kind), 0, pieceBounds(configuration, room)) {

    protected val palette get() = configuration.palette
    protected val sx get() = room.sizeX
    protected val sy get() = room.sizeY
    protected val sz get() = room.sizeZ
    protected val air get() = Blocks.AIR.defaultBlockState()

    override fun addAdditionalSaveData(context: StructurePieceSerializationContext, tag: CompoundTag) {
        tag.put("Configuration", DungeonConfiguration.CODEC.encodeStart(NbtOps.INSTANCE, configuration).orThrow)
        room.save(tag)
    }

    final override fun postProcess(level: WorldGenLevel, structures: StructureManager, generator: ChunkGenerator,
        random: RandomSource, clip: BoundingBox, chunk: ChunkPos, origin: BlockPos) = generate(level, random, clip)

    abstract fun generate(level: WorldGenLevel, random: RandomSource, clip: BoundingBox)

    fun position(x: Int, y: Int, z: Int) = BlockPos(room.x + x, room.y + y, room.z + z)

    protected fun put(level: WorldGenLevel, clip: BoundingBox, state: BlockState, x: Int, y: Int, z: Int) {
        val pos = position(x, y, z)
        if (!clip.isInside(pos)) return
        level.setBlock(pos, state, 2)
        if (!state.fluidState.isEmpty) level.scheduleTick(pos, state.fluidState.type, 0)
        if (state.`is`(Blocks.IRON_BARS) || state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) && state.block !is ChestBlock) {
            level.getChunk(pos).markPosForPostprocessing(pos)
        }
    }

    protected fun mobSpawner(level: WorldGenLevel, random: RandomSource, clip: BoundingBox, x: Int, y: Int, z: Int) {
        val mob = configuration.contents.mobs[random.nextInt(configuration.contents.mobs.size)]
        put(level, clip, Blocks.SPAWNER.defaultBlockState(), x, y, z)
        val pos = position(x, y, z)
        if (clip.isInside(pos)) (level.getBlockEntity(pos) as? SpawnerBlockEntity)?.setEntityId(BuiltInRegistries.ENTITY_TYPE.getValue(mob), random)
    }

    protected fun chest(level: WorldGenLevel, random: RandomSource, clip: BoundingBox, treasure: Boolean, y: Int) {
        var state = if (treasure) configuration.contents.treasure else Blocks.CHEST.defaultBlockState()
        state = state.setValue(ChestBlock.FACING, room.direction.opposite)
        if (!treasure) state = state.mirror(Mirror.LEFT_RIGHT)
        put(level, clip, state, sx / 2, y, sz / 2)
        val seed = random.nextLong()
        val pos = position(sx / 2, y, sz / 2)
        if (treasure && clip.isInside(pos)) (level.getBlockEntity(pos) as? DungeonChestBlockEntity)?.prepareLoot(seed)
        if (!treasure && clip.isInside(pos)) (level.getBlockEntity(pos) as? ChestBlockEntity)?.setLootTable(
            ResourceKey.create(Registries.LOOT_TABLE, configuration.contents.loot), seed,
        )
    }

    protected fun doorway(x: Int, y: Int, z: Int, height: Int, direction: Direction = room.direction): Boolean {
        if (y <= 0 || y >= height) return false
        return when (direction) {
            Direction.SOUTH -> z == 0 && x > sx / 2 - 1 && x <= sx / 2 + 1
            Direction.NORTH -> z == sz && x > sx / 2 - 1 && x <= sx / 2 + 1
            Direction.EAST -> x == 0 && z > sz / 2 - 1 && z <= sz / 2 + 1
            Direction.WEST -> x == sx && z > sz / 2 - 1 && z <= sz / 2 + 1
            else -> false
        }
    }

    protected fun shell(level: WorldGenLevel, clip: BoundingBox, treasure: Boolean = false) {
        val rules = configuration.layout
        for (x in maxOf(0, clip.minX() - room.x)..minOf(sx, clip.maxX() - room.x))
            for (y in maxOf(0, clip.minY() - room.y)..minOf(sy, clip.maxY() - room.y))
            for (z in maxOf(0, clip.minZ() - room.z)..minOf(sz, clip.maxZ() - room.z)) {
            val boundary = x == 0 || x == sx || y == 0 || y == sy || z == 0 || z == sz
            val block = when {
                doorway(x, y, z, if (treasure) 3 else rules.hallwayHeight) -> air
                boundary -> when {
                    y == 0 -> palette.floor
                    y == sy -> palette.ceiling
                    else -> palette.wall
                }
                treasure && (x == 1 || x == sx - 1) && (z == 1 || z == sz - 1) -> Blocks.GLOWSTONE.defaultBlockState()
                else -> air
            }
            put(level, clip, block, x, y, z)
        }
    }

    companion object {
        fun configuration(tag: CompoundTag): DungeonConfiguration = DungeonConfiguration.CODEC.parse(NbtOps.INSTANCE, tag.getCompound("Configuration")).orThrow

        private fun pieceBounds(configuration: DungeonConfiguration, room: DungeonRoom): BoundingBox {
            if (room.kind != DungeonPieceKind.ENTRANCE || room.crater || configuration.layout.entrance == EntranceStyle.CRATER) {
                val lower = if (room.kind == DungeonPieceKind.BOSS && configuration.boss.style in listOf(BossStyle.ICE, BossStyle.LAVA_GLASS)) 1 else 0
                return BoundingBox(room.x, room.y - lower, room.z, room.x + room.sizeX,
                    maxOf(room.y + room.sizeY - if (room.kind == DungeonPieceKind.BOSS) minOf(configuration.boss.floorOffset, 0) else 0,
                        if (room.crater) room.surfaceTop else room.y), room.z + room.sizeZ)
            }
            val radius = configuration.entrance.radius
            val cx = room.x + room.sizeX / 2
            val cz = room.z + room.sizeZ / 2
            return BoundingBox(cx - radius, room.y, cz - radius, cx + radius, maxOf(150, room.surfaceTop), cz + radius)
        }
    }
}
