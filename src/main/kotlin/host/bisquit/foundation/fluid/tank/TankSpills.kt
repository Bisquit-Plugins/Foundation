package host.bisquit.foundation.fluid.tank

import net.minecraft.core.BlockPos
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.tick.LevelTickEvent
import java.util.WeakHashMap

/** Spills run after block removal, when the vacated position can safely receive a source. */
object TankSpills {
    private val pending = WeakHashMap<Level, MutableMap<BlockPos, BlockState>>()

    fun register() {
        NeoForge.EVENT_BUS.addListener(::tick)
    }

    fun add(level: Level, pos: BlockPos, state: BlockState) {
        if (!state.isAir) pending.getOrPut(level, ::linkedMapOf)[pos.immutable()] = state
    }

    private fun tick(event: LevelTickEvent.Post) {
        val spills = pending.remove(event.level) ?: return
        spills.forEach { (pos, state) ->
            if (event.level.hasChunkAt(pos) && event.level.isEmptyBlock(pos)) event.level.setBlockAndUpdate(pos, state)
        }
    }
}
