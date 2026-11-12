package host.bisquit.space.world.travel

import host.bisquit.space.admin.AdminConfig
import host.bisquit.space.space.celestialBody
import host.bisquit.space.world.station.StationOrbit
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.BedBlock
import net.minecraft.world.level.portal.DimensionTransition
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent
import net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent
import net.neoforged.neoforge.event.entity.player.PlayerSetSpawnEvent
import net.neoforged.neoforge.event.tick.PlayerTickEvent
import kotlin.math.floor

/**
 * Respawn rules for space dimensions: dying there respawns the player in the same dimension, at the bed they
 * slept in there or else where they first stepped out of their arrival vehicle. Those spots are kept per dimension, so
 * a bed on the Moon does not replace the one at home. Without a valid spot they use this dimension's spawn.
 */
internal object Respawns {
    private fun inSpace(level: Level) = level.dimension() != Level.OVERWORLD && level.celestialBody != null

    fun onBedUse(event: PlayerInteractEvent.RightClickBlock) {
        val player = event.entity as? ServerPlayer ?: return
        val level = player.level()
        val body = level.celestialBody?.value() ?: return
        if (!inSpace(level) || level.getBlockState(event.pos).block !is BedBlock || body.environment?.atmosphere?.breathable != false) return
        if (!player.getData(Travel.bedWarning)) {
            player.sendSystemMessage(Component.translatableWithFallback("gui.bed_fail.message",
                "Uh oh, what if the oxygen runs out when I am asleep?  I'll need a Cryogenic Chamber to sleep in space!"))
            player.setData(Travel.bedWarning, true)
        }
        if (StationOrbit.forDimension(level.dimension()) != null) {
            event.isCanceled = true
            return
        }
        if (level.dimensionType().bedWorks()) remember(player, level, event.pos, bed = true)
    }

    fun onSleep(event: CanPlayerSleepEvent) {
        val level = event.level
        if (!inSpace(level)) return
        if (StationOrbit.forDimension(level.dimension()) != null || level.dimension().location().path in setOf("moon", "venus", "asteroids", "kuiper_belt",
            "barnarda_c"))
            event.problem = Player.BedSleepingProblem.NOT_POSSIBLE_HERE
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
        val level = player.server.getLevel(event.spawnLevel) ?: return
        if (!inSpace(level)) return
        remember(player, level, pos, bed = !event.isForced)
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
        val spot = player.getData(Travel.spawnPoints)[level.dimension()]
        val position = spot?.let { pos ->
            val state = level.getBlockState(pos)
            if (level.dimension() in player.getData(Travel.bedSpawns)) {
                if (state.block is BedBlock && level.dimensionType().bedWorks())
                    BedBlock.findStandUpPosition(EntityType.PLAYER, level, pos, state.getValue(BedBlock.FACING), player.yRot).orElse(null)
                else null
            } else if (state.block.isPossibleToRespawnInThis(state) && level.getBlockState(pos.above()).let { it.block.isPossibleToRespawnInThis(it) })
                Vec3.atBottomCenterOf(pos)
            else null
        }
        event.dimensionTransition = if (position != null) DimensionTransition(level, position, Vec3.ZERO, player.yRot, 0f, DimensionTransition.DO_NOTHING)
            else DimensionTransition(level, player, DimensionTransition.DO_NOTHING)
    }
}
