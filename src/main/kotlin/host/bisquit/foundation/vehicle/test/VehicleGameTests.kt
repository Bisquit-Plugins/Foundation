package host.bisquit.foundation.vehicle.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.core.blocks.CoreMachines
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.vehicle.Buggy
import host.bisquit.foundation.vehicle.BuggyFuelingPad
import host.bisquit.foundation.vehicle.BuggyFuelingPadEntity
import host.bisquit.foundation.vehicle.GroundVehicle
import host.bisquit.foundation.vehicle.MarsRover
import host.bisquit.foundation.vehicle.VehicleFeature
import host.bisquit.foundation.vehicle.VehicleFuelDock
import host.bisquit.foundation.vehicle.VehicleInput
import host.bisquit.foundation.vehicle.VehicleItem
import host.bisquit.foundation.vehicle.VehicleKind
import host.bisquit.foundation.vehicle.VehicleMenu
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.nbt.CompoundTag
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.component.CustomData
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.level.BlockEvent
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate
import kotlin.math.abs

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object VehicleGameTests {
    private fun fuel(amount: Int) = FluidStack(SpaceFluids.FUEL.source.get(), amount)

    private fun pads(helper: GameTestHelper): BuggyFuelingPadEntity {
        for (x in 0..2) for (z in 0..2) helper.setBlock(BlockPos(x, 0, z), CoreMachines.BUGGY_FUELING_PAD.get())
        return requireNotNull(helper.level.getBlockEntity(helper.absolutePos(BlockPos(1, 0, 1))) as? BuggyFuelingPadEntity)
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun breakingAnyPadPartRemovesTheWholePad(helper: GameTestHelper) {
        for (brokenX in 0..2) for (brokenZ in 0..2) {
            val center = pads(helper)
            center.tick()
            helper.assertTrue(center.complete(), "Nine single pads must form a complete pad")
            for (x in 0..2) for (z in 0..2) {
                val state = helper.level.getBlockState(helper.absolutePos(BlockPos(x, 0, z)))
                helper.assertTrue(state.getValue(BuggyFuelingPad.PART) == BuggyFuelingPad.index(x - 1, z - 1),
                    "Merged pad must contain nine correctly positioned parts")
            }
            helper.setBlock(BlockPos(brokenX, 0, brokenZ), Blocks.AIR)
            helper.assertTrue(center.dockedVehicle == null, "Breaking a pad must release its vehicle")
            for (x in 0..2) for (z in 0..2) if (x != brokenX || z != brokenZ) {
                val state = helper.level.getBlockState(helper.absolutePos(BlockPos(x, 0, z)))
                helper.assertTrue(state.isAir, "Breaking any part must remove the other eight parts")
            }
        }
        helper.succeed()
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    @JvmStatic
    fun padsAssembleOnTheirServerTick(helper: GameTestHelper) {
        val center = pads(helper)
        helper.runAfterDelay(3) {
            helper.assertTrue(center.complete(), "Pad must assemble without a manual tick")
            helper.succeed()
        }
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun fuelledBuggyDrivesForwardUnderItsRider(helper: GameTestHelper) {
        for (x in 1..14) for (z in 1..14) helper.setBlock(BlockPos(x, 1, z), Blocks.STONE)
        val buggy = requireNotNull(VehicleFeature.buggy.get().create(helper.level))
        buggy.moveTo(helper.absoluteVec(Vec3(7.5, 2.0, 7.5)))
        buggy.fuelTank.fill(FluidStack(SpaceFluids.FUEL.source.get(), 500), FluidAction.EXECUTE)
        helper.level.addFreshEntity(buggy)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        player.startRiding(buggy, true)
        val start = buggy.position()
        helper.onEachTick { buggy.setInput(VehicleInput(forward = true)) }
        helper.succeedWhen {
            helper.assertTrue(buggy.position().subtract(start).horizontalDistance() > 2.0, "A fuelled buggy must move while its rider holds forward")
            player.stopRiding()
            buggy.discard()
        }
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun buggyVariantsAndRoverPlaceFromTheirItems(helper: GameTestHelper) {
        for (x in 0..3) for (y in 0..3) for (z in 0..3) helper.setBlock(BlockPos(x, y, z), Blocks.AIR)
        val support = helper.absolutePos(BlockPos(1, 0, 1))
        helper.setBlock(BlockPos(1, 0, 1), Blocks.STONE)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        val ids = listOf("buggy", "buggy_18_cargo", "buggy_36_cargo", "buggy_54_cargo", "mars_rover")
        for ((index, id) in ids.withIndex()) {
            player.setPos(support.x + 0.5, support.y + 1.0, support.z + 0.5)
            player.xRot = 90f
            val item = BuiltInRegistries.ITEM.get(Foundation.id(id)) as VehicleItem
            val stack = ItemStack(item)
            CustomData.update(DataComponents.CUSTOM_DATA, stack) { it.putInt("BuggyFuel", 321) }
            player.setItemInHand(InteractionHand.MAIN_HAND, stack)
            item.use(helper.level, player, InteractionHand.MAIN_HAND)
            val placed = helper.level.getEntitiesOfClass(GroundVehicle::class.java, AABB(support).inflate(2.0)) { it.isAlive }
            helper.assertTrue(placed.size == 1, "$id must place exactly one vehicle, found ${placed.size}")
            val entity = placed.single()
            helper.assertTrue(if (id == "mars_rover") entity is MarsRover else entity is Buggy, "$id must spawn the matching entity")
            helper.assertTrue(entity.cargo.containerSize == if (index < 4) index * 18 else 0, "$id must have its legacy inventory size")
            helper.assertTrue(entity.fuelAmount == 321 && stack.isEmpty, "Placement must restore fuel and consume the survival item")
            val menu = VehicleMenu(0, player.inventory, entity)
            helper.assertTrue(menu.slots.size == entity.cargo.containerSize + 36, "Menu must expose cargo and player inventory")
            helper.assertTrue(menu.fuelAmount == 321, "Menu must synchronize the fuel gauge")
            entity.discard()
        }
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun placementRefusesBlockedSpaceAndCreativeKeepsItem(helper: GameTestHelper) {
        val player = helper.makeMockPlayer(GameType.CREATIVE)
        player.abilities.instabuild = true
        for (x in 0..3) for (y in 0..3) for (z in 0..3) helper.setBlock(BlockPos(x, y, z), Blocks.AIR)
        helper.setBlock(BlockPos(1, 0, 1), Blocks.STONE)
        val support = helper.absolutePos(BlockPos(1, 0, 1))
        for (kind in VehicleKind.entries) {
            val item = BuiltInRegistries.ITEM.get(Foundation.id(kind.itemId(0))) as VehicleItem
            val stack = ItemStack(item)
            helper.setBlock(BlockPos(1, 1, 1), Blocks.STONE)
            helper.assertTrue(!item.place(helper.level, player, stack, support) && stack.count == 1, "Solid space must reject placement")
            helper.setBlock(BlockPos(1, 1, 1), Blocks.AIR)
            helper.assertTrue(item.place(helper.level, player, stack, support) && stack.count == 1, "Creative placement must retain its item")
            helper.level.getEntitiesOfClass(GroundVehicle::class.java, AABB(support).inflate(3.0)).forEach { it.discard() }
        }
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun padCapabilityFuelsOnlyParkedBuggiesAndInvalidatesOnSplit(helper: GameTestHelper) {
        val center = pads(helper)
        center.tick()
        val buggy = helper.spawn(VehicleFeature.buggy.get(), BlockPos(1, 1, 1))
        center.tick()
        helper.assertTrue(center.dockedVehicle === buggy, "Full pad must select the parked buggy")
        val edge = helper.absolutePos(BlockPos.ZERO)
        val handler = requireNotNull(helper.level.getCapability(Capabilities.FluidHandler.BLOCK, edge, Direction.NORTH))
        helper.assertTrue(handler.fill(fuel(1500), FluidAction.SIMULATE) == 1000 && buggy.fuelAmount == 0,
            "Simulation must respect tank capacity without filling")
        helper.assertTrue(handler.fill(FluidStack(SpaceFluids.OIL.source.get(), 1000), FluidAction.EXECUTE) == 0, "Pad must reject oil")
        helper.assertTrue(handler.fill(fuel(1500), FluidAction.EXECUTE) == 1000 && buggy.fuelAmount == 1000,
            "Fuel entering any pad part must fill the vehicle tank")
        handler.drain(1, FluidAction.EXECUTE)
        helper.setBlock(BlockPos(2, 0, 2), Blocks.AIR)
        helper.assertTrue(handler.fill(fuel(1), FluidAction.EXECUTE) == 0 && buggy.fuelAmount == 999,
            "A cached capability must stop filling after pad destruction")
        buggy.discard()
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun roverUsesTheAdvancedDockContractAndNotTheBuggyPad(helper: GameTestHelper) {
        val center = pads(helper)
        center.tick()
        val rover = helper.spawn(VehicleFeature.rover.get(), BlockPos(1, 1, 1))
        center.tick()
        helper.assertTrue(center.dockedVehicle == null && !center.accepts(rover), "Buggy pad must reject a Mars rover")
        val advancedDock = object : VehicleFuelDock {
            override val dockedVehicle = rover
            override fun accepts(vehicle: GroundVehicle) = vehicle is MarsRover
        }
        val tank = requireNotNull(advancedDock.fuelTank)
        helper.assertTrue(tank.fill(fuel(4000), FluidAction.SIMULATE) == 3000 && rover.fuelAmount == 0, "Rover must simulate its 3000 mB capacity")
        helper.assertTrue(tank.fill(FluidStack(SpaceFluids.OIL.source.get(), 1000), FluidAction.EXECUTE) == 0, "Rover must reject non-fuel fluids")
        helper.assertTrue(tank.fill(fuel(4000), FluidAction.EXECUTE) == 3000 && rover.fuelAmount == 3000, "Advanced dock contract must expose the rover tank")
        rover.discard()
        helper.assertTrue(advancedDock.fuelTank == null, "Dock must not retain a destroyed vehicle tank")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun forwardInputDrivesAndConsumesFuelButEmptyVehiclesStayStill(helper: GameTestHelper) {
        for (type in listOf(VehicleFeature.buggy.get(), VehicleFeature.rover.get())) {
            val vehicle = helper.spawn(type, BlockPos(1, 1, 1))
            val player = helper.makeMockPlayer(GameType.SURVIVAL)
            helper.assertTrue(player.startRiding(vehicle), "Player must mount the vehicle")
            vehicle.yRot = 45f
            val start = vehicle.position()
            vehicle.setInput(VehicleInput(forward = true))
            repeat(10) { vehicle.tick() }
            helper.assertTrue(abs(vehicle.x - start.x) < 0.000001 && abs(vehicle.z - start.z) < 0.000001, "An unfuelled vehicle cannot drive")
            vehicle.fuelTank.fill(fuel(100), FluidAction.EXECUTE)
            repeat(50) { vehicle.tick() }
            helper.assertTrue(abs(vehicle.x - start.x) > 0.2 && abs(vehicle.z - start.z) > 0.2, "A fuelled vehicle given forward input must move")
            helper.assertTrue(vehicle.fuelAmount < 100, "Driving must consume fuel using the legacy distance interval")
            vehicle.discard()
            player.stopRiding()
        }
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun prefueledRoverPlacesWithAFullTank(helper: GameTestHelper) {
        for (x in 0..3) for (y in 0..3) for (z in 0..3) helper.setBlock(BlockPos(x, y, z), Blocks.AIR)
        val support = helper.absolutePos(BlockPos(1, 0, 1))
        helper.setBlock(BlockPos(1, 0, 1), Blocks.STONE)
        val player = helper.makeMockPlayer(GameType.CREATIVE)
        player.setPos(support.x + 0.5, support.y + 1.0, support.z + 0.5)
        player.xRot = 90f
        val item = BuiltInRegistries.ITEM.get(Foundation.id("mars_rover_prefueled")) as VehicleItem
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack(item))
        item.use(helper.level, player, InteractionHand.MAIN_HAND)
        val rover = helper.level.getEntitiesOfClass(GroundVehicle::class.java, AABB(support).inflate(2.0)) { it.isAlive }.single()
        helper.assertTrue(rover is MarsRover && rover.fuelAmount == VehicleKind.MARS_ROVER.tankCapacity,
            "The creative rover must spawn as a rover with a full tank")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun savingAndBreakingKeepVariantFuelAndSeparateCargoDrops(helper: GameTestHelper) {
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        for (variant in 0..3) {
            val original = helper.spawn(VehicleFeature.buggy.get(), BlockPos(1, 1, 1))
            original.variant = variant
            original.fuelTank.fill(fuel(543), FluidAction.EXECUTE)
            if (variant != 0) original.cargo.setItem(variant * 18 - 1, ItemStack(Items.DIAMOND, 7))
            val saved = original.saveWithoutId(CompoundTag())
            original.discard()
            val buggy = helper.spawn(VehicleFeature.buggy.get(), BlockPos(1, 1, 1))
            buggy.load(saved)
            helper.assertTrue(buggy.variant == variant && buggy.cargo.containerSize == variant * 18 && buggy.fuelAmount == 543,
                "Reload must keep variant, cargo capacity and fuel")
            if (variant != 0) helper.assertTrue(buggy.cargo.getItem(variant * 18 - 1).count == 7 && buggy.cargo.getItem(0).isEmpty,
                "Reload must preserve cargo slot positions")
            val bounds = buggy.boundingBox.inflate(2.0)
            buggy.hurt(helper.level.damageSources().playerAttack(player), 1f)
            val drops = helper.level.getEntitiesOfClass(ItemEntity::class.java, bounds) { it.isAlive }
            val item = drops.single { it.item.item === BuiltInRegistries.ITEM.get(Foundation.id(VehicleKind.BUGGY.itemId(variant))) }.item
            helper.assertTrue(buggy.isRemoved && item.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt("BuggyFuel") == 543,
                "Broken buggy item must keep its cargo variant and fuel")
            helper.assertTrue(drops.filter { it.item.`is`(Items.DIAMOND) }.sumOf { it.item.count } == if (variant == 0) 0 else 7,
                "Cargo must drop separately, once")
            drops.forEach { it.discard() }
        }
        val rover = helper.spawn(VehicleFeature.rover.get(), BlockPos(1, 1, 1))
        rover.fuelTank.fill(fuel(2345), FluidAction.EXECUTE)
        val bounds = rover.boundingBox.inflate(2.0)
        rover.hurt(helper.level.damageSources().playerAttack(player), 1f)
        val roverItem = helper.level.getEntitiesOfClass(ItemEntity::class.java,
            bounds) { it.item.`is`(BuiltInRegistries.ITEM.get(Foundation.id("buggy"))) }.single().item
        helper.assertTrue(roverItem.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt("BuggyFuel") == 2345,
            "The legacy rover drops a buggy item carrying its remaining fuel")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun accelerationBrakingTurningStepsAndSeatsKeepTheirVehicleValues(helper: GameTestHelper) {
        for (type in listOf(VehicleFeature.buggy.get(), VehicleFeature.rover.get())) {
            val vehicle = helper.spawn(type, BlockPos(1, 1, 1))
            val player = helper.makeMockPlayer(GameType.SURVIVAL)
            player.startRiding(vehicle)
            vehicle.setInput(VehicleInput(forward = true))
            vehicle.tick()
            helper.assertTrue(abs(vehicle.speed - vehicle.kind.acceleration / 20.0 * 0.98) < 0.000001,
                "Forward input must apply this vehicle's legacy acceleration and drag")
            helper.assertTrue(vehicle.maxUpStep() == if (vehicle is MarsRover) 2f else 0f, "Only the rover uses the two-block step height")
            vehicle.setInput(VehicleInput(back = true, left = true))
            vehicle.tick()
            helper.assertTrue(vehicle.speed < 0 && abs(vehicle.yRot + 1.5f) < 0.000001,
                "Reverse input must brake through zero and left input must turn 1.5 degrees")
            vehicle.positionRider(player)
            val height = if (vehicle is MarsRover) 1.4 else 0.4
            helper.assertTrue(abs(player.y - vehicle.y - height) < 0.000001, "Rider must sit at this vehicle's own seat height")
            vehicle.discard()
            player.stopRiding()
        }
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun cactusAndMobAttacksDoNotDestroyVehicles(helper: GameTestHelper) {
        for (type in listOf(VehicleFeature.buggy.get(), VehicleFeature.rover.get())) {
            val vehicle = helper.spawn(type, BlockPos(1, 1, 1))
            val zombie = helper.spawn(EntityType.ZOMBIE, BlockPos(2, 1, 2))
            vehicle.hurt(helper.level.damageSources().cactus(), 100f)
            vehicle.hurt(helper.level.damageSources().mobAttack(zombie), 100f)
            helper.assertTrue(vehicle.isAlive && !vehicle.isPushable, "Vehicles must ignore cactus and mob attacks and cannot be pushed")
            vehicle.discard()
            zombie.discard()
        }
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun brakeStopsAMovingVehicle(helper: GameTestHelper) {
        for (x in 1..14) for (z in 1..14) helper.setBlock(BlockPos(x, 1, z), Blocks.STONE)
        val rover = requireNotNull(VehicleFeature.rover.get().create(helper.level))
        rover.moveTo(helper.absoluteVec(Vec3(7.5, 2.0, 7.5)))
        rover.fuelTank.fill(fuel(1000), FluidAction.EXECUTE)
        helper.level.addFreshEntity(rover)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        player.startRiding(rover, true)
        rover.setInput(VehicleInput(forward = true))
        repeat(20) { rover.tick() }
        helper.assertTrue(rover.speed > 0.1, "Holding forward must get the rover moving")
        rover.setInput(VehicleInput(brake = true))
        repeat(30) { rover.tick() }
        helper.assertTrue(rover.speed == 0.0, "Holding the brake must bring the rover to a stop, speed is ${rover.speed}")
        player.stopRiding()
        rover.discard()
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun roverRidersCannotBreakBlocksButBuggyRidersCan(helper: GameTestHelper) {
        for ((type, breaks) in listOf(VehicleFeature.rover.get() to false, VehicleFeature.buggy.get() to true)) {
            val pos = BlockPos(7, 1, 7)
            helper.setBlock(pos, Blocks.STONE)
            val vehicle = helper.spawn(type, BlockPos(2, 1, 2))
            val player = helper.makeMockPlayer(GameType.SURVIVAL)
            helper.assertTrue(player.startRiding(vehicle, true), "Player must mount the vehicle")
            val event = BlockEvent.BreakEvent(helper.level, helper.absolutePos(pos), helper.getBlockState(pos), player)
            helper.assertTrue(NeoForge.EVENT_BUS.post(event).isCanceled != breaks,
                "Riding a ${type.description.string} must ${if (breaks) "allow" else "block"} breaking blocks")
            player.stopRiding()
            player.discard()
            vehicle.discard()
        }
        helper.succeed()
    }
}
