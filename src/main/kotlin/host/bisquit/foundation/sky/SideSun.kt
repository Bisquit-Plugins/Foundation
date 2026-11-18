package host.bisquit.foundation.sky

import host.bisquit.foundation.Foundation
import net.minecraft.core.BlockPos
import net.minecraft.world.level.Level
import kotlin.math.pow

/**
 * A low sun on the western horizon, lighting a dimension without light blocks: the client shades block faces by how far
 * they turn west, and monsters spawn only where something solid shades them from the west.
 */
object SideSun {
    private const val REACH = 64

    fun shines(level: Level) = level.dimensionType().effectsLocation().let { it.namespace == Foundation.ID && SkyData.profiles[it.path]?.sideSun == true }

    /** Brightness of a face with normal ([x], [y]): full facing west, about a third sideways, nearly black facing east. */
    fun shade(x: Float, y: Float) = (.05f + .95f * ((1f - x) / 2f).pow(1.6f)) * (1f - .25f * maxOf(0f, -y))

    /** Whether the sun reaches [pos] or the block above it; blocks in unloaded chunks let it through. */
    fun reaches(level: Level, pos: BlockPos) = open(level, pos) || open(level, pos.above())

    private fun open(level: Level, pos: BlockPos) = (1..REACH).none { distance ->
        val west = pos.west(distance)
        level.isLoaded(west) && level.getBlockState(west).canOcclude()
    }
}
