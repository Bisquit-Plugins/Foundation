package host.bisquit.foundation.miner

import host.bisquit.foundation.Foundation
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.ChunkPos
import net.neoforged.neoforge.common.world.chunk.TicketController
import java.util.UUID
import java.util.WeakHashMap

/** NeoForge saves these entity tickets in chunks.dat and reinstates them before entities load. */
object MinerTickets {
    private val loaded = WeakHashMap<ServerLevel, MutableMap<UUID, Set<Long>>>()
    val controller = TicketController(Foundation.id("astro_miner")) { level, helper ->
        loaded[level] = helper.entityTickets.mapValues { (_, tickets) -> tickets.ticking().toSet() }.toMutableMap()
    }

    fun chunks(level: ServerLevel, id: UUID) = loaded[level]?.get(id).orEmpty()

    fun wake(level: ServerLevel, id: UUID, chunk: Long) = force(level, id, chunk, true)

    fun update(miner: AstroMiner, active: Boolean) {
        val level = miner.level() as? ServerLevel ?: return
        val desired = if (active) {
            val current = miner.chunkPosition()
            val next = ChunkPos(BlockPos.containing(miner.x + miner.facingAI.stepX * 16, miner.y, miner.z + miner.facingAI.stepZ * 16))
            setOf(current.toLong(), next.toLong())
        } else emptySet()
        val previous = chunks(level, miner.uuid)
        if (desired == previous) return
        for (chunk in previous - desired) force(level, miner.uuid, chunk, false)
        for (chunk in desired - previous) force(level, miner.uuid, chunk, true)
    }

    fun release(level: ServerLevel, id: UUID) {
        chunks(level, id).forEach { force(level, id, it, false) }
    }

    private fun force(level: ServerLevel, id: UUID, packed: Long, add: Boolean) {
        val chunk = ChunkPos(packed)
        controller.forceChunk(level, id, chunk.x, chunk.z, add, true)
        val owners = loaded.getOrPut(level, ::mutableMapOf)
        val chunks = owners[id].orEmpty()
        val updated = if (add) chunks + packed else chunks - packed
        if (updated.isEmpty()) owners.remove(id) else owners[id] = updated
    }
}
