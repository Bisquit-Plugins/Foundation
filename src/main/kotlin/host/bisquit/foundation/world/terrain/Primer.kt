package host.bisquit.foundation.world.terrain

import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState

/** One chunk's blocks while it is generated, y 0 to [HEIGHT] - 1, by chunk-local coordinates. */
class Primer {
    private val states = Array<BlockState>(16 * 16 * HEIGHT) { AIR }

    operator fun get(x: Int, y: Int, z: Int) = states[(x * 16 + z) * HEIGHT + y]

    operator fun set(x: Int, y: Int, z: Int, state: BlockState) {
        states[(x * 16 + z) * HEIGHT + y] = state
    }

    /** The y above the highest non-air block of a column, 0 for an empty one. */
    fun height(x: Int, z: Int) = (HEIGHT - 1 downTo 0).firstOrNull { !get(x, it, z).isAir }?.plus(1) ?: 0

    fun fill(x: Int, z: Int, top: Double, state: BlockState) {
        var y = 0
        while (y < HEIGHT && y < top) set(x, y++, z, state)
    }

    companion object {
        const val HEIGHT = 256
        val AIR: BlockState = Blocks.AIR.defaultBlockState()
    }
}
