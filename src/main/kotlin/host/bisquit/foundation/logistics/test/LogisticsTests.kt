package host.bisquit.foundation.logistics.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.test.AdminGameTests
import host.bisquit.foundation.machine.simulate
import host.bisquit.foundation.machine.transact
import host.bisquit.foundation.mob.test.loadTag
import host.bisquit.foundation.mob.test.savedTag
import net.minecraft.nbt.NbtOps
import net.neoforged.neoforge.transfer.fluid.FluidResource
import net.neoforged.neoforge.transfer.item.ItemResource
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.logistics.AutoLaunch
import host.bisquit.foundation.logistics.CargoMachine
import host.bisquit.foundation.logistics.CargoState
import host.bisquit.foundation.logistics.ControllerDirectory
import host.bisquit.foundation.logistics.LaunchController
import host.bisquit.foundation.rocket.LandingPadBlockEntity
import host.bisquit.foundation.rocket.PadKind
import host.bisquit.foundation.rocket.RocketDestination
import host.bisquit.foundation.rocket.RocketEntity
import host.bisquit.foundation.rocket.RocketItem
import host.bisquit.foundation.rocket.RocketLeftAtmosphereEvent
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import host.bisquit.foundation.core.test.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.inventory.ContainerInput
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.context.UseOnContext
import net.minecraft.world.level.GameType
import net.minecraft.world.level.Level
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.common.NeoForge

object LogisticsTests {
    private val SOURCE = BlockPos(3, 2, 3)
    private val TARGET = BlockPos(11, 2, 11)

    private fun item(id: String) = BuiltInRegistries.ITEM.getValue(Foundation.id(id))
    private fun block(id: String) = BuiltInRegistries.BLOCK.getValue(Foundation.id(id))

