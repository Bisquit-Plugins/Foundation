package host.bisquit.space.race

import host.bisquit.space.race.client.RaceClient
import host.bisquit.space.space.celestialBody
import host.bisquit.space.space.celestialBodies
import host.bisquit.space.space.forDimension
import host.bisquit.space.space.displayName
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.event.entity.player.PlayerEvent
import net.neoforged.neoforge.event.tick.ServerTickEvent
import net.neoforged.neoforge.network.PacketDistributor
import java.util.UUID

object SpaceRaces {
    fun data(level: ServerLevel): RaceData = level.server.overworld().dataStorage.computeIfAbsent(RaceData.FACTORY, "bisquitspace_races")

    fun sameTeam(a: UUID, b: UUID, level: Level): Boolean {
        if (level is ServerLevel) return data(level).teamOf(a)?.members?.containsKey(b) == true
        return FMLEnvironment.dist.isClient && RaceClient.sameTeam(a, b)
    }

    fun flagFor(player: Player) = when (val level = player.level()) {
        is ServerLevel -> data(level).teamOf(player.uuid)?.flag
        else -> if (FMLEnvironment.dist.isClient) RaceClient.ownTeam?.takeIf { player.uuid in it.members }?.flag else null
    }

    internal fun login(event: PlayerEvent.PlayerLoggedInEvent) {
        val player = event.entity as? ServerPlayer ?: return
        val data = data(player.serverLevel())
        val fresh = data.teamOf(player.uuid) == null
        data.personal(player.uuid, player.gameProfile.name)
        data.renameMember(player.uuid, player.gameProfile.name)
        sync(player.server)
        if (fresh) status(player, RaceStatusPayload.EDITOR)
        arrival(player)
    }

    internal fun changedDimension(event: PlayerEvent.PlayerChangedDimensionEvent) {
        val player = event.entity as? ServerPlayer ?: return
        val body = player.registryAccess().celestialBodies.forDimension(event.to) ?: return
        recordArrival(player, body.key().location(), body.key().displayName)
    }

    internal fun arrival(player: ServerPlayer) {
        val body = player.level().celestialBody ?: return
        recordArrival(player, body.key().location(), body.key().displayName)
    }

    private fun recordArrival(player: ServerPlayer, body: net.minecraft.resources.ResourceLocation, name: Component) {
        val data = data(player.serverLevel())
        if (!data.arrive(player.uuid, body)) return
        val team = data.teamOf(player.uuid) ?: return
        team.members.keys.mapNotNull(player.server.playerList::getPlayer).forEach {
            it.sendSystemMessage(Component.translatable("race.chat.reached", teamTitle(team), name, team.reached.getValue(body)))
        }
        sync(player.server)
    }

    internal fun tick(event: ServerTickEvent.Post) {
        data(event.server.overworld()).tick(event.server.playerList.players.map { it.uuid }.toSet())
    }

    internal fun invite(sender: ServerPlayer, payload: InviteRacePayload): Boolean {
        val target = sender.server.playerList.getPlayer(payload.player) ?: return false
        if (sender.level() !== target.level() || sender.distanceToSqr(target) > 25 * 25) return false
        val data = data(sender.serverLevel())
        if (!data.invite(sender.uuid, payload.team, target.uuid)) return false
        val team = data.team(payload.team) ?: return false
        target.sendSystemMessage(Component.translatable("gui.space_race.chat.invite_received", sender.displayName)
            .append("  ").append(Component.translatable("gui.space_race.chat.to_join", teamTitle(team),
                Component.literal("/joinspacerace").withStyle { it.withClickEvent(ClickEvent(ClickEvent.Action.RUN_COMMAND, "/joinspacerace")) })))
        return true
    }

    internal fun accept(sender: ServerPlayer, id: Int): Boolean {
        val data = data(sender.serverLevel())
        if (!data.accept(sender.uuid, sender.gameProfile.name, id)) return false
        messageMembers(sender.server, data.team(id), "gui.space_race.chat.add_success", sender.gameProfile.name)
        arrival(sender)
        return true
    }

    internal fun remove(sender: ServerPlayer, payload: RemoveRacePayload): Boolean {
        val data = data(sender.serverLevel())
        val name = data.team(payload.team)?.members?.get(payload.member) ?: return false
        if (!data.remove(sender.uuid, payload.team, payload.member)) return false
        messageMembers(sender.server, data.team(payload.team), "gui.space_race.chat.remove_success", name)
        sender.server.playerList.getPlayer(payload.member)?.let(::arrival)
        return true
    }

    private fun messageMembers(server: MinecraftServer, team: RaceTeam?, key: String, name: String) {
        team?.members?.keys?.mapNotNull(server.playerList::getPlayer)?.forEach { it.sendSystemMessage(Component.translatable(key, name)) }
    }

    internal fun sync(server: MinecraftServer, previous: List<RaceTeam> = emptyList(), only: ServerPlayer? = null) {
        val data = data(server.overworld())
        val teams = data.all
        for (player in only?.let(::listOf) ?: server.playerList.players) {
            for (old in previous) if (data.team(old.id) == null) PacketDistributor.sendToPlayer(player, RemoveRaceSyncPayload(old.id))
            for (team in teams) PacketDistributor.sendToPlayer(player, RaceTeamPayload(team.save(player.uuid in team.members)))
            status(player)
        }
    }

    internal fun status(player: ServerPlayer, open: Int = RaceStatusPayload.NONE) {
        val data = data(player.serverLevel())
        PacketDistributor.sendToPlayer(player, RaceStatusPayload(data.teamOf(player.uuid)?.id ?: 0, data.invitation(player.uuid) ?: 0, open))
    }

    internal fun teamTitle(team: RaceTeam): Component = if (team.name == RaceTeam.DEFAULT_NAME) Component.translatable(team.name) else Component.literal(team.name)
}
