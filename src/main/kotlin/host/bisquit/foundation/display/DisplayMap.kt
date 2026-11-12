package host.bisquit.foundation.display

import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.level.material.MapColor

internal data class MapSample(val color: Int, val height: Int)
internal data class MapSnapshot(val width: Int, val height: Int, val samples: List<MapSample>)

internal object DisplayMap {
    const val SIZE = 176 * 2
    const val SCALE = 1 shl 1
    const val IMAGE_BYTES = SIZE * SIZE * 3

    fun sample(world: ServerLevel, center: BlockPos): MapSnapshot =
        sampleArea(world, center.offset(-SIZE * SCALE / 2, 0, -SIZE * SCALE / 2), SIZE, SIZE, SCALE)

    /** Reads only already loaded chunks, on the server thread. The result contains no world references. */
    fun sampleArea(world: ServerLevel, origin: BlockPos, width: Int, height: Int, scale: Int): MapSnapshot {
        val samples = buildList {
            for (z in 0 until height) for (x in 0 until width) {
                var red = 0
                var green = 0
                var blue = 0
                var altitude = 0
                var count = 0
                for (dz in 0 until scale) for (dx in 0 until scale) {
                    val worldX = origin.x + x * scale + dx
                    val worldZ = origin.z + z * scale + dz
                    val chunk = world.chunkSource.getChunkNow(worldX shr 4, worldZ shr 4) ?: continue
                    var y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, worldX and 15, worldZ and 15)
                    var pos = BlockPos(worldX, y, worldZ)
                    var color = chunk.getBlockState(pos).getMapColor(world, pos)
                    while (color == MapColor.NONE && y > world.minBuildHeight) {
                        y--
                        pos = pos.below()
                        color = chunk.getBlockState(pos).getMapColor(world, pos)
                    }
                    red += color.col shr 16 and 255
                    green += color.col shr 8 and 255
                    blue += color.col and 255
                    altitude += y
                    count++
                }
                add(if (count == 0) MapSample(0, 68) else MapSample(
                    (red / count shl 16) or (green / count shl 8) or (blue / count), altitude / count))
            }
        }
        return MapSnapshot(width, height, samples)
    }

    /** Height tint uses MapUtil's (height - 68) / 94 brightness adjustment. */
    fun build(snapshot: MapSnapshot): IntArray {
        require(snapshot.samples.size == snapshot.width * snapshot.height)
        return snapshot.samples.map { (color, height) ->
            val factor = if (height < 63) 1f else 1f + (height - 68f) / 94f
            fun shade(shift: Int) = (((color shr shift and 255) * factor).toInt().coerceIn(0, 255) shl shift)
            0xFF000000.toInt() or shade(16) or shade(8) or shade(0)
        }.toIntArray()
    }

    fun encode(pixels: IntArray) = ByteArray(pixels.size * 3) { index ->
        (pixels[index / 3] shr (16 - index % 3 * 8)).toByte()
    }
    fun decode(bytes: ByteArray): IntArray {
        require(bytes.size == IMAGE_BYTES)
        return IntArray(SIZE * SIZE) { index ->
            val offset = index * 3
            0xFF000000.toInt() or ((bytes[offset].toInt() and 255) shl 16) or
                ((bytes[offset + 1].toInt() and 255) shl 8) or (bytes[offset + 2].toInt() and 255)
        }
    }
}
