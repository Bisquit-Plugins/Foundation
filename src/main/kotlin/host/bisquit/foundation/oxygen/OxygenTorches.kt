package host.bisquit.foundation.oxygen

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.Vec3
import kotlin.math.floor

internal object OxygenTorches {
    private val torches by lazy {
        setOf(Blocks.TORCH, Blocks.WALL_TORCH) + listOf("unlit_torch", "unlit_torch_lit", "unlit_wall_torch", "unlit_wall_torch_lit").map(::oxygenBlock)
    }

    fun isTorch(state: BlockState) = state.block in torches

    /** Lights or snuffs the torch at [pos] for the air around it; [known] is its state when the caller already has it. */
    fun update(level: Level, pos: BlockPos, known: BlockState? = null) {
        if (level.isClientSide || known != null && !isTorch(known) || !level.hasChunkAt(pos)) return
        val state = known ?: level.getBlockState(pos)
        if (!isTorch(state)) return
        val atmospheric = Breathability.atmosphereBreathable(level, Vec3.atCenterOf(pos))
        val breathable = atmospheric || OxygenBubbles.contains(level, Vec3.atCenterOf(pos).add(0.0, .1, 0.0)) || contact(level, pos)
        val id = BuiltInRegistries.BLOCK.getKey(state.block)
        val wall = state.`is`(Blocks.WALL_TORCH) || "wall" in id.path
        val block = if (atmospheric) {
            if (wall) Blocks.WALL_TORCH else Blocks.TORCH
        } else oxygenBlock("unlit_${if (wall) "wall_" else ""}torch${if (breathable) "_lit" else ""}")
        val next = block.withPropertiesOf(state)
        if (next != state) level.setBlock(pos, next, 2)
    }

    private fun contact(level: Level, origin: BlockPos): Boolean {
        val queue = ArrayDeque<Pair<BlockPos, Int>>()
        val checked = hashSetOf(origin)
        Direction.entries.forEach { queue.add(origin.relative(it) to 1) }
        while (queue.isNotEmpty()) {
            val (pos, distance) = queue.removeFirst()
            if (!checked.add(pos) || !level.hasChunkAt(pos)) continue
            val state = level.getBlockState(pos)
            if (state.block is OxygenAirBlock) return true
            if (state.isAir || !state.fluidState.isEmpty || distance >= 5) continue
            for (side in Direction.entries) if (!SealableBlocks.seals(level, pos, side)) queue.add(pos.relative(side) to distance + 1)
        }
        return false
    }

    fun bubble(distributor: OxygenDistributor) {
        val level = distributor.level as? ServerLevel ?: return
        val radius = floor(distributor.radius).toInt() + 4
        forEachLoadedBlock(level, distributor.blockPos.offset(-radius, -radius, -radius), distributor.blockPos.offset(radius, radius, radius), ::isTorch) {
            update(level, it)
        }
    }
}
