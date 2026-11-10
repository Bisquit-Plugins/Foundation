package host.bisquit.space.survival.test

import host.bisquit.space.BisquitSpace
import host.bisquit.space.core.test.CoreGameTests
import host.bisquit.space.oxygen.Air
import host.bisquit.space.oxygen.BreathableSource
import host.bisquit.space.oxygen.test.testEnvironment
import host.bisquit.space.oxygen.test.withSource
import host.bisquit.space.player.GearSlot
import host.bisquit.space.space.Environment
import host.bisquit.space.survival.OxygenRules
import host.bisquit.space.survival.SurvivalFeature
import host.bisquit.space.survival.gear
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.GameType
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate
import kotlin.math.abs

@GameTestHolder(BisquitSpace.ID)
@PrefixGameTestTemplate(false)
object SurvivalGameTests {
    private val TIER_1 = listOf("thermal_padding_helmet", "thermal_padding_chestplate", "thermal_padding_leggings", "thermal_padding_boots")
    private val TIER_2 = listOf("isothermal_helmet", "isothermal_chestplate", "isothermal_leggings", "isothermal_boots")
    private val PADDING = listOf(GearSlot.THERMAL_HELMET, GearSlot.THERMAL_CHESTPLATE, GearSlot.THERMAL_LEGGINGS, GearSlot.THERMAL_BOOTS)

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun noGearSuffocatesOnlyInVacuum(helper: GameTestHelper) {
        val inVacuum = player(helper).also { it.live(testEnvironment(), 1) }
        helper.assertTrue(inVacuum.health < inVacuum.maxHealth, "A player without gear must suffocate in a vacuum")
        helper.assertFalse(inVacuum.getData(SurvivalFeature.state).oxygenValid, "The HUD must learn the oxygen setup is invalid")
        val inAir = player(helper).also { it.live(testEnvironment(breathable = true), 200) }
        helper.assertTrue(inAir.health == inAir.maxHealth, "A breathable atmosphere must not suffocate anyone")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun fullSetupDrainsTheTankThenSuffocates(helper: GameTestHelper) {
        val player = player(helper)
        val gear = gear(player)
        gear[GearSlot.MASK] = stack("oxygen_mask")
        gear[GearSlot.GEAR] = stack("oxygen_gear")
        gear[GearSlot.LEFT_TANK] = stack("light_oxygen_tank").apply { damageValue = maxDamage - 2 }
        val vacuum = testEnvironment()
        player.live(vacuum, OxygenRules.DRAIN_INTERVAL)
        val tank = gear[GearSlot.LEFT_TANK]
        helper.assertTrue(tank.maxDamage - tank.damageValue == 1, "One unit of oxygen must drain per ${OxygenRules.DRAIN_INTERVAL} ticks")
        helper.assertTrue(player.health == player.maxHealth, "A valid setup must not suffocate")
        player.live(vacuum, 1)
        helper.assertTrue(tank.damageValue == tank.maxDamage, "The last unit must drain")
        helper.assertTrue(player.health == player.maxHealth - OxygenRules.SUFFOCATION_DAMAGE, "An empty tank must suffocate")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun breathableSourceProtectsThePlayer(helper: GameTestHelper) {
        val player = player(helper)
        val sealedRoom = BreathableSource { _, pos -> if (pos.distanceTo(player.eyePosition) < 0.01) Air.BREATHABLE else Air.NONE }
        withSource(sealedRoom) { player.live(testEnvironment(), 200) }
        helper.assertTrue(player.health == player.maxHealth, "Air from a source must keep a player without gear alive")
        helper.assertTrue(player.getData(SurvivalFeature.state).air == Air.BREATHABLE, "The HUD must learn about sourced air")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun thermalLevelDriftsInTheCold(helper: GameTestHelper) {
        val cold = testEnvironment(temperature = -2f, breathable = true)
        val bare = player(helper).also { it.live(cold, 1000) }
        helper.assertTrue(bare.thermalLevel() <= -15, "Without padding a cold body must chill the player, got ${bare.thermalLevel()}")
        val padded = player(helper).also { it.wear(TIER_1) }.also { it.live(cold, 1000) }
        helper.assertTrue(abs(padded.thermalLevel()) <= 1, "Tier 1 padding must hold the thermal level, got ${padded.thermalLevel()}")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun venusHeatNeedsTierTwoPadding(helper: GameTestHelper) {
        val venus = testEnvironment(temperature = 5f, breathable = true)
        val tierOne = player(helper).also { it.wear(TIER_1) }.also { it.live(venus, 1000) }
        helper.assertTrue(tierOne.thermalLevel() >= 10, "Tier 1 padding must not hold against Venus, got ${tierOne.thermalLevel()}")
        val tierTwo = player(helper).also { it.wear(TIER_2) }.also { it.live(venus, 1000) }
        helper.assertTrue(abs(tierTwo.thermalLevel()) <= 1, "Tier 2 padding must hold against Venus, got ${tierTwo.thermalLevel()}")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun radiationNeedsARadiationProofSuit(helper: GameTestHelper) {
        val sunny = testEnvironment(breathable = true, radiation = true)
        val exposed = irradiated(helper).also { it.live(sunny, 20) }
        helper.assertTrue(exposed.hasEffect(SurvivalFeature.radiation), "An unprotected player must get radiation sickness")
        val suited = irradiated(helper)
        listOf(EquipmentSlot.HEAD to "space_suit_light_head", EquipmentSlot.CHEST to "space_suit_light_chest",
            EquipmentSlot.LEGS to "space_suit_light_legs", EquipmentSlot.FEET to "space_suit_light_feet",
        ).forEach { (slot, id) -> suited.setItemSlot(slot, stack(id)) }
        suited.live(sunny, 20)
        helper.assertFalse(suited.hasEffect(SurvivalFeature.radiation), "A full radiation-proof suit must protect")
        helper.assertTrue(suited.getData(SurvivalFeature.state).radiation == 56, "A suit must stop radiation building up")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun mobsSuffocateInVacuum(helper: GameTestHelper) {
        val zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, Vec3(0.5, 1.0, 0.5))
        zombie.tickCount = OxygenRules.SUFFOCATION_INTERVAL
        OxygenRules.tickMob(zombie, testEnvironment(breathable = true))
        helper.assertTrue(zombie.health == zombie.maxHealth, "Mobs must breathe a breathable atmosphere")
        OxygenRules.tickMob(zombie, testEnvironment())
        helper.assertTrue(zombie.health < zombie.maxHealth, "Mobs must suffocate in a vacuum")
        helper.succeed()
    }

    private fun player(helper: GameTestHelper): Player =
        helper.makeMockPlayer(GameType.SURVIVAL).apply { moveTo(helper.absoluteVec(Vec3(0.5, 1.0, 0.5))) }

    private fun irradiated(helper: GameTestHelper) = player(helper).apply {
        setData(SurvivalFeature.state, getData(SurvivalFeature.state).copy(radiation = 56))
    }

    /** Advances [ticks] player ticks of the survival rules in [environment]. */
    private fun Player.live(environment: Environment, ticks: Int) = repeat(ticks) {
        tickCount++
        if (invulnerableTime > 0) invulnerableTime--
        SurvivalFeature.tick(this, environment)
    }

    private fun Player.wear(padding: List<String>) = PADDING.zip(padding).forEach { (slot, id) -> gear(this)[slot] = stack(id) }

    private fun Player.thermalLevel() = getData(SurvivalFeature.state).thermalLevel

    private fun stack(id: String) = ItemStack(BuiltInRegistries.ITEM.get(BisquitSpace.id(id)))
}
