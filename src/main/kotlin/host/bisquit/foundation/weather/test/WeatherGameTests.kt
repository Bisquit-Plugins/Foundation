package host.bisquit.foundation.weather.test

import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.util.RandomSource
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate
import net.neoforged.neoforge.network.connection.ConnectionType
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.oxygen.Air
import host.bisquit.foundation.oxygen.BreathableSource
import host.bisquit.foundation.oxygen.test.withSource
import host.bisquit.foundation.space.celestialBodies
import host.bisquit.foundation.weather.*
import io.netty.buffer.Unpooled

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object WeatherGameTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun weatherSnapshotRefreshesAfterStormChanges(helper: GameTestHelper) {
        val data = WeatherState()
        val initial = StormState(active = true, remaining = 20)
        data[WeatherKind.DUST_STORM] = initial
        val before = data.snapshot
        helper.assertTrue(data.snapshot === before, "Unchanged weather must reuse its snapshot")
        val next = initial.copy(remaining = 19)
        data[WeatherKind.DUST_STORM] = next
        helper.assertTrue(data.snapshot[WeatherKind.DUST_STORM] == next, "A timer change must invalidate the snapshot")
        helper.assertTrue(before[WeatherKind.DUST_STORM] == initial, "Previous snapshots must stay immutable")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun timersStartStopAndRepeatWithinTheirBounds(helper: GameTestHelper) {
        val random = RandomSource.create(78L)
        for (description in listOf(WeatherTable.dust, WeatherTable.frozen, WeatherTable.meteoric)) {
            var state = description.initialState(random)
            val initialClear = state.untilNext
            repeat(initialClear) {
                state = tickStorm(description, state, random)
                helper.assertFalse(state.active, "${description.kind} started before its initial clear period")
            }
            state = tickStorm(description, state, random)
            repeat(8) {
                helper.assertTrue(state.active && state.remaining in description.duration, "${description.kind} must start within its duration bounds")
                val duration = state.remaining
                repeat(duration - description.stopBoundary) { state = tickStorm(description, state, random) }
                helper.assertTrue(state.active, "${description.kind} stopped too early")
                state = tickStorm(description, state, random)
                helper.assertFalse(state.active, "${description.kind} must stop after its duration")
                helper.assertTrue(state.untilNext in description.clearDuration, "The next clear period must be 12000..179999 ticks")
                val clear = state.untilNext
                repeat(clear - description.startBoundary) { state = tickStorm(description, state, random) }
                helper.assertFalse(state.active, "Clear weather must last its entire timer")
                state = tickStorm(description, state, random)
            }
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun emptyDimensionsAndDisabledCyclesPauseTimers(helper: GameTestHelper) {
        val state = StormState(active = true, remaining = 123, untilNext = 67, intensity = .4f)
        val random = RandomSource.create(1L)
        helper.assertTrue(tickStorm(WeatherTable.dust, state, random, occupied = false) == state, "An empty dimension must pause")
        helper.assertTrue(tickStorm(WeatherTable.frozen, state, random, cycle = false) == state, "doWeatherCycle must pause")
        helper.assertTrue(weatherDamage(WeatherKind.DUST_STORM, state.active, 20, true, false, true, 1f) == .5f, "Pausing timers must not remove storm damage")
        val rain = tickStorm(WeatherTable.rain, state, random, cycle = false)
        helper.assertTrue(rain.remaining == state.remaining && rain.intensity > state.intensity,
            "Ordinary rain freezes its timer but keeps fading toward the current weather")
        val venus = tickStorm(WeatherTable.venusRain, state, random, cycle = false)
        helper.assertTrue(venus.remaining == state.remaining - 1, "Venus has an independent rain cycle")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun variableIntensitySettlesOnItsTarget(helper: GameTestHelper) {
        var state = StormState(active = true, remaining = 500, intensity = .3f, targetIntensity = .302f, targetRemaining = 100)
        repeat(3) { state = tickStorm(WeatherTable.venusRain, state, RandomSource.create(1L)) }
        helper.assertTrue(state.intensity == state.targetIntensity, "Intensity must stop on its target instead of stepping around it")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun saveLoadAndPayloadPreserveEveryTimer(helper: GameTestHelper) {
        val data = WeatherState()
        WeatherKind.entries.forEachIndexed { index, kind ->
            data[kind] = StormState(index % 2 == 0, 1234 + index, 9876 + index, .37f, .51f, 143)
        }
        val saved = data.save(CompoundTag(), helper.level.registryAccess())
        val restored = WeatherState.load(saved)
        helper.assertTrue(restored.snapshot == data.snapshot, "Saving must preserve all storm states and intensity timers")
        restored[WeatherKind.DUST_STORM] = StormState()
        helper.assertTrue(restored.snapshot != data.snapshot, "Dimension state must not share mutable maps")
        val buffer = RegistryFriendlyByteBuf(Unpooled.buffer(), helper.level.registryAccess(), ConnectionType.OTHER)
        try {
            val payload = WeatherPayload(Foundation.id("mars"), data.snapshot, false)
            WeatherPayload.CODEC.encode(buffer, payload)
            helper.assertTrue(WeatherPayload.CODEC.decode(buffer) == payload, "The client payload must preserve dimension and states")
        } finally {
            buffer.release()
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun dustHurtsOnlyExposedPlayersAtTheOldRate(helper: GameTestHelper) {
        val exposed = player(helper)
        applyWeatherEffects(exposed, WeatherKind.DUST_STORM, true, 20, true, true, 1f)
        helper.assertTrue(exposed.health == 19.5f, "Exposed players take 0.5 cactus damage every 20 ticks")
        helper.assertFalse(exposed.hasEffect(MobEffects.BLINDNESS) || exposed.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
            "Dust must not invent blindness or slowness")
        val sheltered = player(helper)
        applyWeatherEffects(sheltered, WeatherKind.DUST_STORM, true, 20, false, true, 1f)
        applyWeatherEffects(sheltered, WeatherKind.DUST_STORM, true, 19, true, true, 1f)
        applyWeatherEffects(sheltered, WeatherKind.DUST_STORM, true, 20, true, false, 1f)
        helper.assertTrue(sheltered.health == 20f, "Shelter, damage configuration and the 20 tick interval must be respected")
        helper.assertTrue(weatherDamage(WeatherKind.DUST_STORM, true, 20, true, false, true, 1f, undead = true) == 0f, "Undead do not take dust damage")
        helper.assertTrue(weatherDamage(WeatherKind.FROZEN_STORM, true, 20, true, false, true, 1f) == 0f, "Frozen storms have no direct damage")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY, skyAccess = true)
    @JvmStatic
    fun roofsAndSuppliedAirShelterPlayers(helper: GameTestHelper) {
        val player = player(helper)
        helper.assertTrue(weatherExposed(player), "Open sky must be exposed")
        helper.setBlock(BlockPos(4, 5, 4), Blocks.STONE)
        helper.assertFalse(weatherExposed(player), "A roof must provide shelter")
        helper.setBlock(BlockPos(4, 5, 4), Blocks.AIR)
        val source = BreathableSource { level, pos -> if (level === helper.level && pos.distanceTo(player.eyePosition) < .1) Air.BREATHABLE else Air.NONE }
        withSource(source) { helper.assertFalse(weatherExposed(player), "Supplied breathable air must provide shelter") }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun titanRainRespectsProtectiveArmorAndItsInterval(helper: GameTestHelper) {
        val bare = player(helper)
        applyWeatherEffects(bare, WeatherKind.ACID_RAIN, true, 15, true, true, 1f)
        helper.assertTrue(bare.health == 19.5f, "Titan rain must deal 0.5 damage every 15 ticks")
        val armored = player(helper)
        listOf(
            EquipmentSlot.HEAD to "space_suit_head", EquipmentSlot.CHEST to "space_suit_chestplate",
            EquipmentSlot.LEGS to "space_suit_leggings", EquipmentSlot.FEET to "space_suit_feet",
        ).forEach { (slot, id) -> armored.setItemSlot(slot, ItemStack(BuiltInRegistries.ITEM.get(Foundation.id(id)))) }
        applyWeatherEffects(armored, WeatherKind.ACID_RAIN, true, 15, true, true, 1f)
        helper.assertTrue(armored.health == 20f, "A complete protective suit must stop toxic rain")
        helper.assertTrue(weatherDamage(WeatherKind.DUST_STORM, true, 20, true, true, true, 1f) == .5f, "The suit must not prevent dust damage")
        armored.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY)
        applyWeatherEffects(armored, WeatherKind.ACID_RAIN, true, 15, true, true, 1f)
        helper.assertTrue(armored.health < 20f, "An incomplete suit must not stop toxic rain")
        helper.assertTrue(weatherDamage(WeatherKind.ACID_RAIN, true, 14, true, false, true, 1f) == 0f, "Toxic rain must wait for the 15 tick interval")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun meteoricRainRequestsMeteorsAtOneInTwelve(helper: GameTestHelper) {
        val random = RandomSource.create(631L)
        var meteors = 0
        var blocks = 0
        repeat(60000) {
            meteorRequest(true, random)?.let { request ->
                meteors++
                if (request.fallenBlock) blocks++
                helper.assertTrue(request.dx in -30..29 && request.dz in -30..29 && request.dy in 200..219, "Meteor spawn offsets must match meteoric rain")
                helper.assertTrue(request.motionX >= -.5 && request.motionX < .5 && request.motionZ >= -.5 && request.motionZ < .5 && request.size in 0..2,
                    "Meteor velocity and size must match meteoric rain")
            }
            helper.assertTrue(meteorRequest(false, random) == null && meteorRequest(true, random) { false } == null,
                "Inactive storms and ineligible players must never request meteors")
        }
        helper.assertTrue(meteors in 4700..5300, "Expected about 5000 meteors in 60000 ticks, got $meteors")
        helper.assertTrue(blocks in 120..280, "The <=3 roll must request fallen blocks about 4% of the time, got $blocks")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun eachToggleCommandStartsAndStopsItsStorm(helper: GameTestHelper) {
        val random = RandomSource.create(17L)
        for ((_, kind) in WeatherCommands.kinds) {
            val description = when (kind) {
                WeatherKind.DUST_STORM -> WeatherTable.dust
                WeatherKind.FROZEN_STORM -> WeatherTable.frozen
                else -> WeatherTable.meteoric
            }
            val data = WeatherState()
            WeatherCommands.toggle(data, kind, random)
            var state = requireNotNull(data[kind])
            repeat(2) { state = tickStorm(description, state, random) }
            helper.assertTrue(state.active, "$kind toggle must start the storm within two ticks")
            data[kind] = state
            WeatherCommands.toggle(data, kind, random)
            state = requireNotNull(data[kind])
            repeat(2) { state = tickStorm(description, state, random) }
            helper.assertFalse(state.active, "$kind toggle must stop the storm within two ticks")
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun weatherTableCoversBodiesAndLightningConditions(helper: GameTestHelper) {
        val bodies = helper.level.registryAccess().celestialBodies.keySet()
        helper.assertTrue(WeatherTable.bodies.keys == bodies,
            "Weather table and celestial registry disagree: ${bodies - WeatherTable.bodies.keys}, ${WeatherTable.bodies.keys - bodies}")
        helper.assertTrue(LightningFrequency.BARNARDA_C.denominator(1f, 0f) == 0, "Barnarda C requires thunder")
        helper.assertTrue(LightningFrequency.BARNARDA_C.denominator(1f, 1f) == 1000, "Barnarda C lightning frequency must be 10 * 100")
        helper.assertTrue(LightningFrequency.TAUCETI_F.denominator(1f, 0f) == 1000 && LightningFrequency.TAUCETI_F.denominator(1f, 1f) == 2000,
            "Tau Ceti F lightning must use the provider's rain and thunder frequencies")
        helper.assertTrue(lightningRequests(LightningFrequency.TAUCETI_F, 0f, 0f, RandomSource.create(5L)) == 0, "Clear weather must not create lightning")
        val random = RandomSource.create(54L)
        var rain = WeatherTable.venusRain.initialState(random)
        repeat(99) { rain = tickStorm(WeatherTable.venusRain, rain, random) }
        helper.assertFalse(rain.active, "Venus starts with 100 clear ticks")
        rain = tickStorm(WeatherTable.venusRain, rain, random)
        helper.assertTrue(rain.active && rain.remaining in 1000..4599 && rain.targetIntensity >= .15f && rain.targetIntensity < .6f,
            "Venus needs its own rain and intensity timers")
        helper.succeed()
    }

    private fun player(helper: GameTestHelper) = helper.makeMockPlayer(GameType.SURVIVAL).apply {
        val pos = helper.absoluteVec(Vec3(4.5, 1.0, 4.5))
        setPos(pos.x, pos.y, pos.z)
    }
}
