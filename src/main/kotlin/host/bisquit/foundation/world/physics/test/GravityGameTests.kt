package host.bisquit.foundation.world.physics.test

import com.mojang.brigadier.exceptions.CommandSyntaxException
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.test.AdminGameTests
import host.bisquit.foundation.space.Atmosphere
import host.bisquit.foundation.space.Environment
import host.bisquit.foundation.world.physics.AREA_GRAVITY_MODIFIER
import host.bisquit.foundation.world.physics.GRAVITY_MODIFIER
import host.bisquit.foundation.world.physics.GravityKind
import host.bisquit.foundation.world.physics.Physics
import host.bisquit.foundation.world.physics.applyGravity
import host.bisquit.foundation.world.physics.chickenHasAir
import host.bisquit.foundation.world.physics.fallDistance
import host.bisquit.foundation.world.physics.gravityMultiplier
import host.bisquit.foundation.world.physics.gravityScale
import host.bisquit.foundation.world.physics.livingGravityMultiplier
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.level.block.Blocks
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate
import kotlin.math.abs
import kotlin.math.ceil

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object GravityGameTests {
    private val moon = Environment(
        gravity = 0.225f,
        arrowGravity = 0.1f,
        zeroGravity = false,
        fallDamage = 0.18f,
        dayLength = 192000,
        retrograde = false,
        temperature = 0f,
        thermalSwing = 0f,
        solarEnergy = 1.4f,
        radiation = true,
        waterPressure = 0f,
        meteorFrequency = 5f,
        atmosphere = Atmosphere(emptyList(), false, 0f, false, false, 0f, 0.05f),
    )

    @GameTest(template = "empty")
    @JvmStatic
    fun moonGravityAndFallDistance(helper: GameTestHelper) {
        close(helper, 0.08 * gravityMultiplier(moon, GravityKind.LIVING), 0.018, "Living acceleration")
        close(helper, 0.04 * gravityMultiplier(moon, GravityKind.ITEM), 0.04 - 0.062 / 1.75, "Item acceleration")
        close(helper, 0.05 * gravityMultiplier(moon, GravityKind.ARROW), 0.005, "Arrow acceleration")
        close(helper, gravityMultiplier(moon, GravityKind.OTHER), 1.0, "Other entities must keep their gravity")
        close(helper, fallDistance(20f, moon).toDouble(), 3.6, "Scale fall distance before subtracting safe distance")
        helper.assertTrue(ceil(fallDistance(20f, moon) - 3f) == 1f, "A 20-block Moon fall must cause one damage before armor")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun zeroGravityRetainsNaturalAcceleration(helper: GameTestHelper) {
        val orbit = moon.copy(gravity = 0.0625f, zeroGravity = true)
        close(helper, gravityMultiplier(orbit, GravityKind.LIVING), 0.0625, "Freefall undoes drag without erasing provider gravity")
        close(helper, gravityMultiplier(orbit, GravityKind.ITEM), 0.05, "The item gravity curve retains its minimum")
        close(helper, gravityMultiplier(orbit, GravityKind.ARROW), 0.1, "Arrows retain their separate body value")
        close(helper, gravityMultiplier(orbit, GravityKind.OTHER), 1.0, "Other entities must keep vanilla gravity")
        close(helper, livingGravityMultiplier(orbit, chickenWithoutAir = true, armorOverride = 100), 1.0,
            "Chicken and armor exceptions still apply in orbit")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun vanillaGravityAndItemMinimum(helper: GameTestHelper) {
        val overworld = moon.copy(gravity = 1f, arrowGravity = 1f, fallDamage = 1f)
        for (kind in GravityKind.entries) {
            close(helper, gravityMultiplier(null, kind), 1.0, "No body must preserve $kind gravity")
            close(helper, gravityMultiplier(overworld, kind), 1.0, "Overworld must preserve $kind gravity")
        }
        close(helper, gravityScale(helper.level), 1.0, "Public scale must use the Overworld multiplier")
        close(helper, fallDistance(20f, null).toDouble(), 20.0, "No body must preserve fall distance")
        close(helper, 0.04 * gravityMultiplier(moon.copy(gravity = 0f), GravityKind.ITEM), 0.002,
            "Nonzero-gravity dimensions retain the old item minimum")
        close(helper, 0.04 * gravityMultiplier(moon.copy(gravity = 2f), GravityKind.ITEM), 0.04 + 0.08 / 1.75,
            "High gravity must increase item acceleration")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun livingExemptions(helper: GameTestHelper) {
        close(helper, livingGravityMultiplier(null, antiGravity = true), 0.0, "Anti-gravity outside celestial dimensions")
        close(helper, livingGravityMultiplier(moon, antiGravity = true), 0.225, "Body gravity precedes the anti-gravity marker")
        close(helper, livingGravityMultiplier(moon, chickenWithoutAir = true), 1.0, "Chickens without breathable air")
        close(helper, livingGravityMultiplier(moon), 0.225, "Chickens in breathable air follow body gravity")
        close(helper, livingGravityMultiplier(moon, armorOverride = 50), 0.6125, "Partial low-gravity armor override")
        close(helper, livingGravityMultiplier(moon.copy(gravity = 2f), armorOverride = 50), 1.5, "High-gravity armor override")
        close(helper, livingGravityMultiplier(moon, armorOverride = 150), 1.0, "Armor override is capped at 100 percent")
        close(helper, livingGravityMultiplier(moon, armorOverride = -50), 0.225, "Negative armor override is clamped")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun gravityCommandSwitchesEarthGravity(helper: GameTestHelper) {
        val player = AdminGameTests.mockPlayer(helper)
        val dispatcher = player.server.commands.dispatcher
        fun run(command: String, permission: Int = 2) =
            dispatcher.execute(command, player.createCommandSourceStack().withPermission(permission).withSuppressedOutput())
        val denied = try { run("gravity earth", permission = 0); false } catch (_: CommandSyntaxException) { true }
        helper.assertTrue(denied && !player.getData(Physics.earthGravity), "Non-operators must not change their gravity")
        run("gravity earth")
        helper.assertTrue(player.getData(Physics.earthGravity), "/gravity earth must keep Overworld gravity")
        run("gravity default")
        helper.assertTrue(!player.getData(Physics.earthGravity), "/gravity default must restore the body's gravity")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun livingModifierUpdatesAndRemoves(helper: GameTestHelper) {
        val zombie = helper.spawn(EntityType.ZOMBIE, 0, 1, 0)
        val attribute = requireNotNull(zombie.getAttribute(Attributes.GRAVITY))
        val original = attribute.value
        close(helper, original, 0.08, "Zombie base gravity")
        applyGravity(zombie, moon)
        applyGravity(zombie, moon)
        close(helper, attribute.value, 0.018, "Repeated application must not stack")
        helper.assertTrue(attribute.modifiers.count { it.id() == GRAVITY_MODIFIER } == 1, "Use one fixed modifier id")
        applyGravity(zombie, moon.copy(gravity = 0.275f))
        close(helper, attribute.value, 0.022, "Changing bodies must replace the modifier")
        applyGravity(zombie, moon.copy(zeroGravity = true))
        close(helper, attribute.value, 0.018, "Non-player freefall retains the provider's weak gravity")
        applyGravity(zombie, null)
        close(helper, attribute.value, original, "Leaving a body must restore gravity")
        helper.assertTrue(!attribute.hasModifier(GRAVITY_MODIFIER), "Leaving a body must remove the modifier")
        applyGravity(zombie, moon)
        applyGravity(zombie, moon.copy(gravity = 1f))
        close(helper, attribute.value, original, "Vanilla gravity must restore the original attribute")
        helper.assertTrue(!attribute.hasModifier(GRAVITY_MODIFIER), "Vanilla gravity must remove the modifier")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun gravityModuleOverridesZeroGravityWithoutResync(helper: GameTestHelper) {
        val zombie = helper.spawn(EntityType.ZOMBIE, 0, 1, 0)
        val attribute = requireNotNull(zombie.getAttribute(Attributes.GRAVITY))
        val weightless = moon.copy(gravity = 0f)
        applyGravity(zombie, weightless)
        close(helper, attribute.value, 0.0, "A zero-gravity body removes gravity")
        applyGravity(zombie, weightless, area = 0.05)
        close(helper, attribute.value, 0.05, "A gravity module adds its acceleration to the body's zero gravity")
        zombie.attributes.attributesToSync.clear()
        applyGravity(zombie, weightless, area = 0.05)
        helper.assertFalse(attribute in zombie.attributes.attributesToSync, "Unchanged gravity must not resync the attribute")
        applyGravity(zombie, weightless)
        close(helper, attribute.value, 0.0, "Leaving the module must restore the body's zero gravity")
        helper.assertFalse(attribute.hasModifier(AREA_GRAVITY_MODIFIER), "Leaving the module must remove its modifier")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun chickenOxygenReachesThroughPermeableBlocks(helper: GameTestHelper) {
        val chicken = helper.spawn(EntityType.CHICKEN, 8, 2, 8)
        helper.setBlock(BlockPos(8, 2, 8), Blocks.COBWEB)
        helper.setBlock(BlockPos(9, 2, 8), BuiltInRegistries.BLOCK.get(Foundation.id("breathable_air")))
        helper.assertTrue(chickenHasAir(chicken), "Oxygen must reach a chicken through its permeable block")
        applyGravity(chicken, moon.copy(zeroGravity = true), chickenHasAir(chicken))
        close(helper, chicken.getAttributeValue(Attributes.GRAVITY), 0.018, "Supplied oxygen preserves weak gravity even in zero-g")
        helper.setBlock(BlockPos(8, 2, 8), Blocks.GLASS)
        helper.assertFalse(chickenHasAir(chicken), "Solid glass must block contact with adjacent oxygen")
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun itemGravityMixinIsApplied(helper: GameTestHelper) {
        helper.assertTrue(Entity::class.java.declaredMethods.any { it.name.endsWith("foundation\$gravity") },
            "Entity must contain the injected gravity handler")
        val item = ItemEntity(EntityType.ITEM, helper.level)
        close(helper, item.gravity, 0.04, "The mixin must preserve vanilla item gravity in the Overworld")
        item.setNoGravity(true)
        close(helper, item.gravity, 0.0, "The mixin must preserve vanilla no-gravity entities")
        helper.succeed()
    }

    private fun close(helper: GameTestHelper, actual: Double, expected: Double, message: String) {
        helper.assertTrue(abs(actual - expected) < 0.000001, "$message: expected $expected, got $actual")
    }
}
