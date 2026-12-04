package host.bisquit.foundation.rocket.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.test.AdminGameTests
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.machine.test.MachineGameTests
import host.bisquit.foundation.rocket.LandingPadBlockEntity
import host.bisquit.foundation.rocket.PadKind
import host.bisquit.foundation.rocket.RocketDestination
import host.bisquit.foundation.rocket.RocketEngine
import host.bisquit.foundation.rocket.RocketEntity
import host.bisquit.foundation.rocket.RocketFeature
import host.bisquit.foundation.rocket.RocketItem
import host.bisquit.foundation.rocket.RocketLeftAtmosphereEvent
import host.bisquit.foundation.rocket.SteerRocketPayload
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.nbt.CompoundTag
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.context.UseOnContext
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate
import java.util.function.Consumer
import kotlin.math.abs

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object RocketGameTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun steeringRejectsNonFiniteAndNonPilotInput(helper: GameTestHelper) {
        val player = AdminGameTests.mockPlayer(helper)
        val rocket = requireNotNull(RocketFeature.rocket.get().create(helper.level))
        rocket.load(ItemStack(item("rocket_tier_1")))
        rocket.moveTo(helper.absoluteVec(Vec3(8.5, 2.0, 8.5)))
        helper.level.addFreshEntity(rocket)
        player.startRiding(rocket, true)
        val before = rocket.yRot to rocket.xRot
        for ((yaw, pitch) in listOf(Float.NaN to 0f, Float.POSITIVE_INFINITY to 0f, 0f to Float.NEGATIVE_INFINITY, 0f to 91f)) {
            MachineGameTests.deliverPacket(player, SteerRocketPayload(yaw, pitch))
            helper.assertTrue((rocket.yRot to rocket.xRot) == before, "Invalid steering must preserve rotation")
        }
        player.stopRiding()
        MachineGameTests.deliverPacket(player, SteerRocketPayload(30f, 10f))
        helper.assertTrue((rocket.yRot to rocket.xRot) == before, "A non-pilot must not steer")
        player.startRiding(rocket, true)
        MachineGameTests.deliverPacket(player, SteerRocketPayload(30f, 10f))
        helper.assertTrue(rocket.yRot == 30f && rocket.xRot == 10f, "Valid pilot steering must still work")
        player.stopRiding()
        rocket.discard()
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun cargoLaunchValidatesFuelAndRouteBeforeCountdown(helper: GameTestHelper) {
        val rocket = requireNotNull(RocketItem.create(helper.level, ItemStack(item("tier_1_cargo_rocket"))))
        rocket.requestCargoLaunch()
        helper.assertTrue(rocket.cargoLaunchStatus == 1, "An empty tank must report insufficient fuel")
        fuel(rocket, 1)
        rocket.requestCargoLaunch()
        helper.assertTrue(rocket.cargoLaunchStatus == 2, "A cargo rocket needs a controller destination")
        rocket.configureAutomation(RocketDestination(1, helper.level.dimension(), helper.absolutePos(BlockPos(3, 2, 3))), null, null, false)
        rocket.requestCargoLaunch()
        helper.assertTrue(rocket.cargoLaunchStatus == 3 && rocket.phase == RocketEntity.Phase.IDLE, "A valid manual launch waits before ignition")
        repeat(40) { rocket.tick() }
        helper.assertTrue(rocket.phase == RocketEntity.Phase.IGNITED, "Manual cargo launch starts the engine after its status delay")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun destinationSurvivesSaveAndStaysAbsentWhenUnset(helper: GameTestHelper) {
        fun reloaded(rocket: RocketEntity) = requireNotNull(RocketFeature.rocket.get().create(helper.level)).apply {
            load(CompoundTag().also(rocket::saveWithoutId))
        }
        val rocket = requireNotNull(RocketItem.create(helper.level, ItemStack(item("tier_1_cargo_rocket"))))
        helper.assertTrue(reloaded(rocket).destination == null, "A rocket saved without a destination must reload without one")
        val target = RocketDestination(7, helper.level.dimension(), helper.absolutePos(BlockPos(3, 2, 3)))
        rocket.configureAutomation(target, null, null, false)
        helper.assertTrue(reloaded(rocket).destination == target, "A saved destination must reload unchanged")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun cargoOnlyTwinsKeepTheirTierButTakeNoCrew(helper: GameTestHelper) {
        val player = AdminGameTests.mockPlayer(helper)
        for (tier in 1..6) {
            val rocket = requireNotNull(RocketItem.create(helper.level, ItemStack(item("tier_${tier}_cargo_rocket"))))
            rocket.moveTo(helper.absoluteVec(Vec3(8.5, 2.0, 8.5)))
            helper.level.addFreshEntity(rocket)
            helper.assertTrue(rocket.tier.tier == tier && rocket.unmanned, "Tier $tier cargo rocket keeps its tier and flies uncrewed")
            helper.assertTrue(rocket.cargo.containerSize == 54, "Tier $tier cargo rocket holds 54 stacks")
            helper.assertFalse(player.startRiding(rocket), "Tier $tier cargo rocket refuses a pilot")
            rocket.requestCargoLaunch()
            helper.assertTrue(rocket.cargoLaunchStatus == 1, "Tier $tier cargo rocket takes the launch button")
            rocket.discard()
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun tierSixSublightAppliesBothLegacySpeedMultipliers(helper: GameTestHelper) {
        fun rocket(engine: RocketEngine): RocketEntity {
            val rocket = requireNotNull(RocketFeature.rocket.get().create(helper.level))
            rocket.load(ItemStack(item("rocket_tier_6")).apply { set(RocketFeature.engine, engine) })
            fuel(rocket, 1000)
            val tag = CompoundTag()
            rocket.saveWithoutId(tag)
            tag.putInt("TimeSinceLaunch", 1000)
            rocket.load(tag)
            return rocket
        }
        val fuel = rocket(RocketEngine.FUEL_ENGINE).flightMotion().y
        val sublight = rocket(RocketEngine.SUBLIGHT_ENGINE).flightMotion().y
        helper.assertTrue(abs(sublight / fuel - 25.0) < 0.00001, "Tier 6 sublight top speed must be 25 times fuel speed: $sublight / $fuel")
        helper.assertTrue(abs(rocket(RocketEngine.ION_ENGINE).flightMotion().y - fuel) < 0.00001, "Tier 6 only multiplies sublight speed")
        helper.succeed()
    }

    private const val EMPTY = "empty"

    private fun item(id: String) = BuiltInRegistries.ITEM.get(Foundation.id(id))

    /** Lays a square of single pads of [kind] centered on [center] (relative), which merges as the last one lands. */
    private fun pad(helper: GameTestHelper, kind: PadKind, center: BlockPos): BlockPos {
        kind.area(center).forEach { helper.setBlock(it, kind.single) }
        return helper.absolutePos(center)
    }

    private fun place(helper: GameTestHelper, stack: ItemStack, on: BlockPos): RocketEntity? {
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        player.setItemInHand(InteractionHand.MAIN_HAND, stack)
        val hit = BlockHitResult(Vec3.atCenterOf(on), Direction.UP, on, false)
        stack.item.useOn(UseOnContext(player, InteractionHand.MAIN_HAND, hit))
        return helper.level.getEntitiesOfClass(RocketEntity::class.java, AABB(on).inflate(3.0)).firstOrNull()
    }

    private fun fuel(rocket: RocketEntity, amount: Int) =
        rocket.fuelTank.fill(FluidStack(SpaceFluids.FUEL.source.get(), amount), IFluidHandler.FluidAction.EXECUTE)

    @GameTest(template = EMPTY)
    @JvmStatic
    fun padsMergeAndSplit(helper: GameTestHelper) {
        val center = pad(helper, PadKind.STANDARD, BlockPos(1, 2, 1))
        helper.assertTrue(helper.level.getBlockState(center).`is`(PadKind.STANDARD.full), "Nine pads must merge into a full pad")
        helper.assertTrue(PadKind.STANDARD.area(center).filter { it != center }.all { PadKind.STANDARD.isPart(helper.level.getBlockState(it)) },
            "The rest become pad parts")
        val advanced = pad(helper, PadKind.ADVANCED, BlockPos(2, 6, 2))
        helper.assertTrue(helper.level.getBlockState(advanced).`is`(PadKind.ADVANCED.full), "25 advanced pads must merge")
        helper.level.destroyBlock(center.offset(1, 0, 1), true)
        helper.succeedWhen {
            PadKind.STANDARD.area(center).forEach { helper.assertTrue(helper.level.getBlockState(it).isAir, "Breaking a part must break the whole pad") }
            val pads = helper.level.getEntitiesOfClass(ItemEntity::class.java,
                AABB(center).inflate(3.0)).filter { it.item.`is`(PadKind.STANDARD.single.asItem()) }
            helper.assertTrue(pads.sumOf { it.item.count } == 9, "A broken pad gives back its nine pads")
        }
    }

    @GameTest(template = EMPTY)
    @JvmStatic
    fun rocketsNeedTheirPad(helper: GameTestHelper) {
        val standard = pad(helper, PadKind.STANDARD, BlockPos(1, 2, 1))
        val advanced = pad(helper, PadKind.ADVANCED, BlockPos(2, 12, 2))
        helper.assertTrue(place(helper, ItemStack(item("rocket_tier_5")), standard) == null, "Tier 5 must not fit a standard pad")
        helper.assertTrue(place(helper, ItemStack(item("tier_1_rocket")), advanced) == null, "Tier 1 must not fit an advanced pad")
        helper.setBlock(BlockPos(4, 2, 0), Blocks.STONE)
        helper.assertTrue(place(helper, ItemStack(item("tier_1_rocket")), helper.absolutePos(BlockPos(4, 2, 0))) == null, "No rocket off a pad")
        val rocket = place(helper, ItemStack(item("tier_1_rocket")), standard.offset(1, 0, 0))
        helper.assertTrue(rocket != null && rocket.tier.tier == 1, "Tier 1 places on a standard pad, also from a part")
        place(helper, ItemStack(item("tier_2_rocket")), standard)
        helper.assertTrue(helper.level.getEntitiesOfClass(RocketEntity::class.java, AABB(standard).inflate(3.0)).size == 1, "A pad holds one rocket")
        helper.assertTrue(place(helper, ItemStack(item("rocket_tier_6")), advanced)?.tier?.tier == 6, "Tier 6 places on an advanced pad")
        helper.succeed()
    }

    @GameTest(template = EMPTY)
    @JvmStatic
    fun padFuelsDockedRocket(helper: GameTestHelper) {
        val center = pad(helper, PadKind.STANDARD, BlockPos(1, 2, 1))
        val rocket = requireNotNull(place(helper, ItemStack(item("tier_1_rocket")), center))
        helper.assertTrue((helper.level.getBlockEntity(center) as LandingPadBlockEntity).dockedRocket == rocket, "The pad knows its rocket")
        val tank = requireNotNull(helper.level.getCapability(Capabilities.FluidHandler.BLOCK, center.offset(-1, 0, 0),
            Direction.WEST)) { "Pad parts expose the fuel tank" }
        val filled = tank.fill(FluidStack(SpaceFluids.FUEL_GC.source.get(), 1500), IFluidHandler.FluidAction.EXECUTE)
        helper.assertTrue(filled == 1000 && rocket.fuel == 1000, "Fuel through the pad fills the tank to its 1000 mB")
        helper.assertTrue(tank.fill(FluidStack(SpaceFluids.OIL.source.get(), 10), IFluidHandler.FluidAction.EXECUTE) == 0, "Only fuel goes in")
        helper.succeed()
    }

    @GameTest(template = EMPTY)
    @JvmStatic
    fun noFuelNoLaunch(helper: GameTestHelper) {
        val center = pad(helper, PadKind.STANDARD, BlockPos(1, 2, 1))
        val rocket = requireNotNull(place(helper, ItemStack(item("tier_1_rocket")), center))
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        repeat(3) { rocket.ignite(player) }
        helper.runAfterDelay(20) {
            helper.assertTrue(rocket.phase == RocketEntity.Phase.IDLE, "An empty rocket must not ignite")
            helper.succeed()
        }
    }

    @GameTest(template = EMPTY, timeoutTicks = 700, skyAccess = true)
    @JvmStatic
    fun countdownLaunchAndClimb(helper: GameTestHelper) {
        val center = pad(helper, PadKind.STANDARD, BlockPos(1, 2, 1))
        val rocket = requireNotNull(place(helper, ItemStack(item("tier_1_rocket")), center))
        fuel(rocket, 1000)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        helper.assertTrue(!rocket.ignite(player) && rocket.ignite(player), "Without a parachute the second press ignites")
        val start = rocket.y
        helper.runAfterDelay(RocketEntity.COUNTDOWN_TICKS - 20L) {
            helper.assertTrue(rocket.phase == RocketEntity.Phase.IGNITED && rocket.y == start, "Still counting down on the pad")
        }
        helper.runAfterDelay(RocketEntity.COUNTDOWN_TICKS + 150L) {
            helper.assertTrue(rocket.launched && rocket.y > start + 20, "Launched and climbing")
            helper.assertTrue(rocket.fuel < 1000, "Flight burns fuel")
            helper.assertTrue(helper.level.getBlockState(center).isAir && rocket.launchPad.count == 9, "The rocket takes its pad along")
            rocket.discard()
            helper.succeed()
        }
    }

    @GameTest(template = EMPTY, timeoutTicks = 200)
    @JvmStatic
    fun exitEventAtExitHeight(helper: GameTestHelper) {
        val rocket = requireNotNull(RocketItem.create(helper.level, ItemStack(item("tier_3_rocket"))))
        val exit = 1200.0
        rocket.moveTo(helper.absoluteVec(Vec3(0.5, 0.0, 0.5)).with(Direction.Axis.Y, exit - 2))
        helper.level.addFreshEntity(rocket)
        fuel(rocket, 1500)
        rocket.launchNow()
        var fired: RocketLeftAtmosphereEvent? = null
        val listener = Consumer<RocketLeftAtmosphereEvent> { if (it.rocket == rocket) fired = it }
        NeoForge.EVENT_BUS.addListener(listener)
        helper.succeedWhen {
            val event = fired
            helper.assertTrue(event != null && event.tier == 3, "Exit event with the rocket's tier")
            helper.assertTrue(rocket.y > exit && rocket.phase == RocketEntity.Phase.EXITED && rocket.deltaMovement == Vec3.ZERO, "Held above the exit height")
            NeoForge.EVENT_BUS.unregister(listener)
            rocket.discard()
        }
    }

    @GameTest(template = EMPTY)
    @JvmStatic
    fun brokenRocketDropsFuelledRocketAndLooseCargo(helper: GameTestHelper) {
        val center = pad(helper, PadKind.STANDARD, BlockPos(1, 2, 1))
        val rocket = requireNotNull(place(helper, ItemStack(item("tier_1_cargo_rocket")), center))
        fuel(rocket, 400)
        rocket.cargo.setItem(3, ItemStack(Items.DIAMOND, 5))
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        rocket.hurt(helper.level.damageSources().playerAttack(player), 10f)
        helper.assertTrue(rocket.isRemoved, "Enough damage breaks the rocket")
        val drops = helper.level.getEntitiesOfClass(ItemEntity::class.java, AABB(center).inflate(6.0)).map { it.item }
        val drop = drops.single { it.item is RocketItem }
        helper.assertTrue(drop.`is`(item("tier_1_cargo_rocket")) && drop.get(RocketFeature.fuel.get()) == 400,
            "The item keeps its tier, cargo size and fuel")
        helper.assertTrue(!drop.has(DataComponents.CONTAINER), "Broken rockets do not retain cargo in the item")
        helper.assertTrue(drops.filter { it.`is`(Items.DIAMOND) }.sumOf { it.count } == 5, "Cargo drops separately")
        helper.succeed()
    }

    @GameTest(template = EMPTY)
    @JvmStatic
    fun captureAndRecreate(helper: GameTestHelper) {
        val rocket = requireNotNull(RocketItem.create(helper.level, ItemStack(item("tier_4_cargo_rocket"))))
        fuel(rocket, 1234)
        rocket.cargo.setItem(53, ItemStack(Items.EMERALD, 7))
        val stack = rocket.toItemStack()
        val copy = requireNotNull(RocketItem.create(helper.level, stack))
        helper.assertTrue(copy.tier.tier == 4 && copy.cargo.containerSize == 54, "Recreated with its tier and cargo bay")
        helper.assertTrue(copy.fuel == 1234 && copy.cargo.getItem(53).`is`(Items.EMERALD) && copy.cargo.getItem(53).count == 7, "Fuel and cargo survive")
        val prefueled = requireNotNull(RocketItem.create(helper.level, ItemStack(item("rocket_tier_6_prefueled"))))
        helper.assertTrue(prefueled.fuel == 4500, "Prefueled rockets arrive full")
        helper.succeed()
    }
}
