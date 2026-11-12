package host.bisquit.foundation.map.test

import com.mojang.authlib.GameProfile
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.test.AdminGameTests
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.machine.test.MachineGameTests
import host.bisquit.foundation.map.CelestialMap
import host.bisquit.foundation.map.CreateStationPayload
import host.bisquit.foundation.map.DestinationChosenEvent
import host.bisquit.foundation.map.MapBodies
import host.bisquit.foundation.map.MapRoute
import host.bisquit.foundation.map.OpenMapPayload
import host.bisquit.foundation.map.SpaceStations
import host.bisquit.foundation.map.Station
import host.bisquit.foundation.map.TravelOffer
import host.bisquit.foundation.rocket.RocketEngine
import host.bisquit.foundation.rocket.RocketItem
import host.bisquit.foundation.space.CelestialBodies
import host.bisquit.foundation.space.CelestialBody
import host.bisquit.foundation.space.celestialBodies
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.network.Connection
import net.minecraft.network.PacketSendListener
import net.minecraft.network.protocol.Packet
import net.minecraft.network.protocol.PacketFlow
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ClientInformation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.network.CommonListenerCookie
import net.minecraft.server.network.ServerGamePacketListenerImpl
import net.minecraft.world.item.ItemStack
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.common.crafting.SizedIngredient
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate
import java.util.UUID
import java.util.function.Consumer
import io.netty.channel.embedded.EmbeddedChannel

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object MapGameTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun unchangedMapDataWaitsUntilScreenCloses(helper: GameTestHelper) {
        val player = AdminGameTests.mockPlayer(helper)
        val payload = OpenMapPayload(1, listOf(CelestialBodies.MOON), false, emptyMap(), emptyMap())
        try {
            helper.assertTrue(CelestialMap.deliver(player, payload), "The initial map must open")
            helper.assertFalse(CelestialMap.deliver(player, payload.copy()), "An open map must not receive identical periodic data")
            helper.assertTrue(CelestialMap.deliver(player, payload.copy(tier = 2)), "Changed travel data must reach the open map")
            CelestialMap.screenClosed(player)
            helper.assertTrue(CelestialMap.deliver(player, payload.copy(tier = 2)), "The next existing retry must reopen a closed map")
        } finally {
            CelestialMap.forget(player.uuid)
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun staleTravelOfferCannotCreateAStation(helper: GameTestHelper) {
        val player = AdminGameTests.mockPlayer(helper)
        val previous = CelestialMap.stations
        var builds = 0
        CelestialMap.stations = object : SpaceStations by SpaceStations.None {
            override fun cost(player: ServerPlayer, planet: ResourceKey<CelestialBody>) = emptyList<SizedIngredient>()
            override fun create(player: ServerPlayer, planet: ResourceKey<CelestialBody>): Boolean { builds++; return true }
        }
        try {
            CelestialMap.offer(player, 1, true)
            MachineGameTests.deliverPacket(player, CreateStationPayload(CelestialBodies.OVERWORLD))
            helper.assertTrue(builds == 0, "A stale offer without the exited rocket must not build or charge for a station")
        } finally {
            CelestialMap.stations = previous
            CelestialMap.forget(player.uuid)
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun mapRoutesConsumeFuelAndRequireInterstellarEngines(helper: GameTestHelper) {
        val bodies = MapBodies(helper.level.registryAccess().celestialBodies)
        val source = checkNotNull(bodies[CelestialBodies.OVERWORLD])
        val moon = checkNotNull(bodies[CelestialBodies.MOON])
        val fuel = RocketEngine.FUEL_ENGINE
        val route = MapRoute.between(bodies, source, moon, 1, fuel, 1000, false)
        helper.assertTrue(route.allowed && route.tier == 1 && route.fuel == 870 && route.duration > 0,
            "Lunar travel must use its orbital distance for fuel and transit")
        val remote = checkNotNull(bodies[ResourceKey.create(CelestialBodies.REGISTRY, Foundation.id("proxima_b"))])
        val slow = MapRoute.between(bodies, source, remote, 6, fuel, 1000, false)
        val fast = MapRoute.between(bodies, source, remote, 6, RocketEngine.SUBLIGHT_ENGINE, 1000, false)
        helper.assertTrue(!slow.allowed && fast.allowed && fast.speed > slow.speed, "Interstellar travel requires a sublight engine and uses its transit speed")
        helper.succeed()
    }

    private val SATURN = ResourceKey.create(CelestialBodies.REGISTRY, Foundation.id("saturn"))

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun flightOffersUseDistanceRatherThanProviderTier(helper: GameTestHelper) = withPlayer(helper) { player, _ ->
        val item = BuiltInRegistries.ITEM.get(Foundation.id("tier_2_rocket"))
        val rocket = checkNotNull(RocketItem.create(helper.level, ItemStack(item)))
        rocket.moveTo(helper.absoluteVec(Vec3(8.5, 2.0, 8.5)))
        rocket.fuelTank.fill(FluidStack(SpaceFluids.FUEL.source.get(), 1000), IFluidHandler.FluidAction.EXECUTE)
        helper.assertTrue(player.startRiding(rocket), "The traveller must ride the test rocket")
        try {
            val offer = CelestialMap.offer(player, 2, false)
            helper.assertTrue(CelestialBodies.VENUS in offer.bodies,
                "Asmodeus travel reaches Venus with tier 2 by orbital distance, despite its provider tier 3")
            val mercury = ResourceKey.create(CelestialBodies.REGISTRY, Foundation.id("mercury"))
            helper.assertFalse(mercury in offer.bodies, "Mercury's distance still requires tier 3")
        } finally {
            player.stopRiding()
        }
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun bodiesOfferedForEachTier(helper: GameTestHelper) {
        val registry = helper.level.registryAccess().celestialBodies
        val tier1 = CelestialMap.destinationsForTier(registry, 1)
        val tier2 = CelestialMap.destinationsForTier(registry, 2)
        with(CelestialBodies) {
            helper.assertTrue(OVERWORLD in tier1 && MOON in tier1, "Tier 1 must reach the Overworld and the Moon: $tier1")
            helper.assertTrue(MARS !in tier1 && MARS in tier2, "Mars needs exactly tier 2")
            helper.assertTrue(ASTEROIDS !in tier2, "The asteroids need tier 3")
            helper.assertTrue(SUN !in tier2 && SATURN !in CelestialMap.destinationsForTier(registry, Int.MAX_VALUE), "Unreachable bodies are never offered")
            helper.assertTrue(OVERWORLD_STATION !in CelestialMap.destinationsForTier(registry, Int.MAX_VALUE), "Station bodies depend on the player's stations")
        }
        helper.assertTrue(tier1.all { registry.get(it)?.tier == 1 }, "Tier 1 offered a body above tier 1")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun bodyNotOfferedIsRejected(helper: GameTestHelper) = withPlayer(helper) { player, chosen ->
        CelestialMap.offer(player, 1, false)
        helper.assertFalse(CelestialMap.choose(player, CelestialBodies.MARS, null), "Mars was not offered to a tier 1 rocket")
        helper.assertFalse(CelestialMap.choose(player, CelestialBodies.MOON, 7), "A station id on a body that is not a station")
        helper.assertTrue(chosen.isEmpty(), "A rejected choice posted an event")
        helper.assertTrue(CelestialMap.choose(player, CelestialBodies.MOON, null), "A rejected choice must keep the offer")
        CelestialMap.forget(player.uuid)
        helper.assertFalse(CelestialMap.choose(player, CelestialBodies.MOON, null), "Choosing without an open map")
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun unreachableBodyIsRejected(helper: GameTestHelper) = withPlayer(helper) { player, chosen ->
        CelestialMap.offers[player.uuid] = TravelOffer(Int.MAX_VALUE, setOf(SATURN, CelestialBodies.SUN), false)
        helper.assertFalse(CelestialMap.choose(player, SATURN, null), "Saturn has no destination")
        helper.assertFalse(CelestialMap.choose(player, CelestialBodies.SUN, null), "The Sun has no destination")
        helper.assertTrue(chosen.isEmpty(), "An unreachable body posted an event")
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun validChoicePostsEvent(helper: GameTestHelper) = withPlayer(helper) { player, chosen ->
        CelestialMap.offer(player, 2, false)
        helper.assertTrue(CelestialMap.choose(player, CelestialBodies.MARS, null), "Mars must be accepted for tier 2")
        val event = chosen.singleOrNull()
        helper.assertTrue(event?.player === player && event.body.`is`(CelestialBodies.MARS) && event.station == null,
            "Expected one event for Mars, got $chosen")
        helper.assertFalse(CelestialMap.choose(player, CelestialBodies.MARS, null), "An offer is used up by one choice")
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun stationsComeFromTheProvider(helper: GameTestHelper) = withPlayer(helper) { player, chosen ->
        val previous = CelestialMap.stations
        CelestialMap.stations = object : SpaceStations by SpaceStations.None {
            override fun visible(player: ServerPlayer, planet: ResourceKey<CelestialBody>) =
                if (planet == CelestialBodies.OVERWORLD) listOf(Station(3, "Home", player.uuid, player.scoreboardName)) else emptyList()
        }
        try {
            val offer = CelestialMap.offer(player, 1, false)
            helper.assertTrue(CelestialBodies.OVERWORLD_STATION in offer.bodies, "A visible station offers its station body")
            helper.assertTrue(CelestialBodies.MARS_STATION !in offer.bodies, "No station around Mars")
            helper.assertFalse(CelestialMap.choose(player, CelestialBodies.OVERWORLD_STATION, null), "A station body needs a station id")
            helper.assertFalse(CelestialMap.choose(player, CelestialBodies.OVERWORLD_STATION, 4), "Station 4 is not visible to the player")
            helper.assertTrue(CelestialMap.choose(player, CelestialBodies.OVERWORLD_STATION, 3), "Station 3 is visible")
            helper.assertTrue(chosen.singleOrNull()?.station == 3, "The event must carry the station id")
        } finally {
            CelestialMap.stations = previous
        }
    }

    /** Runs [test] with a fresh player and the events posted for them, then cleans up and succeeds. */
    private fun withPlayer(helper: GameTestHelper, test: (ServerPlayer, List<DestinationChosenEvent>) -> Unit) {
        val player = ServerPlayer(helper.level.server, helper.level, GameProfile(UUID.randomUUID(), "map-test"), ClientInformation.createDefault())
        val connection = Connection(PacketFlow.SERVERBOUND).also { EmbeddedChannel(it) }
        object : ServerGamePacketListenerImpl(helper.level.server, connection, player, CommonListenerCookie.createInitial(player.gameProfile, false)) {
            override fun send(packet: Packet<*>, listener: PacketSendListener?) {}
        }
        val chosen = mutableListOf<DestinationChosenEvent>()
        val listener = Consumer<DestinationChosenEvent> { if (it.player === player) chosen += it }
        NeoForge.EVENT_BUS.addListener(DestinationChosenEvent::class.java, listener)
        try {
            test(player, chosen)
        } finally {
            NeoForge.EVENT_BUS.unregister(listener)
            CelestialMap.forget(player.uuid)
        }
        helper.succeed()
    }
}
