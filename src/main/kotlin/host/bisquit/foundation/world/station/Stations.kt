package host.bisquit.foundation.world.station

import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.map.CelestialMap
import host.bisquit.foundation.world.station.client.StationClient
import host.bisquit.foundation.world.station.test.StationGameTests
import host.bisquit.foundation.world.travel.Journeys
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.player.PlayerEvent

/**
 * Space stations: each orbit is one shared void dimension ([StationOrbit]) and each station a far-apart square in it
 * ([StationGrid]). Records live in [StationBook]; [ServerStations] serves the celestial map and travel; [StationBounds]
 * keeps visitors on their own station.
 */
object Stations : Feature {
    override fun register(modBus: IEventBus) {
        CelestialMap.stations = ServerStations
        Journeys.stations = ServerStations
        NeoForge.EVENT_BUS.addListener(StationCommands::register)
        NeoForge.EVENT_BUS.addListener(StationBounds::onPlayerTick)
        NeoForge.EVENT_BUS.addListener(StationBounds::onEntityTick)
        NeoForge.EVENT_BUS.addListener { event: PlayerEvent.PlayerChangedDimensionEvent ->
            StationBounds.forget(event)
            val player = event.entity as? ServerPlayer
            val orbit = player?.level()?.dimension()?.let(StationOrbit::forDimension)
            if (player != null && orbit != null && orbit != StationOrbit.OVERWORLD && AdminConfig.spaceStationsRequirePermission.get()) {
                player.sendSystemMessage(Component.literal("Use /ssinvite <playername> to allow entry to your space station.").withStyle(ChatFormatting.YELLOW))
            }
        }
        NeoForge.EVENT_BUS.addListener { event: PlayerEvent.PlayerRespawnEvent -> StationBounds.forget(event) }
        NeoForge.EVENT_BUS.addListener { event: PlayerEvent.PlayerLoggedOutEvent -> StationBounds.forget(event) }
        if (FMLEnvironment.getDist().isClient) StationClient.register(modBus)
    }

    override val gameTests = listOf(StationGameTests::class.java)
}
