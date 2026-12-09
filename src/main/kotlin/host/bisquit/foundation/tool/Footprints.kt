package host.bisquit.foundation.tool

import host.bisquit.foundation.Foundation
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.event.level.BlockEvent
import net.neoforged.neoforge.event.level.ChunkWatchEvent
import net.neoforged.neoforge.event.tick.LevelTickEvent
import net.neoforged.neoforge.event.tick.PlayerTickEvent
import net.neoforged.neoforge.network.PacketDistributor
import java.util.WeakHashMap
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

data class Footprint(val position: Vec3, val rotation: Float, val created: Long, val ground: BlockPos) {
    fun expired(time: Long) = time - created >= MAX_AGE
    companion object { const val MAX_AGE = 3200L }
}

/** Ephemeral prints grouped by dimension and chunk, grouped on the server. */
internal object Footprints {
    private data class Steps(var position: Vec3, var distance: Double = 0.0, var right: Boolean = false)
    private val steps = WeakHashMap<ServerPlayer, Steps>()
    private val levels = WeakHashMap<ServerLevel, MutableMap<Long, MutableList<Footprint>>>()

    fun inChunk(level: ServerLevel, chunk: ChunkPos): List<Footprint> = levels[level]?.get(chunk.pack()).orEmpty()

    fun onPlayerTick(event: PlayerTickEvent.Post) {
        val player = event.entity as? ServerPlayer ?: return
        walk(player)
    }

    fun walk(player: ServerPlayer) {
        val step = steps.getOrPut(player) { Steps(player.position()) }
        val movement = player.position().subtract(step.position)
        step.position = player.position()
        val motionSquared = movement.x * movement.x + movement.z * movement.z
        if (motionSquared <= 0.001 || player.abilities.flying || player.isSpectator) return
        val ground = BlockPos.containing(player.x, player.y - 0.05, player.z)
        val level = player.level()
        if (!isSurface(level, ground)) return
        if (step.distance <= 0.35) {
            step.distance += motionSquared
            return
        }
        val side = Math.toRadians((-player.yRot + if (step.right) -90f else 90f).toDouble())
        val rotation = player.yRot - 180f
        val position = fitToSurface(level, Vec3(
            player.x + sin(side) * 0.25,
            ground.y + 1.001 + level.getRandom().nextFloat() / 100.0,
            player.z + cos(side) * 0.25,
        ), rotation, ground)
        val support = BlockPos.containing(position.x, ground.y.toDouble(), position.z)
        val print = Footprint(position, rotation, level.gameTime, support)
        val chunk = ChunkPos.containing(support)
        levels.getOrPut(level, ::mutableMapOf).getOrPut(chunk.pack(), ::mutableListOf).add(print)
        step.right = !step.right
        step.distance = 0.0
        send(level, chunk, FootprintsPayload(level.dimension().identifier(), chunk.pack(), listOf(print)))
    }

    private fun fitToSurface(level: ServerLevel, start: Vec3, rotation: Float, playerGround: BlockPos): Vec3 {
        var position = start
        val initial = BlockPos.containing(start.x, playerGround.y.toDouble(), start.z)
        if (level.isEmptyBlock(initial)) {
            position = position.add((playerGround.x - initial.x).toDouble(), 0.0, (playerGround.z - initial.z).toDouble())
            if (level.isEmptyBlock(BlockPos.containing(position.x, playerGround.y.toDouble(), position.z))) {
                Direction.entries.firstOrNull { it.axis.isHorizontal && !level.isEmptyBlock(initial.relative(it)) }?.let {
                    position = position.add(it.stepX.toDouble(), 0.0, it.stepZ.toDouble())
                }
            }
        }
        val angles = listOf(45, 135, 225, 315).map { Math.toRadians((it - rotation).toDouble()) }
        val halfWidth = angles.maxOf { abs(sin(it) * 0.375) }
        val halfDepth = angles.maxOf { abs(cos(it) * 0.375) }
        return Vec3(position.x.coerceIn(floor(position.x) + halfWidth, floor(position.x) + 1 - halfWidth), position.y,
            position.z.coerceIn(floor(position.z) + halfDepth, floor(position.z) + 1 - halfDepth))
    }

    private val turf by lazy { BuiltInRegistries.BLOCK.getValue(Foundation.id("moon_turf")) }
    private fun isSurface(level: ServerLevel, pos: BlockPos) = level.getBlockState(pos).`is`(turf)

    fun expire(level: ServerLevel, time: Long = level.gameTime) {
        val chunks = levels[level] ?: return
        val iterator = chunks.iterator()
        while (iterator.hasNext()) {
            val (key, prints) = iterator.next()
            prints.removeAll { it.expired(time) }
            val lost = prints.filter { level.hasChunkAt(it.ground) && !isSurface(level, it.ground) }
            if (lost.isNotEmpty()) {
                prints.removeAll(lost)
                removed(level, ChunkPos.unpack(key), lost.map { it.ground }.distinct())
            }
            if (prints.isEmpty()) iterator.remove()
        }
    }

    fun onLevelTick(event: LevelTickEvent.Post) {
        val level = event.level as? ServerLevel ?: return
        if (level.gameTime % 100L == 0L) expire(level)
    }

    /** Sends a chunk's prints once when a player starts watching it; the client drops them on its own chunk unload. */
    fun onChunkSent(event: ChunkWatchEvent.Sent) {
        val prints = levels[event.level]?.get(event.pos.pack())?.takeIf { it.isNotEmpty() } ?: return
        PacketDistributor.sendToPlayer(event.player, FootprintsPayload(event.level.dimension().identifier(), event.pos.pack(), prints.toList(), replace = true))
    }

    fun onBlockChanged(event: BlockEvent.NeighborNotifyEvent) {
        val level = event.level as? ServerLevel ?: return
        val chunks = levels[level] ?: return
        val chunk = ChunkPos.containing(event.pos)
        val prints = chunks[chunk.pack()] ?: return
        if (event.state.`is`(turf)) return
        if (prints.removeAll { it.ground == event.pos }) removed(level, chunk, listOf(event.pos.immutable()))
    }

    private fun removed(level: ServerLevel, chunk: ChunkPos, grounds: List<BlockPos>) =
        send(level, chunk, FootprintsPayload(level.dimension().identifier(), chunk.pack(), emptyList(), grounds))

    private fun send(level: ServerLevel, chunk: ChunkPos, payload: FootprintsPayload) = PacketDistributor.sendToPlayersTrackingChunk(level, chunk, payload)
}
