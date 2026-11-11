package host.bisquit.space.world.travel

import host.bisquit.space.space.celestialBody
import host.bisquit.space.admin.AdminConfig
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.Level
import net.minecraft.world.level.portal.DimensionTransition
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent
import net.neoforged.neoforge.event.entity.player.PlayerSetSpawnEvent

/**
 * 1.12's respawn rules for space dimensions: dying there respawns the player in the same dimension, at the bed they
 * slept in there or else where they first stepped out of their arrival vehicle. Those spots are kept per dimension, so
 * a bed on the Moon does not replace the one at home. Without one the vanilla rules apply.
 */
internal object Respawns {
    private fun inSpace(level: Level) = level.dimension() != Level.OVERWORLD && level.celestialBody != null

    /** The player stepped out of a landed arrival vehicle: their spot here, unless they have one already. */
    fun landed(player: ServerPlayer) {
        val level = player.level()
        val spots = player.getData(Travel.spawnPoints)
        if (inSpace(level) && level.dimension() !in spots) player.setData(Travel.spawnPoints, spots + (level.dimension() to player.blockPosition()))
    }

    fun onSetSpawn(event: PlayerSetSpawnEvent) {
        val player = event.entity as? ServerPlayer ?: return
        val pos = event.newSpawn ?: return
        val level = player.server.getLevel(event.spawnLevel) ?: return
        if (event.isForced || !inSpace(level)) return
        player.setData(Travel.spawnPoints, player.getData(Travel.spawnPoints) + (level.dimension() to pos))
        event.isCanceled = true
    }

    fun onRespawn(event: PlayerRespawnPositionEvent) {
        val player = event.entity as? ServerPlayer ?: return
        val level = player.serverLevel()
        if (event.isFromEndFight || !inSpace(level)) return
        if (AdminConfig.forceOverworldRespawn.get()) {
            if (event.dimensionTransition.newLevel().dimension() != Level.OVERWORLD)
                event.dimensionTransition = DimensionTransition(player.server.overworld(), player, DimensionTransition.DO_NOTHING)
            return
        }
        val spot = player.getData(Travel.spawnPoints)[level.dimension()] ?: return
        event.dimensionTransition = DimensionTransition(level, Vec3.atBottomCenterOf(spot), Vec3.ZERO, player.yRot, 0f, DimensionTransition.DO_NOTHING)
    }
}
