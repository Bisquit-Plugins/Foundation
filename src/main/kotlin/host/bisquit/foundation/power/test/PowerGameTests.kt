package host.bisquit.foundation.power.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.energy.gj
import host.bisquit.foundation.power.PowerBlock
import host.bisquit.foundation.power.PowerBlockEntity
import host.bisquit.foundation.power.PowerFormula
import host.bisquit.foundation.power.PowerKind
import host.bisquit.foundation.power.PowerMachines
import host.bisquit.foundation.power.PowerPartBlockEntity
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object PowerGameTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun legacySolarFormulas(helper: GameTestHelper) {
        for ((modern, solarWind, expected) in listOf(Triple(false, false, 45), Triple(true, false, 180), Triple(false, true, 90))) {
            val angle = if (modern || solarWind) 90f else 77.5f
            fun output(samples: Int = 9, sun: Float = 90f, panel: Float = angle, multiplier: Float = 1f, day: Boolean = true, rain: Boolean = false) =
                PowerFormula.solar(samples, sun, panel, multiplier, day, rain, modern, solarWind)
            helper.assertTrue(output() == expected, "nine aligned samples must give $expected gJ/t")
            helper.assertTrue(output(day = false) == expected, "Generation must use the cached sun sample until the next scan")
            helper.assertTrue(output(samples = 0) == 0, "covered panels must stop")
            helper.assertTrue(output(multiplier = 0f) == 0, "a dark body must give no solar energy")
            helper.assertTrue(output(rain = true) == expected, "Weather changes take effect through the next sun sample")
        }
        val basic = PowerFormula.solar(9, 30f, 77.5f, 1f, true, false)
        val advanced = PowerFormula.solar(9, 30f, 17.5f, 1f, true, false)
        helper.assertTrue(advanced > basic, "tracking must outperform a fixed panel at a low sun angle")
        helper.assertTrue(PowerFormula.array(3, 1f, true, false) == 18, "three lit modules must give 18 gJ/t")
        helper.assertTrue(PowerFormula.array(3, 0f, true, false) == 0 && PowerFormula.array(0, 1f, false, false) == 0,
            "arrays must respect the body and cached sun samples")
        helper.assertTrue(PowerFormula.controller(1, 0, 1f, true, false) == 5, "one single panel must produce floor(6.75) minus the 1 gJ threshold")
        helper.assertTrue(PowerFormula.controller(20, 20, 1f, true, false) == 314, "modern collectors must use the legacy modern-panel bonus")
        helper.assertTrue(PowerFormula.controller(20, 20, 0f, true, false) == 0 && PowerFormula.controller(20, 20, 1f, false, false) == 0,
            "panel controllers must respect the body and night")
        helper.assertTrue(PowerFormula.sunFraction(6000) == 0f && PowerFormula.sunFraction(12000, 48000) == 0f, "noon must follow the body's day length")
        helper.assertTrue(PowerFormula.solarWindBoost(0.5f) == 4f && PowerFormula.solarWindBoost(2f) == 0.25f,
            "solar wind must follow AsmodeusCore's inverse-square distance")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun legacyWindAndGeothermalFormulas(helper: GameTestHelper) {
        for (advanced in listOf(false, true)) {
            val low = PowerFormula.wind(1f, 120, true, 0, advanced)
            helper.assertTrue(low == if (advanced) 60 else 30, "iron fans must use 15 gJ times wind and height")
            helper.assertTrue(PowerFormula.wind(2f, 120, true, 0, advanced) > low, "more wind must produce more power")
            helper.assertTrue(PowerFormula.wind(1f, 180, true, 0, advanced) > low, "higher turbines must produce more power")
            helper.assertTrue(PowerFormula.wind(1f, 120, false, 0, advanced) == 0, "covered turbines must stop")
            helper.assertTrue(PowerFormula.wind(0f, 120, true, 0, advanced) == 0, "a windless body must give no power")
            helper.assertTrue(PowerFormula.wind(1f, 120, true, -1, advanced) == 0, "a turbine needs a fan")
        }
        helper.assertTrue(PowerFormula.wind(1f, 90, true, 0, false, surface = true) == 22, "surface height must stay fractional before flooring")
        helper.assertTrue(PowerFormula.wind(1f, 120, true, 0, false, surface = true, thunder = true) == 90, "surface storms must triple the wind")
        helper.assertTrue(PowerFormula.geothermal(0, true) == 115, "geothermal must start at the middle of the 30..200 oscillation")
        helper.assertTrue(PowerFormula.geothermal(50, false) == 0 && PowerFormula.geothermal(50, true, true) == 0, "invalid or disabled geothermal must stop")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun breakingAnyPartDropsTheMainOnce(helper: GameTestHelper) {
        val pos = BlockPos(5, 1, 5)
        val block = block(PowerKind.BASIC_SOLAR.id) as PowerBlock
        helper.setBlock(pos, block)
        val parts = block.parts(helper.absolutePos(pos), helper.getBlockState(pos))
        helper.assertTrue(parts.size == 10, "a solar panel needs its pole and nine panel parts")
        for (part in parts) {
            val entity = helper.level.getBlockEntity(part.pos) as? PowerPartBlockEntity
            helper.assertTrue(entity?.main == helper.absolutePos(pos), "every part must point to the main block")
        }
        helper.level.destroyBlock(parts.last().pos, true)
        helper.assertBlockPresent(Blocks.AIR, pos)
        parts.forEach { helper.assertTrue(helper.level.getBlockState(it.pos).isAir, "breaking one part must clear the whole panel") }
        helper.assertItemEntityCountIs(block.asItem(), pos, 2.0, 1)
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun geothermalNeedsAnActiveSpout(helper: GameTestHelper) {
        val valid = BlockPos(4, 3, 4)
        val invalid = BlockPos(10, 3, 10)
        val acid = BlockPos(4, 1, 4)
        helper.setBlock(acid.below(), Blocks.STONE)
        Direction.Plane.HORIZONTAL.forEach { helper.setBlock(acid.relative(it), Blocks.STONE) }
        helper.setBlock(acid, block("sulphuric_acid"))
        helper.setBlock(valid.below(), block("venus_vapor_spout"))
        helper.setBlock(invalid.below(), Blocks.STONE)
        helper.setBlock(valid, block(PowerKind.GEOTHERMAL.id))
        helper.setBlock(invalid, block(PowerKind.GEOTHERMAL.id))
        val generator = helper.getBlockEntity<PowerBlockEntity>(valid)
        val cold = helper.getBlockEntity<PowerBlockEntity>(invalid)
        helper.succeedWhen {
            helper.assertTrue(generator.validSpout && generator.generateWatts > 0 && (generator.energy?.stored ?: 0) > 0,
                "a Venus spout over acid must power geothermal")
            helper.assertTrue(helper.getBlockState(valid).getValue(PowerBlock.ACTIVE), "geothermal must show its active texture")
            helper.assertTrue(!cold.validSpout && cold.generateWatts == 0 && cold.energy?.stored == 0, "stone must not power geothermal")
        }
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun threeLitArrayModulesTripleTheOutput(helper: GameTestHelper) {
        helper.setDayTime(6000)
        helper.level.setWeatherParameters(6000, 0, false, false)
        val pos = BlockPos(8, 1, 8)
        helper.setBlock(pos, block(PowerKind.ARRAY_CONTROLLER.id))
        for (distance in 1..3) helper.setBlock(pos.west(distance), block(PowerKind.ARRAY_MODULE.id))
        val controller = helper.getBlockEntity<PowerBlockEntity>(pos)
        helper.succeedWhen {
            helper.assertTrue(controller.connected == 3 && controller.solarStrength == 3, "all three connected modules must see the sun")
            helper.assertTrue(controller.generateWatts == 3 * PowerFormula.array(1, 1f, true, false), "three lit modules must report three times one module")
        }
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 200)
    @JvmStatic
    fun arrayControllerFollowsPlacedAndRemovedModules(helper: GameTestHelper) {
        helper.setDayTime(6000)
        helper.level.setWeatherParameters(6000, 0, false, false)
        val pos = BlockPos(8, 1, 8)
        helper.setBlock(pos, block(PowerKind.ARRAY_CONTROLLER.id))
        for (distance in 1..2) helper.setBlock(pos.west(distance), block(PowerKind.ARRAY_MODULE.id))
        val controller = helper.getBlockEntity<PowerBlockEntity>(pos)
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(controller.connected == 2, "two modules must be connected") }
            .thenExecute { helper.setBlock(pos.west(3), block(PowerKind.ARRAY_MODULE.id)) }
            .thenWaitUntil { helper.assertTrue(controller.connected == 3, "a module placed later must join the array") }
            .thenExecute { helper.setBlock(pos.west(2), Blocks.AIR) }
            .thenWaitUntil { helper.assertTrue(controller.connected == 1, "removing a module must disconnect the modules behind it") }
            .thenSucceed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun panelControllerCollectsSinglesAndModernSingles(helper: GameTestHelper) {
        helper.setDayTime(6000)
        val pos = BlockPos(7, 1, 8)
        helper.setBlock(pos, block(PowerKind.PANEL_CONTROLLER.id))
        helper.setBlock(pos.north(), block(PowerKind.SINGLE_SOLAR.id))
        helper.setBlock(pos.north(2), block(PowerKind.MODERN_SINGLE_SOLAR.id))
        val controller = helper.getBlockEntity<PowerBlockEntity>(pos)
        helper.succeedWhen {
            helper.assertTrue(controller.connected == 2 && controller.solarStrength == 1, "the controller must count both collector tiers")
            helper.assertTrue(controller.generateWatts == PowerFormula.controller(2, 1, 1f, true, false), "collector tiers must feed the controller formula")
        }
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun panelControllerMenuShowsPanelsAtNight(helper: GameTestHelper) {
        helper.setDayTime(18000)
        val pos = BlockPos(7, 1, 8)
        helper.setBlock(pos, block(PowerKind.PANEL_CONTROLLER.id))
        for (distance in 1..3) helper.setBlock(pos.north(distance), block(PowerKind.SINGLE_SOLAR.id))
        helper.setBlock(pos.east(2), block(PowerKind.SINGLE_SOLAR.id))
        val controller = helper.getBlockEntity<PowerBlockEntity>(pos)
        val menu = PowerMachines.menus.getValue(PowerKind.PANEL_CONTROLLER).open(0, helper.makeMockPlayer(GameType.SURVIVAL).inventory, controller)
        helper.assertTrue(menu.slots.size == 37, "the panel controller menu needs a battery slot and the player inventory")
        helper.assertTrue(!controller.showArea, "the panel area must be hidden by default")
        controller.toggleDisabled()
        helper.assertTrue(controller.disabled, "the disable button must disable the controller")
        controller.toggleDisabled()
        helper.assertTrue(!controller.disabled, "a quick second press must enable the controller again")
        helper.assertTrue(controller.pressButton(PowerBlockEntity.SHOW_AREA_BUTTON) && controller.showArea, "the area button must show the panel area")
        helper.succeedWhen {
            helper.assertTrue(controller.connected == 4, "panels in front and beside the controller must be counted at night")
            helper.assertTrue(controller.generateWatts == 0, "the controller must not generate at night")
        }
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun menusChargeBatteriesAndRestrictFanSlots(helper: GameTestHelper) {
        val pos = BlockPos(7, 1, 7)
        helper.setBlock(pos, block(PowerKind.WIND.id))
        val machine = helper.getBlockEntity<PowerBlockEntity>(pos)
        val iron = ItemStack(BuiltInRegistries.ITEM.get(Foundation.id("iron_fan")))
        val inventory = requireNotNull(machine.inventory)
        helper.assertTrue(inventory.isItemValid(1, iron) && !inventory.isItemValid(1, ItemStack(Blocks.STONE)), "only fan items belong in the turbine slot")
        helper.assertTrue(inventory.automation.insertItem(1, iron, true).count == 1 && inventory.automation.extractItem(1, 1, true).isEmpty,
            "Turbine fans must not be accessible to automation")
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        val menu = PowerMachines.menus.getValue(PowerKind.WIND).open(0, player.inventory, machine)
        helper.assertTrue(menu.slots.size == 38, "wind menus need a battery, a fan, and the player inventory")
        val battery = ItemStack(BuiltInRegistries.ITEM.get(Foundation.id("battery")))
        inventory[0] = battery
        requireNotNull(machine.energy).stored = gj(200)
        helper.succeedWhen {
            helper.assertTrue((battery.getCapability(Capabilities.EnergyStorage.ITEM)?.energyStored ?: 0) > 0,
                "a generator must charge the battery in its output slot")
            helper.assertTrue(helper.level.canSeeSky(helper.absolutePos(pos.above())), "a turbine's own parts must not block its sky sample")
        }
    }

    private fun block(id: String): Block = BuiltInRegistries.BLOCK.get(Foundation.id(id))
}
