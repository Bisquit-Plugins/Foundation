package host.bisquit.foundation.world.travel

import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.space.celestialBody
import host.bisquit.foundation.utility.CryogenicBlock
import host.bisquit.foundation.world.station.ServerStations
import host.bisquit.foundation.world.station.StationOrbit
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.EntityTypes
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.AbstractBedBlock
import net.minecraft.world.level.block.BedBlock
import net.minecraft.world.level.portal.TeleportTransition
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent
import net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent
import net.neoforged.neoforge.event.entity.player.PlayerSetSpawnEvent
import net.neoforged.neoforge.event.tick.PlayerTickEvent
import kotlin.math.floor

/**
 * Respawn rules for space dimensions: dying there respawns the player in the same dimension, at the bed they
 * used there or else where they first stepped out of their arrival vehicle. Those spots are kept per dimension, so
 * a bed on the Moon does not replace the one at home. A cryogenic chamber is slept in but does not move the spot. Without
 * a valid spot they use this dimension's spawn, or on a space station a station that admits them, else their usual
 * respawn.
 */
internal object Respawns {
    private fun inSpace(level: Level) = level.dimension() != Level.OVERWORLD && level.celestialBody != null

    fun onBedUse(event: PlayerInteractEvent.RightClickBlock) {
        val player = event.entity as? ServerPlayer ?: return
        val level = player.level()
        val body = level.celestialBody?.value() ?: return
        val bed = level.getBlockState(event.pos).block as? BedBlock ?: return
        if (!inSpace(level) || body.environment?.atmosphere?.breathable != false) return
        if (!player.getData(Travel.bedWarning)) {
            player.sendSystemMessage(Component.translatableWithFallback("gui.bed_fail.message",
                "Uh oh, what if the oxygen runs out when I am asleep?  I'll need a Cryogenic Chamber to sleep in space!"))
            player.setData(Travel.bedWarning, true)
        }
        if (StationOrbit.forDimension(level.dimension()) != null) {
            event.isCanceled = true
            return
        }
        if (bed.getBedRule(level, event.pos).canSetSpawn(level)) remember(player, level, event.pos, bed = true)
    }

    /** Only a cryogenic chamber lets a player sleep in space; a bed there still marks where they respawn. */
    fun onSleep(event: CanPlayerSleepEvent) {
        if (inSpace(event.level) && event.state.block !is CryogenicBlock) event.problem = Player.BedSleepingProblem.OTHER_PROBLEM
    }

    private fun remember(player: ServerPlayer, level: Level, pos: BlockPos, bed: Boolean) {
        val key = level.dimension()
        player.setData(Travel.spawnPoints, player.getData(Travel.spawnPoints) + (key to pos))
        player.setData(Travel.bedSpawns, if (bed) player.getData(Travel.bedSpawns) + key else player.getData(Travel.bedSpawns) - key)
    }

    /** Dismounting starts the arrival; the spawn is recorded once the player reaches the ground. */
    fun landed(player: ServerPlayer) = player.setData(Travel.justLanded, true)

    fun onPlayerTick(event: PlayerTickEvent.Post) {
        val player = event.entity as? ServerPlayer ?: return
        if (!player.onGround() || !player.getData(Travel.justLanded)) return
        player.setData(Travel.justLanded, false)
        val level = player.level()
        val spots = player.getData(Travel.spawnPoints)
        val pos = BlockPos(floor(player.x + 0.5).toInt().coerceIn(-30000000, 30000000),
            floor(player.y + 1.5).toInt().coerceIn(0, 256), floor(player.z + 0.5).toInt().coerceIn(-30000000, 30000000))
        if (inSpace(level) && level.dimension() !in spots) remember(player, level, pos, bed = false)
    }

    fun onSetSpawn(event: PlayerSetSpawnEvent) {
        val player = event.entity as? ServerPlayer ?: return
        val pos = event.newSpawn ?: return
        val level = player.level().server.getLevel(event.spawnLevel) ?: return
        if (!inSpace(level)) return
        if (level.getBlockState(pos).block !is CryogenicBlock) remember(player, level, pos, bed = !event.isForced)
        event.isCanceled = true
    }

    fun onRespawn(event: PlayerRespawnPositionEvent) {
        val player = event.entity as? ServerPlayer ?: return
        val level = player.level()
        if (event.isFromEndFight || !inSpace(level)) return
        if (AdminConfig.forceOverworldRespawn.get()) {
            val overworld = level.server.overworld()
            if (event.teleportTransition.newLevel() != overworld) event.teleportTransition = spawnOf(player, overworld)
            return
        }
        val orbit = StationOrbit.forDimension(level.dimension())
        val spot = player.getData(Travel.spawnPoints)[level.dimension()]
        val remembered = spot?.let { pos ->
            val state = level.getBlockState(pos)
            if (level.dimension() in player.getData(Travel.bedSpawns)) {
                val bed = state.block as? BedBlock
                if (bed != null && bed.getBedRule(level, pos).canSetSpawn(level))
                    AbstractBedBlock.findStandUpPosition(EntityTypes.PLAYER, level, pos, state.getValue(BedBlock.FACING), player.yRot).orElse(null)
                else null
            } else if (state.block.isPossibleToRespawnInThis(state) && level.getBlockState(pos.above()).let { it.block.isPossibleToRespawnInThis(it) })
                Vec3.atBottomCenterOf(pos)
            else null
        }
        val position = if (orbit == null) remembered else ServerStations.respawn(player, orbit, remembered) ?: return
        event.teleportTransition = if (position != null) TeleportTransition(level, position, Vec3.ZERO, player.yRot, 0f, TeleportTransition.DO_NOTHING)
            else spawnOf(player, level)
    }

    /** The world spawn, adjusted for [player], as it stands in [level]. */
    private fun spawnOf(player: ServerPlayer, level: ServerLevel) =
        TeleportTransition(level, Vec3.atBottomCenterOf(player.adjustSpawnLocation(level, level.respawnData.pos())), Vec3.ZERO, 0f, 0f,
            TeleportTransition.DO_NOTHING)
}
