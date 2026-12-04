package host.bisquit.foundation.world.travel.test

import com.mojang.authlib.GameProfile
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.test.AdminGameTests
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.machine.test.MachineGameTests
import host.bisquit.foundation.map.CelestialMap
import host.bisquit.foundation.map.ChooseDestinationPayload
import host.bisquit.foundation.map.DestinationChosenEvent
import host.bisquit.foundation.player.GearSlot
import host.bisquit.foundation.player.PlayerGear
import host.bisquit.foundation.rocket.PadKind
import host.bisquit.foundation.rocket.RocketEntity
import host.bisquit.foundation.rocket.RocketItem
import host.bisquit.foundation.space.CelestialBodies
import host.bisquit.foundation.space.celestialBodies
import host.bisquit.foundation.world.travel.ArrivalVehicle
import host.bisquit.foundation.world.travel.Arrivals
import host.bisquit.foundation.world.travel.CargoHold
import host.bisquit.foundation.world.travel.EntryPod
import host.bisquit.foundation.world.travel.Journeys
import host.bisquit.foundation.world.travel.Lander
import host.bisquit.foundation.world.travel.LanderKey
import host.bisquit.foundation.world.travel.LanderKeysPayload
import host.bisquit.foundation.world.travel.Landing
import host.bisquit.foundation.world.travel.LandingBalloons
import host.bisquit.foundation.world.travel.Parachest
import host.bisquit.foundation.world.travel.ParachestBlock
import host.bisquit.foundation.world.travel.ParachestBlockEntity
import host.bisquit.foundation.world.travel.Parachutes
import host.bisquit.foundation.world.travel.RocketCargo
import host.bisquit.foundation.world.travel.Travel
import host.bisquit.foundation.world.travel.Vehicle
import io.netty.channel.embedded.EmbeddedChannel
import net.minecraft.core.BlockPos
import net.minecraft.nbt.CompoundTag
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.network.Connection
import net.minecraft.network.PacketSendListener
import net.minecraft.network.protocol.Packet
import net.minecraft.network.protocol.PacketFlow
import net.minecraft.server.level.ClientInformation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.network.CommonListenerCookie
import net.minecraft.server.network.ServerGamePacketListenerImpl
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityType
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.GameType
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate
import java.util.UUID
import kotlin.math.abs

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object TravelGameTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun landerRejectsForgedKeyMasksAndInactiveRiders(helper: GameTestHelper) {
        val player = AdminGameTests.mockPlayer(helper)
        val lander = requireNotNull(Travel.lander.get().create(helper.level))
        lander.moveTo(helper.absoluteVec(Vec3(8.5, 5.0, 8.5)))
        helper.level.addFreshEntity(lander)
        player.startRiding(lander, true)
        for (mask in listOf(-1, Int.MAX_VALUE)) MachineGameTests.deliverPacket(player,
            LanderKeysPayload(mask))
        helper.assertTrue(lander.keys == 0, "Invalid masks must not set flight controls")
        player.setGameMode(GameType.SPECTATOR)
        player.startRiding(lander, true)
        MachineGameTests.deliverPacket(player,
            LanderKeysPayload(LanderKey.JUMP.bit))
        helper.assertTrue(lander.keys == 0, "A spectator must not steer the lander")
        player.stopRiding()
        lander.discard()
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun arrivalVehicleIgnoresCactusDamage(helper: GameTestHelper) {
        val lander = requireNotNull(Travel.lander.get().create(helper.level))
        val at = helper.absolutePos(BlockPos(8, 3, 8))
        lander.setPos(Vec3.atBottomCenterOf(at))
        lander.hurt(helper.level.damageSources().cactus(), 100f)
        helper.assertTrue(!lander.isRemoved, "cactus must not destroy an arrival vehicle")
        lander.discard()
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun landedChestClampsReturnedFuelToItsTank(helper: GameTestHelper) {
        val falling = CargoHold().apply { load(cargo().copy(fuel = CargoHold.CAPACITY + 1000)) }
        val landed = CargoHold().apply { copyFrom(falling) }
        helper.assertTrue(falling.fuel.fluidAmount == CargoHold.CAPACITY + 1000, "The falling chest keeps the complete return payload")
        helper.assertTrue(landed.fuel.fluidAmount == CargoHold.CAPACITY && landed.items.getItem(3).count == 5,
            "Placing the chest caps fuel while preserving its cargo")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun emptyCargoGetsTheSmallestHold(helper: GameTestHelper) {
        val hold = CargoHold().apply { load(RocketCargo(emptyList(), 0)) }
        hold.items.setItem(1, ItemStack(Items.DIAMOND))
        val tag = CompoundTag().also { hold.save(it, helper.level.registryAccess()) }
        val reloaded = CargoHold().apply { load(tag, helper.level.registryAccess()) }
        helper.assertTrue(hold.items.containerSize == 3 && reloaded.items.containerSize == 3, "Empty cargo gets the 3-slot hold")
        helper.assertTrue(reloaded.items.getItem(1).`is`(Items.DIAMOND), "The rocket slot survives a reload")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun emptyJourneyDoesNotDropParachest(helper: GameTestHelper) {
        val player = traveller(helper)
        val destination = requireNotNull(helper.level.server.getLevel(Level.NETHER))
        val at = Vec3(player.x, 120.0, player.z)
        Journeys.travel(player, RocketCargo(List(20) { ItemStack.EMPTY }, 0), Landing(destination, at, parachute = true))
        helper.runAfterDelay(10) {
            try {
                helper.assertTrue(destination.getEntitiesOfClass(Parachest::class.java, AABB.ofSize(at, 16.0, 64.0, 16.0)).isEmpty(),
                    "An empty journey must not drop a parachest")
                helper.succeed()
            } finally { leave(player) }
        }
    }

    private const val ROCKET = "tier_1_rocket"

    private fun item(id: String) = BuiltInRegistries.ITEM.get(Foundation.id(id))

    /** An 18-slot hold, as an arrival vehicle hands it back: five diamonds in slot 3, a launch pad, a rocket, 300 mB of fuel. */
    private fun cargo() = RocketCargo(
        List(18) { if (it == 3) ItemStack(Items.DIAMOND, 5) else ItemStack.EMPTY } + PadKind.STANDARD.padItems + ItemStack(item(ROCKET)),
        300,
    )

    private fun assertHandedBack(helper: GameTestHelper, hold: CargoHold, what: String) {
        val items = hold.items
        helper.assertTrue(items.containerSize == 21, "$what holds the rocket's 18 slots, pad, rocket and canister slot, got ${items.containerSize}")
        helper.assertTrue(items.getItem(3).`is`(Items.DIAMOND) && items.getItem(3).count == 5, "$what has the cargo")
        helper.assertTrue(items.getItem(18).`is`(PadKind.STANDARD.single.asItem()) && items.getItem(18).count == 9, "$what has the launch pad")
        helper.assertTrue(items.getItem(19).`is`(item(ROCKET)), "$what has the rocket")
        helper.assertTrue(hold.fuel.fluidAmount == 300, "$what has the fuel, got ${hold.fuel.fluidAmount}")
    }

    /** A server player in [helper]'s level whose connection drops every packet, so travel can run a full dimension change. */
    private fun traveller(helper: GameTestHelper): ServerPlayer {
        val level = helper.level
        val profile = GameProfile(UUID.randomUUID(), "traveller")
        val player = ServerPlayer(level.server, level, profile, ClientInformation.createDefault())
        val connection = Connection(PacketFlow.SERVERBOUND).also { EmbeddedChannel(it) }
        object : ServerGamePacketListenerImpl(level.server, connection, player, CommonListenerCookie.createInitial(profile, false)) {
            override fun send(packet: Packet<*>, listener: PacketSendListener?) {}
        }
        player.moveTo(helper.absoluteVec(Vec3(8.5, 2.0, 8.5)))
        level.addNewPlayer(player)
        return player
    }

    private fun leave(player: ServerPlayer) {
        player.stopRiding()
        CelestialMap.forget(player.uuid)
        player.serverLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED)
    }

    private fun withTraveller(helper: GameTestHelper, test: (ServerPlayer) -> Unit) {
        val player = traveller(helper)
        try {
            test(player)
        } finally {
            leave(player)
        }
    }

    private fun arrivesIn(helper: GameTestHelper, vehicle: Vehicle) = withTraveller(helper) { player ->
        val nether = requireNotNull(helper.level.server.getLevel(Level.NETHER))
        Journeys.travel(player, cargo(), Landing(nether, Vec3(player.x, 120.0, player.z), vehicle))
        val ride = player.vehicle as? ArrivalVehicle
        try {
            helper.assertTrue(player.level() === nether, "The player must arrive in the destination level")
            helper.assertTrue(ride?.type == vehicle.entityType && ride.level() === nether, "The player must ride a $vehicle there, rides ${player.vehicle}")
            assertHandedBack(helper, requireNotNull(ride).hold, "The $vehicle")
            helper.assertFalse(Parachutes.deployed(player), "No parachute inside a vehicle")
        } finally {
            ride?.discard()
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun arrivesInLander(helper: GameTestHelper) = arrivesIn(helper, Vehicle.LANDER)

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun arrivesInBalloons(helper: GameTestHelper) = arrivesIn(helper, Vehicle.BALLOONS)

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun arrivesInEntryPod(helper: GameTestHelper) = arrivesIn(helper, Vehicle.ENTRY_POD)

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun arrivesInVenusEntryPod(helper: GameTestHelper) = arrivesIn(helper, Vehicle.VENUS_ENTRY_POD)

    /**
     * The parachest appears once its Nether chunk has generated, which is slow on a busy test server, and may already
     * have landed as a block when the test looks.
     */
    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 1200)
    @JvmStatic
    fun arrivesUnderParachuteWithParachest(helper: GameTestHelper) {
        val player = traveller(helper)
        PlayerGear.inventory(player)[GearSlot.PARACHUTE] = ItemStack(item("lime_parachute"))
        val nether = requireNotNull(helper.level.server.getLevel(Level.NETHER))
        val chestAt = Vec3(player.x + 2, 200.0, player.z)
        Journeys.travel(player, cargo(), Landing(nether, Vec3(player.x, 210.0, player.z), parachute = true, chest = chestAt))
        helper.assertTrue(player.level() === nether && player.vehicle == null, "The player must arrive on their own")
        helper.assertTrue(Parachutes.deployed(player), "The parachute must open")
        helper.succeedWhen {
            val falling = nether.getEntitiesOfClass(Parachest::class.java, AABB.ofSize(chestAt, 4.0, 512.0, 4.0))
            val landed = BlockPos.betweenClosed(BlockPos.containing(chestAt.x - 3, 0.0, chestAt.z - 3), BlockPos.containing(chestAt.x + 3, 255.0, chestAt.z + 3))
                .mapNotNull { nether.getBlockEntity(it) as? ParachestBlockEntity }
            helper.assertTrue(falling.size + landed.size == 1, "One parachest, falling or landed, got $falling and $landed")
            val color = falling.firstOrNull()?.color ?: landed.first().blockState.getValue(ParachestBlock.COLOR)
            helper.assertTrue(color == DyeColor.LIME, "The parachest takes the parachute's color, got $color")
            assertHandedBack(helper, falling.firstOrNull()?.hold ?: landed.first().hold, "The parachest")
            falling.forEach(Entity::discard)
            landed.forEach {
                it.hold.items.clearContent()
                nether.setBlockAndUpdate(it.blockPos, Blocks.AIR.defaultBlockState())
            }
            leave(player)
        }
    }

    /** A tier 1 rocket ridden by [player], launched just below the Overworld's exit height so it reaches space in a few ticks. */
    private fun launch(helper: GameTestHelper, player: ServerPlayer): RocketEntity {
        val rocket = requireNotNull(RocketItem.create(helper.level, ItemStack(item(ROCKET))))
        rocket.moveTo(helper.absoluteVec(Vec3(8.5, 0.0, 8.5)).with(Direction.Axis.Y, 1198.0))
        helper.level.addFreshEntity(rocket)
        rocket.fuelTank.fill(FluidStack(SpaceFluids.FUEL.source.get(), 300), IFluidHandler.FluidAction.EXECUTE)
        player.startRiding(rocket, true)
        rocket.launchNow()
        return rocket
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 200)
    @JvmStatic
    fun choiceIsHonouredOnce(helper: GameTestHelper) {
        val player = traveller(helper)
        PlayerGear.inventory(player)[GearSlot.PARACHUTE] = ItemStack(item("parachute"))
        val rocket = launch(helper, player)
        helper.startSequence()
            .thenWaitUntil {
                helper.assertTrue(rocket.phase == RocketEntity.Phase.EXITED && player.uuid in CelestialMap.offers,
                    "The rocket must reach space and the server must offer its travel map")
            }
            .thenExecute {
                repeat(2) { MachineGameTests.deliverPacket(player,
                    ChooseDestinationPayload(CelestialBodies.OVERWORLD, null)) }
                val chests = helper.level.getEntitiesOfClass(Parachest::class.java, AABB.ofSize(player.position(), 16.0, 64.0, 16.0))
                try {
                    helper.assertTrue(rocket.isRemoved && player.vehicle == null, "The rocket is captured and removed")
                    helper.assertTrue(player.y == 250.0 && Parachutes.deployed(player), "The Overworld receives players under a parachute from 250")
                    helper.assertTrue(chests.size == 1, "Exactly one parachest for a choice sent twice, got ${chests.size}")
                    val items = chests[0].hold.items
                    helper.assertTrue(items.containerSize == 3 && items.getItem(1).`is`(item(ROCKET)),
                        "The parachest has the crewed rocket and nothing for cargo")
                    helper.assertTrue(chests[0].hold.fuel.fluidAmount in 1..300 && chests[0].color == DyeColor.WHITE,
                        "The rocket's fuel, under a plain parachute")
                } finally {
                    chests.forEach(Entity::discard)
                    leave(player)
                }
            }
            .thenSucceed()
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 200)
    @JvmStatic
    fun refusedStationKeepsPlayerInRocket(helper: GameTestHelper) {
        val player = traveller(helper)
        val rocket = launch(helper, player)
        val station = helper.level.registryAccess().celestialBodies.getHolderOrThrow(CelestialBodies.OVERWORLD_STATION)
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(rocket.phase == RocketEntity.Phase.EXITED, "The rocket must reach space") }
            .thenExecute {
                NeoForge.EVENT_BUS.post(DestinationChosenEvent(player, station, 3))
                try {
                    helper.assertTrue(player.vehicle === rocket && rocket.isAlive && rocket.phase == RocketEntity.Phase.EXITED,
                        "A refused player stays in their rocket")
                    helper.assertTrue(player.level() === helper.level, "A refused player stays where they are")
                } finally {
                    rocket.discard()
                    leave(player)
                }
            }
            .thenSucceed()
    }

    private fun floor(helper: GameTestHelper) {
        for (x in 1..14) for (z in 1..14) helper.setBlock(BlockPos(x, 1, z), Blocks.STONE)
    }

    /** Spawns a vehicle of [type] at relative [at] that has finished its hold and its first push down. */
    private fun <T : ArrivalVehicle> falling(helper: GameTestHelper, type: EntityType<T>, at: Vec3, speed: Double): T {
        val vehicle = requireNotNull(type.create(helper.level))
        vehicle.hold.load(cargo())
        vehicle.moveTo(helper.absoluteVec(at))
        vehicle.tickCount = ArrivalVehicle.HOLD_TICKS + 5
        vehicle.deltaMovement = Vec3(0.0, -speed, 0.0)
        helper.level.addFreshEntity(vehicle)
        return vehicle
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 200)
    @JvmStatic
    fun landerBrakesToOneMeterASecondAndSurvivesFive(helper: GameTestHelper) {
        floor(helper)
        val braking = falling(helper, Travel.lander.get(), Vec3(4.5, 13.0, 4.5), 0.3).apply { keys = LanderKey.JUMP.bit }
        val gentle = falling(helper, Travel.lander.get(), Vec3(11.5, 2.45, 11.5), 0.44)
        val pilots = listOf(braking, gentle).map { lander -> traveller(helper).also { it.startRiding(lander, true) } }
        helper.runAfterDelay(20) {
            helper.assertTrue(braking.burning && abs(braking.deltaMovement.y + Lander.BRAKED_SPEED) < 1e-9,
                "The engine brakes the descent to 1 m/s, falling at ${braking.deltaMovement.y}")
        }
        helper.succeedWhen {
            for (lander in listOf(braking, gentle)) {
                helper.assertTrue(lander.isAlive && lander.onGround(), "Touching down at up to 5 m/s leaves the lander whole")
                helper.assertTrue(lander.y == helper.absoluteVec(Vec3(0.0, 2.0, 0.0)).y && lander.xRot == 0f, "Landed upright on the floor, at ${lander.y}")
            }
            helper.assertTrue(!braking.burning && braking.canDismount, "The engine stops on the ground and the rider may step out")
            braking.discard()
            gentle.discard()
            pilots.forEach(::leave)
        }
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 200)
    @JvmStatic
    fun balloonsLandAndOpen(helper: GameTestHelper) {
        floor(helper)
        val balloons = falling(helper, Travel.landingBalloons.get(), Vec3(8.5, 12.0, 8.5), 0.0)
        helper.succeedWhen {
            helper.assertTrue(balloons.onGround() && balloons.groundHits == LandingBalloons.BOUNCES,
                "Balloons land and finish bouncing, hits ${balloons.groundHits}")
            helper.assertTrue(balloons.canDismount, "Once down, the rider may step out")
            balloons.discard()
        }
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun landerTakesTheRocketsTier(helper: GameTestHelper) {
        val at = helper.absoluteVec(Vec3(8.5, 2.0, 8.5))
        val tier3 = requireNotNull(Vehicle.LANDER.create(helper.level, RocketCargo(emptyList(), 0, 3), at) as? Lander)
        val bare = requireNotNull(Vehicle.LANDER.create(helper.level, RocketCargo(emptyList(), 0), at) as? Lander)
        helper.assertTrue(tier3.tier == 3 && tier3.model == "lander_t3", "A tier 3 rocket lands in the tier 3 lander, got ${tier3.tier}")
        helper.assertTrue(bare.tier == 1, "Without a tier it is the tier 1 lander, got ${bare.tier}")
        helper.assertTrue(listOf(CelestialBodies.MOON, CelestialBodies.MARS).all { Arrivals.of(it).vehicle == Vehicle.LANDER },
            "The Moon and Mars receive travellers in the lander")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 200)
    @JvmStatic
    fun entryPodLandsWithoutLightingItsSpot(helper: GameTestHelper) {
        floor(helper)
        val pod = falling(helper, Travel.entryPod.get(), Vec3(8.5, 12.0, 8.5), 0.5)
        helper.succeedWhen {
            helper.assertTrue(pod.onGround() && pod.y == helper.absoluteVec(Vec3(0.0, 2.0, 0.0)).y, "The pod lands on the floor")
            helper.assertBlockNotPresent(BuiltInRegistries.BLOCK.get(Foundation.id("bright_air")), BlockPos(8, 4, 8))
            pod.discard()
        }
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 200)
    @JvmStatic
    fun venusEntryPodLands(helper: GameTestHelper) {
        floor(helper)
        val pod: EntryPod = falling(helper, Travel.venusEntryPod.get(), Vec3(8.5, 12.0, 8.5), 1.0)
        helper.succeedWhen {
            helper.assertTrue(pod.onGround() && pod.y == helper.absoluteVec(Vec3(0.0, 2.0, 0.0)).y, "The Venus pod lands on the floor")
            helper.assertTrue(pod.groundY != null, "It measured the ground below 242")
            pod.discard()
        }
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 200)
    @JvmStatic
    fun parachestLandsAsChest(helper: GameTestHelper) {
        floor(helper)
        val chest = requireNotNull(Travel.parachest.get().create(helper.level))
        chest.hold.load(cargo())
        chest.color = DyeColor.MAGENTA
        chest.moveTo(helper.absoluteVec(Vec3(8.5, 10.0, 8.5)))
        helper.level.addFreshEntity(chest)
        helper.succeedWhen {
            val pos = BlockPos(8, 2, 8)
            helper.assertTrue(chest.isRemoved, "The falling chest is gone once it lands")
            helper.assertBlockProperty(pos, ParachestBlock.COLOR, DyeColor.MAGENTA)
            val block = helper.getBlockEntity<ParachestBlockEntity>(pos)
            assertHandedBack(helper, block.hold, "The landed parachest")
        }
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun landerKeepsItsRiderInTheAir(helper: GameTestHelper) = withTraveller(helper) { player ->
        val lander: Lander = falling(helper, Travel.lander.get(), Vec3(8.5, 10.0, 8.5), 0.1)
        player.startRiding(lander, true)
        player.isShiftKeyDown = true
        player.stopRiding()
        helper.assertTrue(player.vehicle === lander, "Sneaking does not leave a lander in the air")
        lander.discard()
        helper.succeed()
    }
}
