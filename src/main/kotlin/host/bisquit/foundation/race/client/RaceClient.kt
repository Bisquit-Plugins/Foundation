package host.bisquit.foundation.race.client

import host.bisquit.foundation.race.RaceStatusPayload
import host.bisquit.foundation.race.RaceTeam
import host.bisquit.foundation.race.RaceTeamPayload
import host.bisquit.foundation.race.RequestRacePayload
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.PauseScreen
import net.minecraft.network.chat.Component
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.client.event.ScreenEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.client.network.ClientPacketDistributor
import java.util.UUID

internal object RaceClient {
    private val teams = mutableMapOf<Int, RaceTeam>()
    private var ownId = 0
    var invitedId = 0
        private set
    private var pending = RaceStatusPayload.NONE
    val ownTeam get() = teams[ownId]
    val invitedTeam get() = teams[invitedId]

    fun sameTeam(a: UUID, b: UUID) = teams.values.any { a in it.members && b in it.members }
    fun flagFor(player: UUID) = teams.values.firstOrNull { player in it.members }?.flag
    fun remove(id: Int) { teams.remove(id) }

    fun receive(payload: RaceTeamPayload) {
        val team = payload.team
        teams[team.id] = team
    }

    fun receive(payload: RaceStatusPayload) {
        ownId = payload.own
        invitedId = payload.invited
        if (payload.open != RaceStatusPayload.NONE) pending = payload.open
    }

    fun register() {
        NeoForge.EVENT_BUS.addListener { event: ScreenEvent.Init.Post ->
            val screen = event.screen
            if (screen is PauseScreen) event.addListener(GradientButton(screen.width - 100, screen.height - 35, 100, 35,
                Component.translatable("gui.space_race.create.title.name"), lines = listOf(
                    Component.translatable("gui.space_race.create.title.name.0"), Component.translatable("gui.space_race.create.title.name.1"),
                )) {
                val mc = Minecraft.getInstance()
                val team = ownTeam
                if (team != null) {
                    mc.gui.setScreen(NewSpaceRaceScreen(screen, team))
                    ClientPacketDistributor.sendToServer(RequestRacePayload(RaceStatusPayload.NONE))
                } else {
                    mc.gui.setScreen(null)
                    ClientPacketDistributor.sendToServer(RequestRacePayload(RaceStatusPayload.EDITOR))
                }
            })
        }
        NeoForge.EVENT_BUS.addListener { _: ClientPlayerNetworkEvent.LoggingOut ->
            teams.clear()
            ownId = 0
            invitedId = 0
            pending = RaceStatusPayload.NONE
        }
        NeoForge.EVENT_BUS.addListener { _: ClientTickEvent.Post ->
            val mc = Minecraft.getInstance()
            if (pending != RaceStatusPayload.NONE && mc.player != null && (mc.gui.screen() == null || mc.gui.screen() is PauseScreen)) {
                val open = pending
                pending = RaceStatusPayload.NONE
                if (open == RaceStatusPayload.EDITOR) ownTeam?.let { mc.gui.setScreen(NewSpaceRaceScreen(mc.gui.screen(), it)) }
                else invitedTeam?.let { mc.gui.setScreen(JoinSpaceRaceScreen(mc.gui.screen(), it)) }
            }
        }
    }
}
