package host.bisquit.foundation.sky.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.sky.Clouds
import host.bisquit.foundation.sky.SideSun
import host.bisquit.foundation.sky.SkyData
import host.bisquit.foundation.sky.Weather
import host.bisquit.foundation.space.celestialBodies
import net.minecraft.core.BlockPos
import host.bisquit.foundation.core.test.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.level.MoonPhase
import net.minecraft.world.level.block.Blocks

object SkyGameTests {
    private val expected = setOf("moon", "mars", "venus", "mercury", "ceres", "pluto", "haumea", "phobos", "io",
        "europa", "ganymede", "callisto", "enceladus", "titan", "miranda", "triton", "asteroids", "kuiper_belt",
        "proxima_b", "barnarda_c", "barnarda_c1", "tauceti_f")

    @GameTest
    @JvmStatic
    fun everyDimensionHasSkyData(helper: GameTestHelper) {
        helper.assertTrue(SkyData.profiles.keys == expected,
            "Sky profiles must cover all 22 bodies: missing ${expected - SkyData.profiles.keys}, extra ${SkyData.profiles.keys - expected}")
        val registry = helper.level.registryAccess().celestialBodies
        for (id in expected) helper.assertTrue(registry.containsKey(Foundation.id(id)), "Sky has no registered body $id")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun everySkyTextureExists(helper: GameTestHelper) {
        val textures = buildSet {
            for (profile in SkyData.profiles.values) {
                add(profile.sun.texture)
                addAll(profile.images.map { it.texture })
                if (profile.backgrounds) {
                    addAll(SkyData.backgrounds.map { it.texture })
                    addAll(SkyData.galaxy.map { it.texture })
                }
                if (profile.clouds != Clouds.NONE) add(SkyData.cloudTexture)
                when (profile.weather) {
                    Weather.DUST -> add(SkyData.dustTexture)
                    Weather.TITAN, Weather.VENUS -> add(SkyData.rainTexture)
                    else -> Unit
                }
            }
            add(SkyData.pumpkinSun)
            add(SkyData.overworld.sun.texture)
            MoonPhase.entries.forEach { add(SkyData.moonTexture(it)) }
            val registry = helper.level.registryAccess().celestialBodies
            for ((id, profile) in SkyData.profiles) if (profile.planetBelow) registry.getValue(Foundation.id(id))?.icon?.let(::add)
        }
        val hasVanillaAssets = SkyGameTests::class.java.getResource("/assets/minecraft/textures/environment/rain.png") != null
        val missing = textures.filter {
            (hasVanillaAssets || it.namespace != "minecraft") &&
                SkyGameTests::class.java.getResource("/assets/${it.namespace}/${it.path}") == null
        }
        helper.assertTrue(missing.isEmpty(), "Sky textures missing from the development classpath: $missing")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun everyDrawnBodyIsRegistered(helper: GameTestHelper) {
        val registry = helper.level.registryAccess().celestialBodies
        val missing = SkyData.profiles.flatMap { (id, profile) ->
            profile.images.mapNotNull { it.body }.filterNot { registry.containsKey(Foundation.id(it)) }.map { "$id -> $it" }
        }
        helper.assertTrue(missing.isEmpty(), "Sky images refer to unregistered celestial bodies: $missing")
        helper.succeed()
    }

    @GameTest
    @JvmStatic
    fun sideSunLightsOnlyAsteroidsAndIsBlockedByWalls(helper: GameTestHelper) {
        helper.assertTrue(SkyData.profiles.filterValues { it.sideSun }.keys == setOf("asteroids"), "Only the asteroid field has a side sun")
        helper.assertTrue(SideSun.shade(-1f, 0f) > SideSun.shade(0f, 0f) && SideSun.shade(0f, 0f) > SideSun.shade(1f, 0f),
            "West faces are brightest and east faces darkest")
        for (y in 1..2) helper.setBlock(BlockPos(4, y, 8), Blocks.STONE)
        helper.assertTrue(!SideSun.reaches(helper.level, helper.absolutePos(BlockPos(8, 1, 8))), "A two-block wall to the west shades a mob")
        helper.succeed()
    }
}
