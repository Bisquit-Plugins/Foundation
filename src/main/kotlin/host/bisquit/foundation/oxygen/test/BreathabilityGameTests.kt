package host.bisquit.foundation.oxygen.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.oxygen.Air
import host.bisquit.foundation.oxygen.Breathability
import host.bisquit.foundation.oxygen.BreathableSource
import host.bisquit.foundation.space.Atmosphere
import host.bisquit.foundation.space.Environment
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate

/** Conditions for rule tests, so they need no planet dimension. Defaults are an airless, Overworld-like body. */
fun testEnvironment(
    temperature: Float = 0f,
    breathable: Boolean = false,
    radiation: Boolean = false,
    pressure: Float = 0f,
    corrosive: Boolean = false,
) = Environment(
    gravity = 1f, arrowGravity = 1f, zeroGravity = false, fallDamage = 1f, dayLength = 24000, retrograde = false,
    temperature = temperature, thermalSwing = 0f, solarEnergy = 1f, radiation = radiation, waterPressure = 0f,
    meteorFrequency = 0f, atmosphere = Atmosphere(listOf(), breathable, pressure, corrosive, false, 0f, 0f),
)

/** Runs [block] with [source] registered, so a test never leaks its source into other tests. */
fun <T> withSource(source: BreathableSource, block: () -> T): T {
    Breathability.register(source)
    try {
        return block()
    } finally {
        Breathability.unregister(source)
    }
}

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object BreathabilityGameTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun registeredSourceMakesVacuumBreathable(helper: GameTestHelper) {
        val vacuum = testEnvironment()
        val inside = helper.absoluteVec(Vec3(0.5, 1.5, 0.5))
        val outside = inside.add(0.0, 10.0, 0.0)
        val bubble = BreathableSource { level, pos -> if (level == helper.level && pos.distanceTo(inside) < 2) Air.CONDITIONED else Air.NONE }
        helper.assertFalse(Breathability.isBreathable(helper.level, inside, vacuum), "A vacuum must not be breathable")
        helper.assertTrue(Breathability.isBreathable(helper.level, inside, testEnvironment(breathable = true)), "A breathable atmosphere must be")
        withSource(bubble) {
            helper.assertTrue(Breathability.isBreathable(helper.level, inside, vacuum), "A source must make its air breathable")
            helper.assertTrue(Breathability.sourcedAir(helper.level, inside) == Air.CONDITIONED, "The best sourced air must be reported")
            helper.assertFalse(Breathability.isBreathable(helper.level, outside, vacuum), "A source must not reach past its own air")
        }
        helper.assertFalse(Breathability.isBreathable(helper.level, inside, vacuum), "An unregistered source must stop providing air")
        helper.succeed()
    }
}
