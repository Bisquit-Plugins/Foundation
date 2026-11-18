package host.bisquit.foundation.survival.test

import com.mojang.authlib.GameProfile
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.oxygen.Air
import host.bisquit.foundation.oxygen.BreathableSource
import host.bisquit.foundation.oxygen.test.testEnvironment
import host.bisquit.foundation.oxygen.test.withSource
import host.bisquit.foundation.player.GearSlot
import host.bisquit.foundation.space.Environment
import host.bisquit.foundation.survival.OxygenRules
import host.bisquit.foundation.survival.PlantFoodRules
import host.bisquit.foundation.survival.SurvivalFeature
import host.bisquit.foundation.survival.SurvivalState
import host.bisquit.foundation.survival.SurvivalHudSync
import io.netty.buffer.Unpooled
import net.minecraft.network.RegistryFriendlyByteBuf
import net.neoforged.neoforge.network.connection.ConnectionType
import host.bisquit.foundation.survival.gear
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.GameType
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.common.util.FakePlayer
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate
import java.util.UUID
import kotlin.math.abs

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object SurvivalGameTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun hudSyncIgnoresServerSuffocationCountdown(helper: GameTestHelper) {
        val buffer = RegistryFriendlyByteBuf(Unpooled.buffer(), helper.level.registryAccess(), ConnectionType.OTHER)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        try {
            val initial = SurvivalState(oxygenValid = false, nextSuffocation = 100)
            SurvivalHudSync.write(buffer, initial, true)
            val shown = SurvivalHudSync.read(player, buffer, null)
            helper.assertTrue(!shown.oxygenValid && !buffer.isReadable, "Initial HUD state must be sent and read in full")
            buffer.clear()
            val countdown = initial.copy(nextSuffocation = 99, suffocationHits = 1)
            countdown.lastSyncedHud = initial.lastSyncedHud
            SurvivalHudSync.write(buffer, countdown, false)
            helper.assertTrue(buffer.readableBytes() == 1, "Server countdown changes must not resend an identical HUD")
            helper.assertTrue(SurvivalHudSync.read(player, buffer, shown) === shown, "An unchanged HUD keeps the client's value")
            buffer.clear()
            val changed = countdown.copy(oxygenValid = true)
            changed.lastSyncedHud = countdown.lastSyncedHud
            SurvivalHudSync.write(buffer, changed, false)
            helper.assertTrue(SurvivalHudSync.read(player, buffer, shown).oxygenValid, "Oxygen validity changes must reach the HUD immediately")
            buffer.clear()
            SurvivalHudSync.write(buffer, changed, true)
            helper.assertTrue(SurvivalHudSync.read(player, buffer, null).oxygenValid, "A new client must receive a snapshot even when state is unchanged")
            helper.assertTrue(countdown.nextSuffocation == 99L && countdown.suffocationHits == 1, "Networking must preserve server damage counters")
        } finally {
            buffer.release()
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun nativeEppTanksRechargeOnlyInOverworldOrSuppliedOxygen(helper: GameTestHelper) {
        val alien = FakePlayer(requireNotNull(helper.level.server.getLevel(Level.NETHER)), GameProfile(UUID.randomUUID(), "epp-test"))
        alien.moveTo(helper.absoluteVec(Vec3(8.5, 2.0, 8.5)))
        alien.tickCount = 10
        val tank = stack("oxygen_tank_epp_1").apply { damageValue = 100 }
        gear(alien)[GearSlot.LEFT_TANK] = tank
        OxygenRules.tick(alien, testEnvironment(breathable = true), Air.NONE, SurvivalState())
        helper.assertTrue(tank.damageValue == 100, "A breathable alien atmosphere must not recharge native EPP tanks")
        for (air in listOf(Air.BREATHABLE, Air.CONDITIONED)) {
            OxygenRules.tick(alien, testEnvironment(breathable = true), air, SurvivalState())
        }
        helper.assertTrue(tank.damageValue < 100, "Supplied oxygen must recharge native EPP tanks away from Overworld")
        val overworld = player(helper).apply { tickCount = 10 }
        val homeTank = stack("oxygen_tank_epp_1").apply { damageValue = 100 }
        gear(overworld)[GearSlot.LEFT_TANK] = homeTank
        OxygenRules.tick(overworld, testEnvironment(breathable = true), Air.NONE, SurvivalState())
        helper.assertTrue(homeTank.damageValue < 100, "Overworld must recharge native EPP tanks without supplied oxygen")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun vacuumFoodRequiresAirExceptForSpaceFood(helper: GameTestHelper) {
        val player = player(helper)
        val apple = ItemStack(Items.APPLE)
        helper.assertTrue(PlantFoodRules.foodBlocked(player, apple, testEnvironment()), "Ordinary food must fail in vacuum")
        helper.assertFalse(PlantFoodRules.foodBlocked(player, stack("dehydrated_apple"), testEnvironment()), "Galacticraft food must remain usable in vacuum")
        withSource(BreathableSource { _, _ -> Air.BREATHABLE }) {
            helper.assertFalse(PlantFoodRules.foodBlocked(player, apple, testEnvironment()), "Sourced air must permit ordinary food")
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun cannedFoodDoublesItsFoodKeepsEffectsAndReturnsTheCanister(helper: GameTestHelper) {
        val player = player(helper)
        player.foodData.foodLevel = 0
        val canned = stack("canned_golden_apple")
        helper.assertFalse(PlantFoodRules.foodBlocked(player, canned, testEnvironment()), "Canned food must remain usable in vacuum")
        val left = canned.finishUsingItem(helper.level, player)
        helper.assertTrue(player.foodData.foodLevel == 8, "A canned golden apple must feed twice a golden apple")
        helper.assertTrue(player.hasEffect(MobEffects.ABSORPTION), "Canned food must keep the effects of its food")
        helper.assertTrue(left.`is`(BuiltInRegistries.ITEM.get(Foundation.id("tin_canister"))), "Eating canned food must return the tin canister")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun extremePlantsRequireConditionedAir(helper: GameTestHelper) {
        val pos = BlockPos(5, 2, 5)
        helper.setBlock(pos, Blocks.OAK_LEAVES)
        withSource(BreathableSource { _, _ -> Air.BREATHABLE }) {
            PlantFoodRules.decayPlant(helper.level, helper.absolutePos(pos), true)
        }
        helper.assertTrue(helper.getBlockState(pos).`is`(BuiltInRegistries.BLOCK.get(Foundation.id("dry_leaves"))),
            "Ordinary oxygen must not protect leaves in extreme temperatures")
        helper.setBlock(pos, Blocks.OAK_LEAVES)
        withSource(BreathableSource { _, _ -> Air.CONDITIONED }) {
            PlantFoodRules.decayPlant(helper.level, helper.absolutePos(pos), true)
        }
        helper.assertTrue(helper.getBlockState(pos).`is`(Blocks.OAK_LEAVES), "Conditioned oxygen must preserve leaves")
        helper.succeed()
    }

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
    fun thermalSlownessEndsWithTheCold(helper: GameTestHelper) {
        val player = player(helper).also { it.live(testEnvironment(temperature = -2f, breathable = true), 1000) }
        helper.assertTrue(player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "A frozen player must be slowed")
        player.live(testEnvironment(breathable = true), 1)
        helper.assertFalse(player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Slowness must end as soon as the cold does")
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
    fun galaxySpaceCancelsRadiationForNonAndroidPlayers(helper: GameTestHelper) {
        val sunny = testEnvironment(breathable = true, radiation = true)
        val exposed = irradiated(helper).also { it.live(sunny, 20) }
        helper.assertFalse(exposed.hasEffect(SurvivalFeature.radiation), "GalaxySpace cancels radiation exposure for non-android players")
        helper.assertTrue(exposed.getData(SurvivalFeature.state).radiation == 56, "Cancelled exposure must leave radiation level unchanged")
        val suited = irradiated(helper)
        listOf(EquipmentSlot.HEAD to "space_suit_light_head", EquipmentSlot.CHEST to "space_suit_light_chestplate",
            EquipmentSlot.LEGS to "space_suit_light_leggings", EquipmentSlot.FEET to "space_suit_light_feet",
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

    private fun stack(id: String) = ItemStack(BuiltInRegistries.ITEM.get(Foundation.id(id)))
}
