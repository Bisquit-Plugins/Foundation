package host.bisquit.foundation.admin.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.admin.ChallengeRecipes
import host.bisquit.foundation.content.gs.blocks.GsMachines
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.fixture.GratingBlock
import host.bisquit.foundation.fluid.SpaceFluids
import host.bisquit.foundation.gsmachine.FluidGeneratorBlockEntity
import host.bisquit.foundation.machine.compressor.ShapelessCompressingRecipe
import host.bisquit.foundation.map.CelestialMap
import host.bisquit.foundation.oxygen.Air
import host.bisquit.foundation.oxygen.test.testEnvironment
import host.bisquit.foundation.player.GearSlot
import host.bisquit.foundation.player.PlayerGear
import host.bisquit.foundation.power.PowerFormula
import host.bisquit.foundation.rocket.RocketItem
import host.bisquit.foundation.space.CelestialBodies
import host.bisquit.foundation.space.celestialBodies
import host.bisquit.foundation.survival.OxygenRules
import host.bisquit.foundation.survival.SurvivalState
import host.bisquit.foundation.world.station.StationBook
import host.bisquit.foundation.world.station.StationOrbit
import host.bisquit.foundation.world.travel.Arrivals
import host.bisquit.foundation.world.travel.constrainLanding
import host.bisquit.foundation.world.zerog.Body
import host.bisquit.foundation.world.zerog.Controls
import host.bisquit.foundation.world.zerog.Freefall
import net.minecraft.core.BlockPos
import net.minecraft.core.NonNullList
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.resources.ResourceKey
import net.minecraft.util.RandomSource
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.crafting.CraftingInput
import net.minecraft.world.item.crafting.Ingredient
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.material.Fluids
import net.minecraft.world.level.storage.loot.LootParams
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets
import net.minecraft.world.level.storage.loot.parameters.LootContextParams
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.fluids.capability.IFluidHandler
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate
import java.util.UUID
import kotlin.math.abs

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object ConfigGameTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun bossSchematicBoxesFollowLiveAdvancedCraftingOption(helper: GameTestHelper) {
        val original = AdminConfig.enableAdvancedRocketCraft.get()
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        val params = LootParams.Builder(helper.level)
            .withParameter(LootContextParams.THIS_ENTITY, player)
            .withParameter(LootContextParams.ORIGIN, helper.absoluteVec(Vec3(8.5, 2.0, 8.5)))
            .withParameter(LootContextParams.DAMAGE_SOURCE, player.damageSources().generic())
            .create(LootContextParamSets.ENTITY)
        try {
            for (id in listOf("evolved_skeleton_boss", "evolved_creeper_boss")) {
                val table = helper.level.server.reloadableRegistries().getLootTable(
                    ResourceKey.create(Registries.LOOT_TABLE, Foundation.id("entities/$id")))
                for (enabled in listOf(true, false, true)) {
                    AdminConfig.enableAdvancedRocketCraft.set(enabled)
                    val random = RandomSource.create(1234L)
                    val drops = (1..128).flatMap { table.getRandomItems(params, random) }
                    helper.assertTrue(drops.size == 128, "Removing a loot choice must still award one schematic each roll")
                    helper.assertTrue(drops.any { it.`is`(stack("schematic_box").item) } == enabled,
                        "$id schematic boxes must follow the option without reloading its table")
                }
            }
        } finally {
            AdminConfig.enableAdvancedRocketCraft.set(original)
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun rocketRestrictionsApplyToIgnitionAndStaleMapOffers(helper: GameTestHelper) {
        val dimensions = AdminConfig.disableRocketLaunchDimensions.get()
        val overworld = AdminConfig.disableRocketsToOverworld.get()
        val player = AdminGameTests.mockPlayer(helper)
        val rocket = requireNotNull(RocketItem.create(helper.level, stack("tier_1_rocket")))
        rocket.moveTo(helper.absoluteVec(Vec3(8.5, 2.0, 8.5)))
        rocket.fuelTank.fill(FluidStack(SpaceFluids.FUEL.source.get(), 100), IFluidHandler.FluidAction.EXECUTE)
        PlayerGear.inventory(player)[GearSlot.PARACHUTE] = stack("parachute")
        try {
            AdminConfig.disableRocketLaunchDimensions.set(listOf(helper.level.dimension().location().toString()))
            helper.assertTrue(!rocket.ignite(player), "A blocked source dimension must refuse ignition even with fuel and a parachute")
            AdminConfig.disableRocketLaunchDimensions.set(emptyList())
            helper.assertTrue(rocket.ignite(player), "Removing the source restriction must permit ignition")
            CelestialMap.offer(player, 1, false)
            AdminConfig.disableRocketsToOverworld.set(true)
            helper.assertTrue(CelestialBodies.OVERWORLD !in CelestialMap.destinationsForTier(helper.level.registryAccess().celestialBodies, 1),
                "The Overworld must disappear from offered destinations")
            helper.assertTrue(!CelestialMap.choose(player, CelestialBodies.OVERWORLD, null), "A map offer created before the restriction must also be refused")
        } finally {
            AdminConfig.disableRocketLaunchDimensions.set(dimensions)
            AdminConfig.disableRocketsToOverworld.set(overworld)
            CelestialMap.forget(player.uuid)
            rocket.discard()
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun stationConfigurationChangesAccessAndCreation(helper: GameTestHelper) {
        val permissions = AdminConfig.spaceStationsRequirePermission.get()
        val creation = AdminConfig.disableSpaceStationCreation.get()
        val player = AdminGameTests.mockPlayer(helper)
        val book = StationBook()
        val station = book.open(StationOrbit.OVERWORLD, player.gameProfile)
        val guest = UUID.randomUUID()
        try {
            helper.assertTrue(!station.admits(guest), "Private stations must reject strangers by default")
            AdminConfig.spaceStationsRequirePermission.set(false)
            helper.assertTrue(station.admits(guest), "Disabling permissions must admit strangers without changing invitations")
            AdminConfig.disableSpaceStationCreation.set(true)
            helper.assertTrue(book.cost(player, StationOrbit.MARS) == null && book.build(player, StationOrbit.MARS) == null,
                "Disabled creation must hide the cost and refuse building")
        } finally {
            AdminConfig.spaceStationsRequirePermission.set(permissions)
            AdminConfig.disableSpaceStationCreation.set(creation)
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun arrivalOptionsChangeVehicleAndLandingCoordinates(helper: GameTestHelper) {
        val lander = AdminConfig.disableLander.get()
        val border = AdminConfig.otherPlanetWorldBorders.get()
        try {
            AdminConfig.disableLander.set(true)
            val arrival = Arrivals.of(CelestialBodies.MOON)
            helper.assertTrue(arrival.vehicle == null && arrival.height == 250.0, "Disabling the lander must use a parachute arrival at 250")
            AdminConfig.otherPlanetWorldBorders.set(100)
            val landing = constrainLanding(1000.0, 500.0)
            helper.assertTrue(landing == 98.0 to 49.0, "Landing limits must preserve the incoming direction")
        } finally {
            AdminConfig.disableLander.set(lander)
            AdminConfig.otherPlanetWorldBorders.set(border)
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun tankCapacitiesApplyToActualItemStacks(helper: GameTestHelper) {
        val tanks = listOf(AdminConfig.storageOxygenTankTier4 to "oxygen_tank_4", AdminConfig.storageOxygenTankTier5 to "oxygen_tank_5",
            AdminConfig.storageOxygenTankTier6 to "oxygen_tank_6", AdminConfig.storageOxygenTankTierEPP to "oxygen_tank_epp_1")
        for ((option, item) in tanks) {
            val original = option.get()
            val tank = stack(item)
            try {
                option.set(123)
                tank.damageValue = 1000
                helper.assertTrue(tank.maxDamage == 123 && tank.damageValue == 123, "$item must use the configured capacity and clamp its oxygen damage")
            } finally { option.set(original) }
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun generatorFactorsScaleProductionAndKeepLegacyLimits(helper: GameTestHelper) {
        val solar = AdminConfig.coefficientSolarPanel.get()
        val wind = AdminConfig.coefficientWindTurbine.get()
        val gas = AdminConfig.coefficientGasGenerator.get()
        val fuel = AdminConfig.coefficientFuelGenerator.get()
        val pos = BlockPos(8, 2, 8)
        try {
            AdminConfig.coefficientSolarPanel.set(2.0)
            helper.assertTrue(PowerFormula.solar(9, 90f, 90f, 1f, true, false, modern = true) == 360, "Hybrid panel factor must scale output before saturation")
            AdminConfig.coefficientWindTurbine.set(100.0)
            helper.assertTrue(PowerFormula.wind(1f, 120, true, 0, false) == 450, "Wind output must retain its 450 gJ cap")
            AdminConfig.coefficientGasGenerator.set(0.0)
            helper.setBlock(pos, GsMachines.GAS_GENERATOR.get())
            val gasMachine = helper.getBlockEntity<FluidGeneratorBlockEntity>(pos)
            gasMachine.inventory[0] = stack("methane_canister")
            repeat(5) { gasMachine.serverTick() }
            helper.assertTrue(gasMachine.generating == 0 && gasMachine.energy.stored == 0, "Zero gas coefficient must stop gas power generation")
            AdminConfig.coefficientFuelGenerator.set(0.0)
            helper.setBlock(pos, GsMachines.FUEL_GENERATOR.get())
            val fuelMachine = helper.getBlockEntity<FluidGeneratorBlockEntity>(pos)
            fuelMachine.inventory[0] = ItemStack(Items.LAVA_BUCKET)
            repeat(5) { fuelMachine.serverTick() }
            helper.assertTrue(fuelMachine.generating == 0 && fuelMachine.energy.stored == 0, "Zero fuel coefficient must stop liquid-fuel power generation")
        } finally {
            helper.setBlock(pos, Blocks.AIR)
            AdminConfig.coefficientSolarPanel.set(solar)
            AdminConfig.coefficientWindTurbine.set(wind)
            AdminConfig.coefficientGasGenerator.set(gas)
            AdminConfig.coefficientFuelGenerator.set(fuel)
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun modesChangeCompressionSuffocationAndFreefall(helper: GameTestHelper) {
        val quick = AdminConfig.quickMode.get()
        val hard = AdminConfig.hardMode.get()
        val challenge = AdminConfig.challengeMode.get()
        val flags = AdminConfig.challengeFlags.get()
        try {
            AdminConfig.quickMode.set(true)
            val recipe = ShapelessCompressingRecipe(NonNullList.of(Ingredient.EMPTY, Ingredient.of(Items.IRON_INGOT)), stack("compressed_iron"))
            val input = CraftingInput.of(1, 1, listOf(ItemStack(Items.IRON_INGOT)))
            helper.assertTrue(recipe.assemble(input, helper.level.registryAccess()).count == 2, "Quick mode must double compressed output")
            AdminConfig.hardMode.set(true)
            val player = helper.makeMockPlayer(GameType.SURVIVAL).apply { moveTo(helper.absoluteVec(Vec3(8.5, 2.0, 8.5))) }
            val first = OxygenRules.tick(player, testEnvironment(), Air.NONE, SurvivalState())
            player.invulnerableTime = 0
            val before = player.health
            OxygenRules.tick(player, testEnvironment(), Air.NONE, first.copy(nextSuffocation = 0))
            helper.assertTrue(player.health == before - AdminConfig.suffocationDamage.get() * 1.5f, "A second suffocation hit must escalate in hard mode")
            val freefall = Freefall()
            freefall.before(Vec3.ZERO, false, false)
            val step = freefall.after(Vec3.ZERO, Controls(forward = 1f, jump = true), Body(false, 0f, 0f), true)
            helper.assertTrue(abs(step.motion.z - 1.0 / 600) < 0.000001 && step.motion.y == 0.002, "Hard mode must use weaker freefall controls")
            AdminConfig.challengeMode.set(true)
            AdminConfig.challengeFlags.set(1)
            val cobblestone = CraftingInput.of(3, 3, List(9) { ItemStack(Items.COBBLESTONE) })
            helper.assertTrue(ChallengeRecipes.find(cobblestone, helper.level).count == 9, "Challenge flag 1 must enable gravel compression")
            AdminConfig.challengeFlags.set(0)
            helper.assertTrue(ChallengeRecipes.find(cobblestone, helper.level).isEmpty, "Clearing flag 1 must disable extended compression")
        } finally {
            AdminConfig.quickMode.set(quick)
            AdminConfig.hardMode.set(hard)
            AdminConfig.challengeMode.set(challenge)
            AdminConfig.challengeFlags.set(flags)
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun gasAndGratingOptionsChangeBlockBehavior(helper: GameTestHelper) {
        val gas = AdminConfig.enableGasExplosion.get()
        val grating = AdminConfig.allowLiquidGratings.get()
        val pos = BlockPos(8, 3, 8)
        try {
            AdminConfig.enableGasExplosion.set(false)
            val block = requireNotNull(SpaceFluids.NATURAL_GAS.block).get()
            helper.setBlock(pos, block)
            helper.setBlock(pos.below(), Blocks.MAGMA_BLOCK)
            block.defaultBlockState().tick(helper.level, helper.absolutePos(pos), helper.level.random)
            helper.assertTrue(helper.getBlockState(pos).`is`(block), "Disabled gas explosions must leave ignited natural gas in place")
            AdminConfig.allowLiquidGratings.set(false)
            val grate = BuiltInRegistries.BLOCK.get(Foundation.id("grating")) as GratingBlock
            helper.assertTrue(!grate.canPlaceLiquid(null, helper.level, helper.absolutePos(pos), grate.defaultBlockState(), Fluids.WATER),
                "Disabled liquid gratings must reject water")
        } finally {
            helper.setBlock(pos, Blocks.AIR)
            AdminConfig.enableGasExplosion.set(gas)
            AdminConfig.allowLiquidGratings.set(grating)
        }
        helper.succeed()
    }

    private fun stack(id: String) = ItemStack(BuiltInRegistries.ITEM.get(Foundation.id(id)))
}
