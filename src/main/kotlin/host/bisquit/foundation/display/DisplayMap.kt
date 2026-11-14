package host.bisquit.foundation.display

import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.chunk.LevelChunk
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.level.material.MapColor

/** Raw top colors and heights of an area, row-major, filled a few rows at a time. */
internal class MapSamples(val width: Int, val height: Int) {
    val colors = IntArray(width * height)
    val heights = IntArray(width * height)
}

/** A changed rectangle of the map image. */
internal data class MapRegion(val x: Int, val y: Int, val width: Int, val height: Int)

internal object DisplayMap {
    const val SIZE = 176 * 2
    const val SCALE = 1 shl 1
    const val IMAGE_BYTES = SIZE * SIZE * 3
    val FULL = MapRegion(0, 0, SIZE, SIZE)

    fun origin(center: BlockPos): BlockPos = center.offset(-SIZE * SCALE / 2, 0, -SIZE * SCALE / 2)

    /** Samples rows [from, to) from already loaded chunks only, on the server thread. */
    fun sampleRows(world: ServerLevel, origin: BlockPos, samples: MapSamples, scale: Int, from: Int, to: Int) {
        val pos = BlockPos.MutableBlockPos()
        var chunk: LevelChunk? = null
        var chunkX = Int.MIN_VALUE
        var chunkZ = Int.MIN_VALUE
        for (z in from until to) for (x in 0 until samples.width) {
            var red = 0
            var green = 0
            var blue = 0
            var altitude = 0
            var count = 0
            for (dz in 0 until scale) for (dx in 0 until scale) {
                val worldX = origin.x + x * scale + dx
                val worldZ = origin.z + z * scale + dz
                if (worldX shr 4 != chunkX || worldZ shr 4 != chunkZ) {
                    chunkX = worldX shr 4
                    chunkZ = worldZ shr 4
                    chunk = world.chunkSource.getChunkNow(chunkX, chunkZ)
                }
                val loaded = chunk ?: continue
                var y = loaded.getHeight(Heightmap.Types.WORLD_SURFACE, worldX and 15, worldZ and 15)
                pos.set(worldX, y, worldZ)
                var color = loaded.getBlockState(pos).getMapColor(world, pos)
                while (color == MapColor.NONE && y > world.minBuildHeight) {
                    y--
                    pos.setY(y)
                    color = loaded.getBlockState(pos).getMapColor(world, pos)
                }
                red += color.col shr 16 and 255
                green += color.col shr 8 and 255
                blue += color.col and 255
                altitude += y
                count++
            }
            val index = x + z * samples.width
            samples.colors[index] = if (count == 0) 0 else (red / count shl 16) or (green / count shl 8) or (blue / count)
            samples.heights[index] = if (count == 0) 68 else altitude / count
        }
    }

    /** Height tint uses MapUtil's (height - 68) / 94 brightness adjustment. */
    fun build(samples: MapSamples) = IntArray(samples.width * samples.height) { index ->
        val color = samples.colors[index]
        val height = samples.heights[index]
        val factor = if (height < 63) 1f else 1f + (height - 68f) / 94f
        fun shade(shift: Int) = (((color shr shift and 255) * factor).toInt().coerceIn(0, 255) shl shift)
        0xFF000000.toInt() or shade(16) or shade(8) or shade(0)
    }

    /** The smallest rectangle holding every pixel that differs, or null when the images match. */
    fun changed(previous: IntArray, next: IntArray): MapRegion? {
        var left = SIZE
        var top = SIZE
        var right = -1
        var bottom = -1
        for (y in 0 until SIZE) for (x in 0 until SIZE) {
            val index = x + y * SIZE
            if (previous[index] == next[index]) continue
            if (x < left) left = x
            if (x > right) right = x
            if (y < top) top = y
            bottom = y
        }
        return if (right < 0) null else MapRegion(left, top, right - left + 1, bottom - top + 1)
    }

    fun encode(pixels: IntArray, region: MapRegion = FULL): ByteArray {
        val bytes = ByteArray(region.width * region.height * 3)
        var offset = 0
        for (y in region.y until region.y + region.height) for (x in region.x until region.x + region.width) {
            val color = pixels[x + y * SIZE]
            bytes[offset++] = (color shr 16).toByte()
            bytes[offset++] = (color shr 8).toByte()
            bytes[offset++] = color.toByte()
        }
        return bytes
    }

    /** Calls [pixel] with each ARGB color of an encoded region at its image coordinates. */
    inline fun decode(bytes: ByteArray, region: MapRegion, pixel: (x: Int, y: Int, color: Int) -> Unit) {
        require(bytes.size == region.width * region.height * 3)
        var offset = 0
        for (y in region.y until region.y + region.height) for (x in region.x until region.x + region.width) {
            pixel(x, y, 0xFF000000.toInt() or ((bytes[offset].toInt() and 255) shl 16) or
                ((bytes[offset + 1].toInt() and 255) shl 8) or (bytes[offset + 2].toInt() and 255))
            offset += 3
        }
    }
}