    @GameTest
    @JvmStatic
    fun cargoLocksSurviveReloadAndDiscardContentsOnBreak(helper: GameTestHelper) {
        helper.setBlock(SOURCE, block("cargo_loader"))
        val loader = helper.getBlockEntity(SOURCE, CargoMachine::class.java)
        loader.inventory[0] = ItemStack(item("battery"))
        loader.inventory[1] = ItemStack(Items.DIAMOND, 4)
        loader.locked = true
        val saved = loader.saveWithoutMetadata(helper.level.registryAccess())
        loader.locked = false
        loader.loadTag(saved, helper.level.registryAccess())
        val player = helper.makeMockPlayer(GameType.CREATIVE)
        val menu = requireNotNull(loader.createMenu(0, player.inventory, player))
        helper.assertTrue(loader.locked && !menu.getSlot(1).mayPickup(player) && !menu.getSlot(1).mayPlace(ItemStack(Items.DIAMOND)),
            "Saved cargo locks must prevent taking and placing cargo")
        menu.clicked(1, 0, ContainerInput.CLONE, player)
        menu.quickMoveStack(player, 1)
        helper.assertTrue(menu.carried.isEmpty && loader.inventory[1].count == 4, "Locked cargo cannot be cloned or shift-clicked")
        helper.assertTrue(menu.getSlot(0).mayPickup(player), "The battery slot must stay accessible")
        helper.level.removeBlock(loader.blockPos, false)
        val drops = helper.level.getEntitiesOfClass(ItemEntity::class.java, AABB(loader.blockPos).inflate(1.0))
        helper.assertTrue(drops.none { it.item.`is`(Items.DIAMOND) } && drops.any { it.item.`is`(item("battery")) },
            "Breaking a locked loader must discard cargo and drop its battery")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun cargoAutomationAvoidsPowerSide(helper: GameTestHelper) {
        for ((index, id) in listOf("cargo_loader", "cargo_unloader").withIndex()) {
            val pos = SOURCE.east(index * 3)
            helper.setBlock(pos, block(id))
            val machine = helper.getBlockEntity(pos, CargoMachine::class.java)
            val power = requireNotNull(machine.itemsFor(requireNotNull(machine.powerInputFace).of(machine.facing)))
            helper.assertTrue(power.size() == 0, "Cargo automation must expose no slots on the power input")
            val other = requireNotNull(machine.itemsFor(machine.facing))
            helper.assertTrue(other.size() == if (machine.unloading) 14 else 15, "Other faces must expose legacy cargo slots")
            if (!machine.unloading) helper.assertTrue(transact { other.insert(1, ItemResource.of(ItemStack(Items.DIAMOND)), 1, it) } == 1,
                "Cargo insertion must still work on other faces")
        }
        helper.succeed()
    }

    private fun pad(helper: GameTestHelper, center: BlockPos, kind: PadKind = PadKind.STANDARD): BlockPos {
        kind.area(center).forEach { helper.setBlock(it, kind.single) }
        return helper.absolutePos(center)
    }

    private fun place(helper: GameTestHelper, center: BlockPos, id: String = "tier_1_cargo_rocket"): RocketEntity {
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        val stack = ItemStack(item(id))
        player.setItemInHand(InteractionHand.MAIN_HAND, stack)
        stack.item.useOn(UseOnContext(player, InteractionHand.MAIN_HAND, BlockHitResult(Vec3.atCenterOf(center), Direction.UP, center, false)))
        return requireNotNull((helper.level.getBlockEntity(center) as LandingPadBlockEntity).dockedRocket)
    }

    private val FUEL get() = FluidResource.of(SpaceFluids.FUEL.source.get())

    private fun fuel(rocket: RocketEntity, amount: Int = 2000) = transact { rocket.fuelTank.insert(FUEL, amount, it) }

    private fun controller(helper: GameTestHelper, pos: BlockPos): LaunchController {
        helper.setBlock(pos, block("launch_controller"))
        return (helper.level.getBlockEntity(helper.absolutePos(pos)) as LaunchController).apply { energy.stored = energy.capacity }
    }

    private fun route(helper: GameTestHelper, condition: AutoLaunch = AutoLaunch.INSTANT, rocketItem: String = "tier_1_cargo_rocket"): Pair<RocketEntity,
        LaunchController> {
        val source = pad(helper, SOURCE)
        pad(helper, TARGET)
        val first = controller(helper, SOURCE.east(2))
        val second = controller(helper, TARGET.east(2))
        val frequency = source.hashCode() and Int.MAX_VALUE
        helper.assertTrue(first.setFrequency(frequency) && second.setFrequency(frequency + 1), "Both frequencies can be registered")
        first.destinationFrequency = frequency + 1
        first.launchSelection = condition.ordinal
        val rocket = place(helper, source, rocketItem)
        fuel(rocket)
        first.serverTick()
        return rocket to first
    }

    @GameTest
    @JvmStatic
    fun cargoVariantsPlaceUncrewedRockets(helper: GameTestHelper) {
        val center = pad(helper, SOURCE)
        for (tier in 1..4) {
            val rocket = place(helper, center, "tier_${tier}_cargo_rocket")
            helper.assertTrue(rocket.cargo.containerSize == 54 && rocket.tier.tier == tier, "The item defines cargo size and tier")
            val player = helper.makeMockPlayer(GameType.SURVIVAL)
            helper.assertTrue(!player.startRiding(rocket), "Cargo rockets cannot be mounted")
            helper.assertTrue(!player.startRiding(rocket, true, true), "Cargo rockets also refuse forced mounting")
            rocket.discard()
        }
        helper.succeed()
    }

    @GameTest(timeoutTicks = 200)
    @JvmStatic
    fun loaderFillsRocketAndReportsFull(helper: GameTestHelper) {
        val center = pad(helper, SOURCE)
        val rocket = place(helper, center)
        for (slot in 0 until rocket.cargo.containerSize) rocket.cargo.setItem(slot, ItemStack(Items.IRON_INGOT, 64))
        rocket.cargo.setItem(0, ItemStack(Items.IRON_INGOT, 63))
        helper.setBlock(SOURCE.east(2), block("cargo_loader"))
        val loader = helper.level.getBlockEntity(helper.absolutePos(SOURCE.east(2))) as CargoMachine
        loader.energy.stored = loader.energy.capacity
        val input = requireNotNull(helper.level.getCapability(Capabilities.Item.BLOCK, loader.blockPos, Direction.NORTH))
        helper.assertTrue(transact { input.insert(1, ItemResource.of(Items.IRON_INGOT), 2, it) } == 2, "Pipes can fill the loader")
        helper.succeedWhen {
            helper.assertTrue(rocket.cargo.getItem(0).count == 64 && loader.inventory[1].count == 1, "Exactly the item that fits moves into the docked rocket")
            helper.assertTrue(loader.state == CargoState.TARGET_FULL, "Full cargo is reported")
        }
    }

    @GameTest(timeoutTicks = 200)
    @JvmStatic
    fun unloaderEmptiesRocket(helper: GameTestHelper) {
        val center = pad(helper, SOURCE)
        val rocket = place(helper, center)
        rocket.cargo.setItem(0, ItemStack(Items.DIAMOND, 2))
        helper.setBlock(SOURCE.east(2), block("cargo_unloader"))
        val unloader = helper.level.getBlockEntity(helper.absolutePos(SOURCE.east(2))) as CargoMachine
        unloader.energy.stored = unloader.energy.capacity
        helper.succeedWhen {
            helper.assertTrue(rocket.cargo.isEmpty && unloader.state == CargoState.TARGET_EMPTY, "The unloader empties cargo and reports it")
            val output = requireNotNull(helper.level.getCapability(Capabilities.Item.BLOCK, unloader.blockPos, Direction.NORTH))
            helper.assertTrue(simulate { output.extract(0, output.getResource(0), 64, it) } == 2, "Pipes can extract the unloaded items")
        }
    }

    @GameTest
    @JvmStatic
    fun frequenciesAreUniqueAndSaved(helper: GameTestHelper) {
        val first = controller(helper, BlockPos(2, 2, 2))
        val second = controller(helper, BlockPos(8, 2, 8))
        val frequency = first.blockPos.hashCode() and Int.MAX_VALUE
        helper.assertTrue(first.setFrequency(frequency), "The first controller owns its frequency")
        helper.assertTrue(!second.setFrequency(frequency), "A second controller cannot own the same frequency")
        first.serverTick()
        helper.assertTrue(!first.frequencyValid, "A duplicate frequency also invalidates the original controller")
        helper.assertTrue(ControllerDirectory.of(helper.level).address(frequency)?.controller == first.blockPos,
            "A conflicting claim cannot overwrite the address")
        val saved = ControllerDirectory.CODEC.encodeStart(NbtOps.INSTANCE, ControllerDirectory.of(helper.level))
            .flatMap { ControllerDirectory.CODEC.parse(NbtOps.INSTANCE, it) }.getOrThrow()
        helper.assertTrue(saved.address(frequency)?.controller == first.blockPos, "Frequency ownership is persisted")
        second.setFrequency(frequency + 1)
        first.serverTick()
        helper.assertTrue(first.frequencyValid, "Retuning the duplicate releases its claim on the old frequency")
        helper.level.removeBlock(first.blockPos, false)
        helper.assertTrue(second.setFrequency(frequency), "Breaking the owner releases the frequency")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun controllerPushesDestination(helper: GameTestHelper) {
        val (rocket, controller) = route(helper)
        helper.assertTrue(rocket.destination?.pad == helper.absolutePos(TARGET) && rocket.destination?.dimension == helper.level.dimension(),
            "The docked rocket receives its destination address")
        val reloaded = requireNotNull(RocketItem.create(helper.level, rocket.item))
        reloaded.loadTag(rocket.savedTag())
        helper.assertTrue(reloaded.destination == rocket.destination, "A rocket's route survives an entity save and reload")
        controller.disabled = true
        controller.serverTick()
        helper.assertTrue(rocket.destination == null, "A disabled controller clears the docked rocket's route")
        helper.succeed()
    }

    @GameTest(timeoutTicks = 200, skyAccess = true)
    @JvmStatic
    fun instantLaunchRequiresMinimumFuel(helper: GameTestHelper) {
        val (rocket, controller) = route(helper)
        transact { rocket.fuelTank.extract(FUEL, rocket.fuel, it) }
        fuel(rocket, rocket.tier.fuelCapacity * 2 / 5)
        controller.schedulingEnabled = true
        helper.runAfterDelay(30) {
            helper.assertTrue(rocket.phase == RocketEntity.Phase.IDLE, "Forty percent fuel is insufficient for automatic launch")
            fuel(rocket, 1)
        }
        helper.succeedWhen {
            helper.assertTrue(rocket.phase == RocketEntity.Phase.IGNITED || rocket.launched, "An enabled instant controller ignites without a pilot")
        }
    }

    @GameTest(timeoutTicks = 200, skyAccess = true)
    @JvmStatic
    fun cargoFullLaunchWaitsForCargo(helper: GameTestHelper) {
        val (rocket, controller) = route(helper, AutoLaunch.CARGO_IS_FULL)
        controller.schedulingEnabled = true
        helper.runAfterDelay(30) {
            helper.assertTrue(rocket.phase == RocketEntity.Phase.IDLE, "Empty cargo must not trigger the full condition")
            for (slot in 0 until rocket.cargo.containerSize) rocket.cargo.setItem(slot, ItemStack(Items.IRON_INGOT, 64))
        }
        helper.succeedWhen {
            helper.assertTrue(rocket.phase == RocketEntity.Phase.IGNITED || rocket.launched, "Full cargo triggers the countdown")
        }
    }

    @GameTest(timeoutTicks = 1600, skyAccess = true)
    @JvmStatic
    fun automatedFlightLandsWithFuelAndCargo(helper: GameTestHelper) {
        val (rocket, _) = route(helper)
        rocket.cargo.setItem(7, ItemStack(Items.EMERALD, 23))
        rocket.testExitHeight = rocket.blockY + 2
        rocket.launchNow()
        val target = helper.absolutePos(TARGET)
        helper.succeedWhen {
            val arrived = (helper.level.getBlockEntity(target) as LandingPadBlockEntity).dockedRocket
            helper.assertTrue(rocket.isRemoved && arrived != null, "A rocket that exits returns docked at its destination")
            val landed = requireNotNull(arrived)
            helper.assertTrue(landed.phase == RocketEntity.Phase.IDLE && landed.fuel in 1..1999, "Landing keeps the remaining fuel after flight consumption")
            helper.assertTrue(landed.cargo.getItem(7).`is`(Items.EMERALD) && landed.cargo.getItem(7).count == 23, "All cargo survives the flight")
            helper.assertTrue((helper.level.getBlockEntity(helper.absolutePos(SOURCE)) as? LandingPadBlockEntity) != null,
                "The controller retains the launch pad")
        }
    }

    @GameTest
    @JvmStatic
    fun missingDestinationDestroysRocket(helper: GameTestHelper) {
        val (rocket, _) = route(helper)
        helper.level.removeBlock(helper.absolutePos(TARGET), false)
        NeoForge.EVENT_BUS.post(RocketLeftAtmosphereEvent(rocket))
        helper.assertTrue(rocket.isRemoved, "A missing destination at atmosphere exit destroys the rocket as in 1.12")
        helper.assertTrue(helper.level.getEntitiesOfClass(RocketEntity::class.java, AABB(helper.absolutePos(TARGET)).inflate(1.0)).isEmpty(),
            "No replacement appears at the missing pad")
        helper.succeed()
    }

    @GameTest(skyAccess = true)
    @JvmStatic
    fun missingCrewedDestinationFallsWithoutFuel(helper: GameTestHelper) {
        val (rocket, _) = route(helper, rocketItem = "tier_1_rocket")
        helper.level.removeBlock(helper.absolutePos(TARGET), false)
        NeoForge.EVENT_BUS.post(RocketLeftAtmosphereEvent(rocket))
        val falling = helper.level.getEntitiesOfClass(RocketEntity::class.java,
            AABB(helper.absolutePos(SOURCE)).expandTowards(0.0, 1200.0, 0.0)).singleOrNull()
        helper.assertTrue(rocket.isRemoved && falling?.phase == RocketEntity.Phase.LAUNCHED && falling.fuel == 0,
            "A crewed rocket with a missing pad falls back without fuel instead of opening the map")
        falling?.discard()
        helper.succeed()
    }

    @GameTest(skyAccess = true)
    @JvmStatic
    fun crewedControllerFlightRejectsNonCelestialDimensions(helper: GameTestHelper) {
        val (rocket, controller) = route(helper, rocketItem = "tier_1_rocket")
        val target = requireNotNull(helper.level.server.getLevel(Level.NETHER))
        val center = helper.absolutePos(TARGET).atY(120)
        val controllerPos = center.east(2)
        target.getChunkAt(center)
        target.getChunkAt(controllerPos)
        val original = (PadKind.STANDARD.area(center) + sequenceOf(controllerPos)).associateWith(target::getBlockState)
        val player = AdminGameTests.mockPlayer(helper)
        player.snapTo(helper.absoluteVec(Vec3(3.5, 2.0, 3.5)))
        helper.level.addNewPlayer(player)
        var arrival: RocketEntity? = null
        try {
            PadKind.STANDARD.area(center).forEach { target.setBlockAndUpdate(it, PadKind.STANDARD.single.defaultBlockState()) }
            target.setBlockAndUpdate(controllerPos, block("launch_controller").defaultBlockState())
            val receiver = target.getBlockEntity(controllerPos) as LaunchController
            val frequency = controller.frequency + 2
            helper.assertTrue(receiver.setFrequency(frequency), "The destination controller registers in its own level")
            controller.destinationFrequency = frequency
            controller.serverTick()
            helper.assertTrue(rocket.destination == RocketDestination(frequency, target.dimension(), center),
                "The directory resolves another dimension without a chunk scan")
            val fuel = rocket.fuel
            player.startRiding(rocket, true, true)
            NeoForge.EVENT_BUS.post(RocketLeftAtmosphereEvent(rocket))
            helper.assertTrue(!rocket.isRemoved && player.level() === helper.level && player.vehicle === rocket,
                "A crewed rocket must refuse an interdimension controller route to the Nether")
            helper.assertTrue(rocket.fuel == fuel, "Refusing a controlled destination preserves the departure fuel")
        } finally {
            arrival?.ejectPassengers()
            arrival?.discard()
            rocket.ejectPassengers()
            rocket.discard()
            player.level().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED)
            original.forEach { (pos, state) -> target.setBlockAndUpdate(pos, state) }
        }
        helper.succeed()
    }
}
