package host.bisquit.foundation.sky.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.sky.Clouds
import host.bisquit.foundation.sky.SideSun
import host.bisquit.foundation.sky.SkyData
import host.bisquit.foundation.sky.Weather
import host.bisquit.foundation.space.celestialBodies
import net.minecraft.core.BlockPos
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.level.block.Blocks
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipFile
import kotlin.io.path.name

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object SkyGameTests {
    private val expected = setOf("moon", "mars", "venus", "mercury", "ceres", "pluto", "haumea", "phobos", "io",
        "europa", "ganymede", "callisto", "enceladus", "titan", "miranda", "triton", "asteroids", "kuiper_belt",
        "proxima_b", "barnarda_c", "barnarda_c1", "tauceti_f")

    @GameTest(template = "empty")
    @JvmStatic
    fun everyDimensionHasSkyData(helper: GameTestHelper) {
        helper.assertTrue(SkyData.profiles.keys == expected,
            "Sky profiles must cover all 22 bodies: missing ${expected - SkyData.profiles.keys}, extra ${SkyData.profiles.keys - expected}")
        val registry = helper.level.registryAccess().celestialBodies
        for (id in expected) helper.assertTrue(registry.containsKey(Foundation.id(id)), "Sky has no registered body $id")
        helper.succeed()
    }

    @GameTest(template = "empty")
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
            val registry = helper.level.registryAccess().celestialBodies
            for ((id, profile) in SkyData.profiles) if (profile.planetBelow) registry.get(Foundation.id(id))?.icon?.let(::add)
        }
        val missing = textures.filter { it.namespace == Foundation.ID &&
            SkyGameTests::class.java.getResource("/assets/${it.namespace}/${it.path}") == null }
        helper.assertTrue(missing.isEmpty(), "Sky textures missing from packaged resources: $missing")
        val vanilla = textures.filter { it.namespace == "minecraft" }
        val clientResources = generateSequence(Path.of("").toAbsolutePath()) { it.parent }
            .map { it.resolve("build/moddev/artifacts") }.filter(Files::isDirectory)
            .flatMap { directory -> Files.list(directory).use { files -> files.filter {
                it.name.endsWith("-client-extra-aka-minecraft-resources.jar") }.toList().asSequence() } }.firstOrNull()
        helper.assertTrue(clientResources != null, "Headless sky tests need Minecraft's generated client resource jar")
        if (clientResources != null) ZipFile(clientResources.toFile()).use { jar ->
            val absent = vanilla.filter { jar.getEntry("assets/${it.namespace}/${it.path}") == null }
            helper.assertTrue(absent.isEmpty(), "Sky textures missing from Minecraft's resource jar: $absent")
        }
        helper.succeed()
    }

    @GameTest(template = "empty")
    @JvmStatic
    fun everyDrawnBodyIsRegistered(helper: GameTestHelper) {
        val registry = helper.level.registryAccess().celestialBodies
        val missing = SkyData.profiles.flatMap { (id, profile) ->
            profile.images.mapNotNull { it.body }.filterNot { registry.containsKey(Foundation.id(it)) }.map { "$id -> $it" }
        }
        helper.assertTrue(missing.isEmpty(), "Sky images refer to unregistered celestial bodies: $missing")
        helper.succeed()
    }

    @GameTest(template = "empty")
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
