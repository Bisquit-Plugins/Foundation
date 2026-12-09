package host.bisquit.foundation.space.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.space.CelestialBodies
import host.bisquit.foundation.space.CelestialBody
import host.bisquit.foundation.space.CelestialBody.Kind
import host.bisquit.foundation.space.celestialBodies
import host.bisquit.foundation.space.celestialBody
import host.bisquit.foundation.space.forDimension
import host.bisquit.foundation.space.parentOf
import host.bisquit.foundation.core.test.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.resources.Identifier

object SpaceGameTests {
    @GameTest
    @JvmStatic
    fun bodyLookupStaysScopedToEachServerLevel(helper: GameTestHelper) {
        repeat(2) {
            for (level in helper.level.server.allLevels) {
                helper.assertTrue(level.celestialBody === level.registryAccess().celestialBodies.forDimension(level.dimension()),
                    "Changing levels must use that level's body, including dimensions without a body")
            }
        }
        helper.succeed()
    }

    private const val DIRECTORY = "foundation/celestial_body"

    private val allowedParents = mapOf(
        Kind.STAR to setOf(Kind.SYSTEM, Kind.STAR),
        Kind.PLANET to setOf(Kind.STAR),
        Kind.ASTEROID_BELT to setOf(Kind.STAR),
        Kind.MOON to setOf(Kind.PLANET),
        Kind.STATION to setOf(Kind.PLANET),
    )

    private fun GameTestHelper.bodies() = level.registryAccess().celestialBodies

    @GameTest
    @JvmStatic
    fun everyBodyFileLoads(helper: GameTestHelper) {
        val files = helper.level.server.resourceManager.listResources(DIRECTORY) { it.path.endsWith(".json") }.keys
            .map { Identifier.fromNamespaceAndPath(it.namespace, it.path.removePrefix("$DIRECTORY/").removeSuffix(".json")) }
            .toSet()
        val loaded = helper.bodies().keySet()
        helper.assertTrue(files.isNotEmpty() && files == loaded, "Body files not loaded: ${files - loaded}")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun everyParentResolvesToTheRightKind(helper: GameTestHelper) {
        val registry = helper.bodies()
        val broken = registry.entrySet().mapNotNull { (key, body) ->
            val parent = registry.parentOf(body)?.value()
            val ok = when (body.kind) {
                Kind.SYSTEM -> body.parent == null
                else -> parent != null && parent.kind in allowedParents.getValue(body.kind)
            }
            key.identifier().takeUnless { ok }
        }
        helper.assertTrue(broken.isEmpty(), "Bodies with a missing or wrong parent: $broken")
        val cyclic = registry.entrySet().filter { (_, body) ->
            generateSequence(body) { registry.parentOf(it)?.value() }.take(registry.size() + 1).count() > registry.size()
        }.map { it.key.identifier() }
        helper.assertTrue(cyclic.isEmpty(), "Bodies whose parents form a cycle: $cyclic")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun everyReachableBodyHasATier(helper: GameTestHelper) {
        val bodies = helper.bodies().entrySet().map { it.key.identifier() to it.value }
        val untiered = bodies.filter { (_, body) -> body.reachable && body.tier !in 1..Int.MAX_VALUE }.map { it.first }
        helper.assertTrue(untiered.isEmpty(), "Reachable bodies without a rocket tier: $untiered")
        helper.assertTrue(bodies.count { it.second.reachable } > 1, "No reachable bodies loaded")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun noTwoBodiesShareADimension(helper: GameTestHelper) {
        val shared = helper.bodies().entrySet()
            .groupBy({ it.value.destination?.dimension }, { it.key.identifier() })
            .filter { (dimension, bodies) -> dimension != null && bodies.size > 1 }
        helper.assertTrue(shared.isEmpty(), "Dimensions claimed by several bodies: $shared")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun namedBodiesExistAndTheOverworldIsFound(helper: GameTestHelper) {
        val registry = helper.bodies()
        val named = with(CelestialBodies) { listOf(SOL_SYSTEM, SUN, OVERWORLD, OVERWORLD_STATION, MOON, MARS, MARS_STATION, VENUS, VENUS_STATION, ASTEROIDS) }
        val missing = named.filterNot(registry::containsKey).map { it.identifier() }
        helper.assertTrue(missing.isEmpty(), "Named bodies missing from data: $missing")
        val overworld = helper.level.server.overworld().celestialBody
        helper.assertTrue(overworld?.`is`(CelestialBodies.OVERWORLD) == true, "The Overworld level maps to ${overworld?.key()}")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun everyBodyWithADayKeepsItsOwnClockOfThatLength(helper: GameTestHelper) {
        val wrong = helper.level.server.allLevels.filter { level ->
            val id = level.dimension().identifier()
            val length = level.celestialBody?.value()?.environment?.dayLength ?: 0L
            val type = level.dimensionType()
            val clock = type.defaultClock().orElse(null)
            id.namespace == Foundation.ID && length > 0 && (clock?.`is`(id) != true ||
                type.timelines().none { it.value().clock() == clock && it.value().periodTicks().orElse(0).toLong() == length })
        }.map { it.dimension().identifier() }
        helper.assertTrue(wrong.isEmpty(), "Dimensions without a clock of their own running the body's day: $wrong")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun everyIconExists(helper: GameTestHelper) {
        val missing = helper.bodies().mapNotNull(CelestialBody::icon)
            .filter { SpaceGameTests::class.java.getResource("/assets/${it.namespace}/${it.path}") == null }
        helper.assertTrue(missing.isEmpty(), "Missing body icons: $missing")
        helper.succeed()
    }
}
