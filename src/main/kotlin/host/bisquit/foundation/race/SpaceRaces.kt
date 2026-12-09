package host.bisquit.foundation.race

import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.crafting.SchematicPage
import host.bisquit.foundation.crafting.SchematicPages
import host.bisquit.foundation.crafting.UnlockedSchematics
import host.bisquit.foundation.race.client.RaceClient
import host.bisquit.foundation.space.celestialBodies
import host.bisquit.foundation.space.celestialBody
import host.bisquit.foundation.space.forDimension
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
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
    fun data(level: ServerLevel): RaceData = level.server.overworld().dataStorage.computeIfAbsent(RaceData.FACTORY, "foundation_races")

    fun sameTeam(a: UUID, b: UUID, level: Level): Boolean {
        if (level is ServerLevel) return data(level).teamOf(a)?.members?.containsKey(b) == true
        return FMLEnvironment.getDist().isClient && RaceClient.sameTeam(a, b)
    }

    fun flagFor(player: Player) = when (val level = player.level()) {
        is ServerLevel -> data(level).teamOf(player.uuid)?.flag
        else -> if (FMLEnvironment.getDist().isClient) RaceClient.flagFor(player.uuid) else null
    }

    internal fun login(event: PlayerEvent.PlayerLoggedInEvent) {
        val player = event.entity as? ServerPlayer ?: return
        val data = data(player.serverLevel())
        data.personal(player.uuid, player.gameProfile.name)
        data.renameMember(player.uuid, player.gameProfile.name)
        sync(player)
        data.teamOf(player.uuid)?.let { syncTeam(player.server, it) }
        applySchematics(player)
        arrival(player)
    }

    internal fun changedDimension(event: PlayerEvent.PlayerChangedDimensionEvent) {
        val player = event.entity as? ServerPlayer ?: return
        val body = player.registryAccess().celestialBodies.forDimension(event.to) ?: return
        recordArrival(player, body.key().identifier())
    }

    internal fun respawned(event: PlayerEvent.PlayerRespawnEvent) {
        (event.entity as? ServerPlayer)?.let(::arrival)
    }

    internal fun arrival(player: ServerPlayer) {
        val body = player.level().celestialBody ?: return
        recordArrival(player, body.key().identifier())
    }

    private fun recordArrival(player: ServerPlayer, body: Identifier) {
        val data = data(player.serverLevel())
        if (!data.arrive(player.uuid, body)) return
        data.teamOf(player.uuid)?.let { syncTeam(player.server, it) }
    }

    internal fun tick(event: ServerTickEvent.Post) {
        val data = data(event.server.overworld())
        val players = event.server.playerList.players
        data.tick(players.map { it.uuid })
        if (AdminConfig.enableSpaceRaceManagerPopup.get()) for (player in players) {
            if (player.tickCount >= 25 && !data.hasSeenWelcome(player.uuid)) {
                if (data.teamOf(player.uuid)?.name == RaceTeam.DEFAULT_NAME) status(player, RaceStatusPayload.EDITOR)
                data.markWelcomeSeen(player.uuid)
            }
        }
    }

    internal fun shareSchematic(player: ServerPlayer, page: SchematicPage) {
        val data = data(player.serverLevel())
        data.shareSchematic(player.uuid, page.id)
        data.teamOf(player.uuid)?.members?.keys?.mapNotNull(player.server.playerList::getPlayer)?.forEach(::applySchematics)
    }

    private fun applySchematics(player: ServerPlayer) {
        data(player.serverLevel()).takeSchematics(player.uuid).forEach { id -> SchematicPages.find(id)?.let { UnlockedSchematics.unlock(player, it) } }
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

    /** Sends the player's own team, the team inviting them and their status, for a client that may hold none or stale teams. */
    internal fun sync(player: ServerPlayer) {
        val data = data(player.serverLevel())
        listOfNotNull(data.teamOf(player.uuid), data.invitation(player.uuid)?.let(data::team)).forEach { team ->
            view(player, team, data)?.let { PacketDistributor.sendToPlayer(player, RaceTeamPayload(it)) }
        }
        status(player)
    }

    /** What [player] may see of [team]: members all of it, an invited player the join preview, anyone else nothing. */
    private fun view(player: ServerPlayer, team: RaceTeam, data: RaceData) = when {
        player.uuid in team.members -> team.save()
        data.invitation(player.uuid) == team.id -> team.save(full = false)
        else -> null
    }

    /** Sends the player's own team, whose timer advances without broadcasts, and their status. */
    internal fun refresh(player: ServerPlayer) {
        data(player.serverLevel()).teamOf(player.uuid)?.let { PacketDistributor.sendToPlayer(player, RaceTeamPayload(it.save())) }
        status(player)
    }

    /** Snapshot taken before a mutation; [publish] then broadcasts only the teams it changed and the statuses of the players it moved. */
    internal class Change(private val server: MinecraftServer) {
        private val data = data(server.overworld())
        private val teams = data.all.associateBy { it.id }
        private val statuses = server.playerList.players.associate { it.uuid to statusOf(it) }

        fun publish() {
            teams.keys.filter { data.team(it) == null }.forEach { PacketDistributor.sendToAllPlayers(RemoveRaceSyncPayload(it)) }
            data.all.filter { teams[it.id] !== it }.forEach { syncTeam(server, it) }
            server.playerList.players.forEach { if (statuses[it.uuid] != statusOf(it)) sync(it) }
        }
    }

    /** Sends a changed team to the players who may see it and tells everyone else to forget it. */
    private fun syncTeam(server: MinecraftServer, team: RaceTeam) {
        val data = data(server.overworld())
        server.playerList.players.forEach { player ->
            PacketDistributor.sendToPlayer(player, view(player, team, data)?.let(::RaceTeamPayload) ?: RemoveRaceSyncPayload(team.id))
        }
    }

    private fun statusOf(player: ServerPlayer, open: Int = RaceStatusPayload.NONE) = data(player.serverLevel()).let {
        RaceStatusPayload(it.teamOf(player.uuid)?.id ?: 0, it.invitation(player.uuid) ?: 0, open)
    }

    internal fun status(player: ServerPlayer, open: Int = RaceStatusPayload.NONE) = PacketDistributor.sendToPlayer(player, statusOf(player, open))

    internal fun teamTitle(team: RaceTeam): Component =
        if (team.name == RaceTeam.DEFAULT_NAME) Component.translatable(team.name) else Component.literal(team.name)
}
