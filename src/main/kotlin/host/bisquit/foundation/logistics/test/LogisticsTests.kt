package host.bisquit.foundation.logistics.test

import com.mojang.authlib.GameProfile
import io.netty.channel.embedded.EmbeddedChannel
import host.bisquit.foundation.Foundation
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
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.Connection
import net.minecraft.network.PacketSendListener
import net.minecraft.network.protocol.Packet
import net.minecraft.network.protocol.PacketFlow
import net.minecraft.server.level.ClientInformation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.network.CommonListenerCookie
import net.minecraft.server.network.ServerGamePacketListenerImpl
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.inventory.ClickType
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
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate
import java.util.UUID

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object LogisticsTests {
    private val SOURCE = BlockPos(3, 2, 3)
    private val TARGET = BlockPos(11, 2, 11)

    private fun item(id: String) = BuiltInRegistries.ITEM.get(Foundation.id(id))
    private fun block(id: String) = BuiltInRegistries.BLOCK.get(Foundation.id(id))

    @GameTest(template = "empty")
    @JvmStatic
    fun cargoLocksSurviveReloadAndDiscardContentsOnBreak(helper: GameTestHelper) {
        helper.setBlock(SOURCE, block("cargo_loader"))
        val loader = helper.getBlockEntity<CargoMachine>(SOURCE)
        loader.inventory[0] = ItemStack(item("battery"))
        loader.inventory[1] = ItemStack(Items.DIAMOND, 4)
        loader.locked = true
        val saved = loader.saveWithoutMetadata(helper.level.registryAccess())
        loader.locked = false
        loader.loadWithComponents(saved, helper.level.registryAccess())
        val player = helper.makeMockPlayer(GameType.CREATIVE)
        val menu = requireNotNull(loader.createMenu(0, player.inventory, player))
        helper.assertTrue(loader.locked && !menu.getSlot(1).mayPickup(player) && !menu.getSlot(1).mayPlace(ItemStack(Items.DIAMOND)),
            "Saved cargo locks must prevent taking and placing cargo")
        menu.clicked(1, 0, ClickType.CLONE, player)
        menu.quickMoveStack(player, 1)
        helper.assertTrue(menu.carried.isEmpty && loader.inventory[1].count == 4, "Locked cargo cannot be cloned or shift-clicked")
        helper.assertTrue(menu.getSlot(0).mayPickup(player), "The battery slot must stay accessible")
        helper.level.removeBlock(loader.blockPos, false)
        val drops = helper.level.getEntitiesOfClass(ItemEntity::class.java, AABB(loader.blockPos).inflate(1.0))
        helper.assertTrue(drops.none { it.item.`is`(Items.DIAMOND) } && drops.any { it.item.`is`(item("battery")) },
            "Breaking a locked loader must discard cargo and drop its battery")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun cargoAutomationAvoidsPowerSide(helper: GameTestHelper) {
        for ((index, id) in listOf("cargo_loader", "cargo_unloader").withIndex()) {
            val pos = SOURCE.east(index * 3)
            helper.setBlock(pos, block(id))
            val machine = helper.getBlockEntity<CargoMachine>(pos)
            val power = requireNotNull(machine.itemsFor(requireNotNull(machine.powerInputFace).of(machine.facing)))
            helper.assertTrue(power.slots == 0, "Cargo automation must expose no slots on the power input")
            val other = requireNotNull(machine.itemsFor(machine.facing))
            helper.assertTrue(other.slots == if (machine.unloading) 14 else 15, "Other faces must expose legacy cargo slots")
            if (!machine.unloading) helper.assertTrue(other.insertItem(1, ItemStack(Items.DIAMOND), false).isEmpty,
                "Cargo insertion must still work on other faces")
        }
        helper.succeed()
    }

    private fun pad(helper: GameTestHelper, center: BlockPos, kind: PadKind = PadKind.STANDARD): BlockPos {
        kind.area(center).forEach { helper.setBlock(it, kind.single) }
        return helper.absolutePos(center)
    }

    private fun place(helper: GameTestHelper, center: BlockPos, id: String = "cargo_rocket_18_slots"): RocketEntity {
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        val stack = ItemStack(item(id))
        player.setItemInHand(InteractionHand.MAIN_HAND, stack)
        stack.item.useOn(UseOnContext(player, InteractionHand.MAIN_HAND, BlockHitResult(Vec3.atCenterOf(center), Direction.UP, center, false)))
        return requireNotNull((helper.level.getBlockEntity(center) as LandingPadBlockEntity).dockedRocket)
    }

    private fun fuel(rocket: RocketEntity, amount: Int = 2000) =
        rocket.fuelTank.fill(FluidStack(SpaceFluids.FUEL.source.get(), amount), FluidAction.EXECUTE)

    private fun controller(helper: GameTestHelper, pos: BlockPos): LaunchController {
        helper.setBlock(pos, block("launch_controller"))
        return (helper.level.getBlockEntity(helper.absolutePos(pos)) as LaunchController).apply { energy.stored = energy.capacity }
    }

    private fun route(helper: GameTestHelper, condition: AutoLaunch = AutoLaunch.INSTANT, rocketItem: String = "cargo_rocket_18_slots"): Pair<RocketEntity,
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

    @GameTest(template = "empty")
    @JvmStatic
    fun cargoVariantsPlaceUncrewedRockets(helper: GameTestHelper) {
        val center = pad(helper, SOURCE)
        for (size in listOf(18, 36, 54)) {
            val rocket = place(helper, center, "cargo_rocket_${size}_slots")
            helper.assertTrue(rocket.cargo.containerSize == size && rocket.tier.fuelCapacity == 2000, "The item defines cargo size and tank capacity")
            val player = helper.makeMockPlayer(GameType.SURVIVAL)
            helper.assertTrue(!player.startRiding(rocket), "Cargo rockets cannot be mounted")
            helper.assertTrue(!player.startRiding(rocket, true), "Cargo rockets also refuse forced mounting")
            rocket.discard()
        }
        val creative = place(helper, center, "cargo_rocket_prefueled")
        helper.assertTrue(creative.fuel == 2000 && creative.cargo.containerSize == 0, "Legacy creative variant is fueled without cargo extensions")
        helper.succeed()
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    @JvmStatic
    fun loaderFillsRocketAndReportsFull(helper: GameTestHelper) {
        val center = pad(helper, SOURCE)
        val rocket = place(helper, center)
        for (slot in 0 until rocket.cargo.containerSize) rocket.cargo.setItem(slot, ItemStack(Items.IRON_INGOT, 64))
        rocket.cargo.setItem(0, ItemStack(Items.IRON_INGOT, 63))
        helper.setBlock(SOURCE.east(2), block("cargo_loader"))
        val loader = helper.level.getBlockEntity(helper.absolutePos(SOURCE.east(2))) as CargoMachine
        loader.energy.stored = loader.energy.capacity
        val input = requireNotNull(helper.level.getCapability(Capabilities.ItemHandler.BLOCK, loader.blockPos, Direction.NORTH))
        helper.assertTrue(input.insertItem(1, ItemStack(Items.IRON_INGOT, 2), false).isEmpty, "Pipes can fill the loader")
        helper.succeedWhen {
            helper.assertTrue(rocket.cargo.getItem(0).count == 64 && loader.inventory[1].count == 1, "Exactly the item that fits moves into the docked rocket")
            helper.assertTrue(loader.state == CargoState.TARGET_FULL, "Full cargo is reported")
        }
    }

    @GameTest(template = "empty", timeoutTicks = 200)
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
            val output = requireNotNull(helper.level.getCapability(Capabilities.ItemHandler.BLOCK, unloader.blockPos, Direction.NORTH))
            helper.assertTrue(output.extractItem(0, 64, true).count == 2, "Pipes can extract the unloaded items")
        }
    }

    @GameTest(template = "empty")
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
        val tag = ControllerDirectory.of(helper.level).save(CompoundTag(), helper.level.registryAccess())
        helper.assertTrue(tag.getCompound(frequency.toString()).getLong("Controller") == first.blockPos.asLong(), "Frequency ownership is persisted")
        second.setFrequency(frequency + 1)
        first.serverTick()
        helper.assertTrue(first.frequencyValid, "Retuning the duplicate releases its claim on the old frequency")
        helper.level.removeBlock(first.blockPos, false)
        helper.assertTrue(second.setFrequency(frequency), "Breaking the owner releases the frequency")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun controllerPushesDestination(helper: GameTestHelper) {
        val (rocket, controller) = route(helper)
        helper.assertTrue(rocket.destination?.pad == helper.absolutePos(TARGET) && rocket.destination?.dimension == helper.level.dimension(),
            "The docked rocket receives its destination address")
        val reloaded = requireNotNull(RocketItem.create(helper.level, rocket.item))
        reloaded.load(rocket.saveWithoutId(CompoundTag()))
        helper.assertTrue(reloaded.destination == rocket.destination, "A rocket's route survives an entity save and reload")
        controller.disabled = true
        controller.serverTick()
        helper.assertTrue(rocket.destination == null, "A disabled controller clears the docked rocket's route")
        helper.succeed()
    }

    @GameTest(template = "empty", timeoutTicks = 200, skyAccess = true)
    @JvmStatic
    fun instantLaunchRequiresMinimumFuel(helper: GameTestHelper) {
        val (rocket, controller) = route(helper)
        rocket.fuelTank.drain(2000, FluidAction.EXECUTE)
        fuel(rocket, 800)
        controller.schedulingEnabled = true
        helper.runAfterDelay(30) {
            helper.assertTrue(rocket.phase == RocketEntity.Phase.IDLE, "Forty percent fuel is insufficient for automatic launch")
            fuel(rocket, 1)
        }
        helper.succeedWhen {
            helper.assertTrue(rocket.phase == RocketEntity.Phase.IGNITED || rocket.launched, "An enabled instant controller ignites without a rider")
        }
    }

    @GameTest(template = "empty", timeoutTicks = 200, skyAccess = true)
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

    @GameTest(template = "empty", timeoutTicks = 1600, skyAccess = true)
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

    @GameTest(template = "empty")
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

    @GameTest(template = "empty")
    @JvmStatic
    fun prefueledCargoRocketKeepsRemainingFuel(helper: GameTestHelper) {
        val rocket = requireNotNull(RocketItem.create(helper.level, ItemStack(item("cargo_rocket_prefueled"))))
        rocket.fuelTank.drain(1200, FluidAction.EXECUTE)
        val copy = requireNotNull(RocketItem.create(helper.level, rocket.toItemStack()))
        helper.assertTrue(copy.fuel == 800, "Recreating a creative rocket must not refill its tank in flight")
        copy.fuelTank.drain(800, FluidAction.EXECUTE)
        helper.assertTrue(RocketItem.create(helper.level, copy.toItemStack())?.fuel == 0, "An empty tank stays empty")
        helper.succeed()
    }

    @GameTest(template = "empty", skyAccess = true)
    @JvmStatic
    fun missingCrewedDestinationFallsWithoutFuel(helper: GameTestHelper) {
        val (rocket, _) = route(helper, rocketItem = "tier_1_rocket_18_cargo")
        rocket.cargo.setItem(0, ItemStack(Items.EMERALD, 3))
        helper.level.removeBlock(helper.absolutePos(TARGET), false)
        NeoForge.EVENT_BUS.post(RocketLeftAtmosphereEvent(rocket))
        val falling = helper.level.getEntitiesOfClass(RocketEntity::class.java,
            AABB(helper.absolutePos(SOURCE)).expandTowards(0.0, 1200.0, 0.0)).singleOrNull()
        helper.assertTrue(rocket.isRemoved && falling?.phase == RocketEntity.Phase.LAUNCHED && falling.fuel == 0,
            "A crewed rocket with a missing pad falls back without fuel instead of opening the map")
        helper.assertTrue(falling?.cargo?.getItem(0)?.count == 3, "The falling rocket retains cargo")
        falling?.discard()
        helper.succeed()
    }

    @GameTest(template = "empty", skyAccess = true)
    @JvmStatic
    fun crewedControllerFlightRejectsNonCelestialDimensions(helper: GameTestHelper) {
        val (rocket, controller) = route(helper, rocketItem = "tier_1_rocket_18_cargo")
        val target = requireNotNull(helper.level.server.getLevel(Level.NETHER))
        val center = helper.absolutePos(TARGET).atY(120)
        val controllerPos = center.east(2)
        target.getChunkAt(center)
        target.getChunkAt(controllerPos)
        val original = (PadKind.STANDARD.area(center) + sequenceOf(controllerPos)).associateWith(target::getBlockState)
        val profile = GameProfile(UUID.randomUUID(), "cargo-pilot")
        val player = ServerPlayer(helper.level.server, helper.level, profile, ClientInformation.createDefault())
        val connection = Connection(PacketFlow.SERVERBOUND).also { EmbeddedChannel(it) }
        object : ServerGamePacketListenerImpl(helper.level.server, connection, player, CommonListenerCookie.createInitial(profile, false)) {
            override fun send(packet: Packet<*>, listener: PacketSendListener?) {}
        }
        player.moveTo(helper.absoluteVec(Vec3(3.5, 2.0, 3.5)))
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
            rocket.cargo.setItem(0, ItemStack(Items.DIAMOND, 7))
            val fuel = rocket.fuel
            player.startRiding(rocket, true)
            NeoForge.EVENT_BUS.post(RocketLeftAtmosphereEvent(rocket))
            helper.assertTrue(!rocket.isRemoved && player.level() === helper.level && player.vehicle === rocket,
                "A crewed rocket must refuse an interdimension controller route to the Nether")
            helper.assertTrue(rocket.fuel == fuel && rocket.cargo.getItem(0).count == 7,
                "Refusing a controlled destination preserves the departure cargo and fuel")
        } finally {
            arrival?.ejectPassengers()
            arrival?.discard()
            rocket.ejectPassengers()
            rocket.discard()
            player.serverLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED)
            original.forEach { (pos, state) -> target.setBlockAndUpdate(pos, state) }
        }
        helper.succeed()
    }
}
