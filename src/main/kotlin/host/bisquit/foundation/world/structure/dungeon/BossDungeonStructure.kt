package host.bisquit.foundation.world.structure.dungeon

import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.Registries
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.level.levelgen.structure.Structure
import net.minecraft.world.level.levelgen.structure.StructureType
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.registries.DeferredRegister
import java.util.Optional

class BossDungeonStructure(settings: StructureSettings, val configuration: DungeonConfiguration) : Structure(settings) {
    override fun type() = DungeonStructures.TYPE.get()

    override fun findGenerationPoint(context: GenerationContext): Optional<GenerationStub> {
        if (!AdminConfig.enableDungeonsGeneration.get() && configuration.layout.entrance in setOf(EntranceStyle.SHAFT,
            EntranceStyle.LAVA)) return Optional.empty()
        val x = context.chunkPos().getBlockX(2)
        val z = context.chunkPos().getBlockZ(2)
        val layout = DungeonLayout.build(configuration, context.random(), x, z)
        val rooms = layout.map { room ->
            if (room.kind != DungeonPieceKind.ENTRANCE || !room.crater && configuration.layout.entrance == EntranceStyle.CRATER) room
            else {
                val radius = configuration.entrance.radius
                var top = Int.MIN_VALUE
                // Chunk by chunk, so generators that answer from a generated chunk build each one once.
                for (cx in ((x - radius) shr 4)..((x + radius) shr 4)) for (cz in ((z - radius) shr 4)..((z + radius) shr 4))
                    for (bx in maxOf(x - radius, cx * 16)..minOf(x + radius, cx * 16 + 15))
                        for (bz in maxOf(z - radius, cz * 16)..minOf(z + radius, cz * 16 + 15)) {
                            top = maxOf(top, context.chunkGenerator().getFirstFreeHeight(bx, bz, Heightmap.Types.WORLD_SURFACE_WG,
                                context.heightAccessor(), context.randomState()) + 2)
                        }
                room.copy(surfaceTop = top.coerceAtMost(if (room.crater) room.y + 152 else 153))
            }
        }
        if (rooms.isEmpty()) return Optional.empty()
        return Optional.of(GenerationStub(BlockPos(x, configuration.layout.y, z)) { builder ->
            rooms.forEach { builder.addPiece(DungeonStructures.piece(configuration, it)) }
        })
    }

    companion object {
        val CODEC: MapCodec<BossDungeonStructure> = RecordCodecBuilder.mapCodec { instance ->
            instance.group(
                settingsCodec(instance),
                DungeonConfiguration.CODEC.fieldOf("configuration").forGetter(BossDungeonStructure::configuration),
            ).apply(instance, ::BossDungeonStructure)
        }
    }
}

object DungeonStructures {
    private val types = DeferredRegister.create(Registries.STRUCTURE_TYPE, Foundation.ID)
    private val pieces = DeferredRegister.create(Registries.STRUCTURE_PIECE, Foundation.ID)
    val TYPE = types.register("boss_dungeon") { -> StructureType { BossDungeonStructure.CODEC } }
    private val pieceTypes = DungeonPieceKind.entries.associateWith { kind ->
        pieces.register("dungeon_${kind.name.lowercase()}") { ->
            StructurePieceType { _, tag ->
                val room = DungeonRoom.load(tag)
                require(room.kind == kind) { "Dungeon piece id does not match ${room.kind}" }
                piece(DungeonPiece.configuration(tag), room)
            }
        }
    }

    fun type(kind: DungeonPieceKind) = pieceTypes.getValue(kind).get()

    fun piece(configuration: DungeonConfiguration, room: DungeonRoom): DungeonPiece = when (room.kind) {
        DungeonPieceKind.ENTRANCE -> EntrancePiece(configuration, room)
        DungeonPieceKind.CORRIDOR -> CorridorPiece(configuration, room)
        DungeonPieceKind.EMPTY -> EmptyRoomPiece(configuration, room)
        DungeonPieceKind.SPAWNER -> SpawnerRoomPiece(configuration, room)
        DungeonPieceKind.CHEST -> ChestRoomPiece(configuration, room)
        DungeonPieceKind.BOSS -> BossRoomPiece(configuration, room)
        DungeonPieceKind.TREASURE -> TreasureRoomPiece(configuration, room)
    }

    fun register(bus: IEventBus) {
        types.register(bus)
        pieces.register(bus)
    }
}
