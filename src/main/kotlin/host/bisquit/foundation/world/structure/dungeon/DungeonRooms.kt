package host.bisquit.foundation.world.structure.dungeon

import net.minecraft.util.RandomSource
import net.minecraft.world.level.WorldGenLevel
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.levelgen.structure.BoundingBox

open class EmptyRoomPiece(configuration: DungeonConfiguration, room: DungeonRoom) : DungeonPiece(configuration, room) {
    override fun generate(level: WorldGenLevel, random: RandomSource, clip: BoundingBox) = shell(level, clip)
}

class SpawnerRoomPiece(configuration: DungeonConfiguration, room: DungeonRoom) : EmptyRoomPiece(configuration, room) {
    override fun generate(level: WorldGenLevel, random: RandomSource, clip: BoundingBox) {
        super.generate(level, random, clip)
        if (configuration.contents.cobwebChance > 0f) {
            for (x in 1 until sx) for (y in 1 until sy) for (z in 1 until sz) {
                if (random.nextFloat() < configuration.contents.cobwebChance) put(level, clip, Blocks.COBWEB.defaultBlockState(), x, y, z)
            }
        }
        mobSpawner(level, random, clip, 1, 0, 1)
        if (configuration.boss.style == BossStyle.WEB_DOME) mobSpawner(level, random, clip, 1, 0, 1)
        else mobSpawner(level, random, clip, sx - 1, 0, sz - 1)
    }
}

class ChestRoomPiece(configuration: DungeonConfiguration, room: DungeonRoom) : EmptyRoomPiece(configuration, room) {
    override fun generate(level: WorldGenLevel, random: RandomSource, clip: BoundingBox) {
        super.generate(level, random, clip)
        val height = configuration.contents.chestHeight
        if (configuration.contents.iceChest) {
            for (x in -1..1) for (z in -1..1) {
                put(level, clip, Blocks.PACKED_ICE.defaultBlockState(), sx / 2 + x, height - 1, sz / 2 + z)
                for (y in 0..1) put(level, clip,
                    (if (x % 2 != 0 && z % 2 != 0) Blocks.PACKED_ICE else Blocks.ICE).defaultBlockState(),
                    sx / 2 + x, height + y, sz / 2 + z)
                if (x != 0 || z != 0) for (y in 2 until configuration.layout.roomHeight - 2) {
                    put(level, clip, Blocks.PACKED_ICE.defaultBlockState(), sx / 2 + x, height + y, sz / 2 + z)
                }
            }
        }
        chest(level, random, clip, false, height)
        if (configuration.contents.iceChest) mobSpawner(level, random, clip, sx / 2, height + 1, sz / 2)
    }
}

class TreasureRoomPiece(configuration: DungeonConfiguration, room: DungeonRoom) : DungeonPiece(configuration, room) {
    override fun generate(level: WorldGenLevel, random: RandomSource, clip: BoundingBox) {
        shell(level, clip, treasure = true)
        chest(level, random, clip, true, 1)
    }
}
