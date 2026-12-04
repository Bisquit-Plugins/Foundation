package host.bisquit.foundation.world.structure.test

import com.google.gson.JsonParser
import com.mojang.serialization.JsonOps
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.dungeon.DungeonChestBlockEntity
import host.bisquit.foundation.dungeon.DungeonSpawnerBlockEntity
import host.bisquit.foundation.dungeon.DungeonTier
import host.bisquit.foundation.world.structure.dungeon.BossRoomPiece
import host.bisquit.foundation.world.structure.dungeon.BossStyle
import host.bisquit.foundation.world.structure.dungeon.DungeonConfiguration
import host.bisquit.foundation.world.structure.dungeon.DungeonLayout
import host.bisquit.foundation.world.structure.dungeon.DungeonPiece
import host.bisquit.foundation.world.structure.dungeon.DungeonPieceKind
import host.bisquit.foundation.world.structure.dungeon.DungeonRoom
import host.bisquit.foundation.world.structure.dungeon.DungeonStructures
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.util.RandomSource
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.ChestBlock
import net.minecraft.world.level.block.entity.SpawnerBlockEntity
import net.minecraft.world.level.levelgen.structure.BoundingBox
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object DungeonStructureGameTests {
    @GameTest(template = CoreGameTests.EMPTY, skyAccess = true) @JvmStatic
    fun moonDungeon(helper: GameTestHelper) = verify(helper, DungeonTier.MOON)

    @GameTest(template = CoreGameTests.EMPTY, skyAccess = true) @JvmStatic
    fun marsDungeon(helper: GameTestHelper) = verify(helper, DungeonTier.MARS)

    @GameTest(template = CoreGameTests.EMPTY, skyAccess = true) @JvmStatic
    fun venusDungeon(helper: GameTestHelper) = verify(helper, DungeonTier.VENUS)

    @GameTest(template = CoreGameTests.EMPTY, skyAccess = true) @JvmStatic
    fun ceresDungeon(helper: GameTestHelper) = verify(helper, DungeonTier.CERES)

    @GameTest(template = CoreGameTests.EMPTY, skyAccess = true) @JvmStatic
    fun ioDungeon(helper: GameTestHelper) = verify(helper, DungeonTier.IO)

    private fun configuration(tier: DungeonTier): DungeonConfiguration {
        val path = "/data/foundation/worldgen/structure/${tier.name.lowercase()}_dungeon.json"
        val json = requireNotNull(javaClass.getResourceAsStream(path)).bufferedReader().use { JsonParser.parseReader(it).asJsonObject }
        return DungeonConfiguration.CODEC.parse(JsonOps.INSTANCE, json.get("configuration")).orThrow
    }

    private fun verify(helper: GameTestHelper, tier: DungeonTier) {
        val configuration = configuration(tier)
        val seed = 0L
        val layout = DungeonLayout.build(configuration, RandomSource.create(seed), 2, 2)
        helper.assertTrue(layout.count { it.kind == DungeonPieceKind.BOSS } == 1, "$tier must have exactly one boss room, seed $seed")
        helper.assertTrue(layout.count { it.kind == DungeonPieceKind.TREASURE } == 1, "$tier must have exactly one treasure room")
        helper.assertTrue(layout == DungeonLayout.build(configuration, RandomSource.create(seed), 2, 2), "$tier layout must be deterministic")
        for ((index, a) in layout.withIndex()) for (b in layout.drop(index + 1)) {
            if (a.crater || b.crater) continue
            val overlap = maxOf(a.x, b.x) < minOf(a.x + a.sizeX, b.x + b.sizeX) &&
                maxOf(a.y, b.y) < minOf(a.y + a.sizeY, b.y + b.sizeY) &&
                maxOf(a.z, b.z) < minOf(a.z + a.sizeZ, b.z + b.sizeZ)
            helper.assertTrue(!overlap, "$tier rooms must only share boundary walls: $a / $b")
        }
        for ((a, b) in layout.zipWithNext()) helper.assertTrue(a.bounds().intersects(b.bounds()), "$tier pieces must form one connected chain")
        val reach = BoundingBox(-8 * 16, 0, -8 * 16, 8 * 16 + 15, 0, 8 * 16 + 15)
        for (layoutSeed in 1L..100L) {
            val rooms = DungeonLayout.build(configuration, RandomSource.create(layoutSeed), 2, 2)
            helper.assertTrue(rooms.any { it.kind == DungeonPieceKind.TREASURE }, "$tier seed $layoutSeed has no treasure room")
            for (room in rooms) {
                val bounds = DungeonStructures.piece(configuration, room).boundingBox
                helper.assertTrue(bounds.minX() >= reach.minX() && bounds.maxX() <= reach.maxX() && bounds.minZ() >= reach.minZ() &&
                    bounds.maxZ() <= reach.maxZ(), "$tier seed $layoutSeed places ${room.kind} outside the chunks its start reaches: $bounds")
            }
        }
        val context = StructurePieceSerializationContext.fromLevel(helper.level)
        for (room in layout) {
            val piece = DungeonStructures.piece(configuration, room)
            val loaded = piece.type.load(context, piece.createTag(context))
            helper.assertTrue(loaded is DungeonPiece && loaded.room == room && loaded.configuration == configuration,
                "$tier pieces must retain configuration, geometry and chest link through saving")
        }

        val origin = helper.absolutePos(BlockPos(0, 20, 0))
        val clip = BoundingBox(origin.x, origin.y, origin.z, origin.x + 15, origin.y + 16, origin.z + 15)
        val treasure = DungeonRoom(DungeonPieceKind.TREASURE, origin.x + 8, origin.y, origin.z + 1, 6, 6, 6, Direction.SOUTH)
        val boss = DungeonRoom(DungeonPieceKind.BOSS, origin.x + 1, origin.y, origin.z + 1, 6, 6, 6, Direction.SOUTH, chest = treasure.center(1))
        val bossPiece = DungeonStructures.piece(configuration, boss) as BossRoomPiece
        val left = BoundingBox(clip.minX(), clip.minY(), clip.minZ(), origin.x + 3, clip.maxY(), clip.maxZ())
        val right = BoundingBox(origin.x + 4, clip.minY(), clip.minZ(), origin.x + 7, clip.maxY(), clip.maxZ())
        bossPiece.generate(helper.level, RandomSource.create(seed), right)
        val spawner = helper.level.getBlockEntity(bossPiece.spawnerPosition) as? DungeonSpawnerBlockEntity
        helper.assertTrue(spawner != null && spawner.roomBounds == bossPiece.interiorBounds, "$tier spawner must have absolute interior bounds")
        helper.assertTrue(spawner?.chestPos == treasure.center(1), "$tier chest link must exist before the treasure chunk is placed")
        helper.assertTrue(helper.level.getBlockState(treasure.center(1)).isAir, "Boss placement must not write outside its clip")
        val restoredBoss = bossPiece.type.load(context, bossPiece.createTag(context)) as BossRoomPiece
        restoredBoss.generate(helper.level, RandomSource.create(seed), left)
        helper.assertTrue(helper.level.getBlockEntity(bossPiece.spawnerPosition) === spawner, "An adjacent chunk must not replace the spawner")
        DungeonStructures.piece(configuration, treasure).generate(helper.level, RandomSource.create(seed), clip)
        val chest = helper.level.getBlockEntity(treasure.center(1)) as? DungeonChestBlockEntity
        helper.assertTrue(chest?.tier == tier && chest.locked && chest.blockState.`is`(tier.chestBlock), "$tier treasure must use its locked chest")
        helper.assertTrue(chest?.blockState?.getValue(ChestBlock.FACING) == Direction.NORTH, "Treasure must face the entrance")
        helper.assertTrue(spawner?.chestPos == chest?.blockPos, "Placed treasure must match the saved boss link")
        val restoredSpawner = DungeonSpawnerBlockEntity(bossPiece.spawnerPosition, configuration.contents.spawner)
        restoredSpawner.loadWithComponents(requireNotNull(spawner).saveWithoutMetadata(helper.level.registryAccess()), helper.level.registryAccess())
        helper.assertTrue(restoredSpawner.roomBounds == spawner.roomBounds && restoredSpawner.chestPos == treasure.center(1),
            "Bounds and chest link must survive a block entity reload")

        helper.level.setBlock(bossPiece.spawnerPosition, Blocks.AIR.defaultBlockState(), 2)
        DungeonStructures.piece(configuration, treasure).generate(helper.level, RandomSource.create(seed), clip)
        restoredBoss.generate(helper.level, RandomSource.create(seed), right)
        val reverse = helper.level.getBlockEntity(bossPiece.spawnerPosition) as DungeonSpawnerBlockEntity
        helper.assertTrue(reverse.chestPos == treasure.center(1), "Treasure-first generation must also retain the link")

        val mobRoom = DungeonRoom(DungeonPieceKind.SPAWNER, origin.x + 1, origin.y + 9, origin.z + 9, 6, 6, 6, Direction.SOUTH)
        DungeonStructures.piece(configuration, mobRoom).generate(helper.level, RandomSource.create(seed), clip)
        val firstSpawner = BlockPos(mobRoom.x + 1, mobRoom.y, mobRoom.z + 1)
        val secondSpawner = BlockPos(mobRoom.x + 5, mobRoom.y, mobRoom.z + 5)
        val spawnerPositions = if (configuration.boss.style == BossStyle.WEB_DOME) listOf(firstSpawner) else listOf(firstSpawner, secondSpawner)
        if (configuration.boss.style == BossStyle.WEB_DOME) helper.assertTrue(helper.level.getBlockEntity(secondSpawner) !is SpawnerBlockEntity,
            "Venus writes its two spawner choices into the same corner")
        for (pos in spawnerPositions) {
            val mobSpawner = helper.level.getBlockEntity(pos) as? SpawnerBlockEntity
            val saved = mobSpawner?.saveWithoutMetadata(helper.level.registryAccess())
            val mob = saved?.getCompound("SpawnData")?.getCompound("entity")?.getString("id")
            helper.assertTrue(mob in configuration.contents.mobs.map { it.toString() }, "$tier vanilla spawner must contain a configured mob, found $mob")
        }
        helper.succeed()
    }
}
