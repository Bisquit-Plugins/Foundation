package host.bisquit.foundation.world.engine

import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState

/** One chunk's blocks while World Engine builds it, before they are copied into the real chunk. */
class Primer {
    private val states = Array<BlockState>(16 * 16 * HEIGHT) { AIR }

    operator fun get(x: Int, y: Int, z: Int): BlockState = states[(x * 16 + z) * HEIGHT + y]

    operator fun set(x: Int, y: Int, z: Int, state: BlockState) {
        states[(x * 16 + z) * HEIGHT + y] = state
    }

    /** The highest block in the column that is neither air nor liquid, or -1 for an empty column. */
    fun surface(x: Int, z: Int): Int = (HEIGHT - 1 downTo 0).firstOrNull { y -> get(x, y, z).let { !it.isAir && it.fluidState.isEmpty } } ?: -1

    fun sameBlocks(other: Primer) = states.contentEquals(other.states)

    companion object {
        /** World Engine worlds span y 0 to 255. */
        const val HEIGHT = 256
        private val AIR = Blocks.AIR.defaultBlockState()
    }
}
