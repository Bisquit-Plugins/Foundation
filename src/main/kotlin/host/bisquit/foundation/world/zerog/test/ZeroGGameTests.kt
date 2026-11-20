package host.bisquit.foundation.world.zerog.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.space.Atmosphere
import host.bisquit.foundation.space.Environment
import host.bisquit.foundation.world.zerog.Body
import host.bisquit.foundation.world.zerog.Controls
import host.bisquit.foundation.world.zerog.DRIFT_LIFT
import host.bisquit.foundation.world.zerog.DRIFT_LIMIT
import host.bisquit.foundation.world.zerog.DRIFT_THRUST
import host.bisquit.foundation.world.zerog.Freefall
import host.bisquit.foundation.world.zerog.PUSH_PER_TICK
import host.bisquit.foundation.world.zerog.Step
import host.bisquit.foundation.world.zerog.drift
import host.bisquit.foundation.world.zerog.entityFloats
import host.bisquit.foundation.world.zerog.floorUnder
import host.bisquit.foundation.world.zerog.reachesSurface
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.entity.EntityType
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object ZeroGGameTests {
    private const val ORBIT_GRAVITY = 0.005

    /** A player whom vanilla moves each tick by their [motion] with air drag, and [freefall] then corrects. */
    private class Sim(var motion: Vec3 = Vec3.ZERO) {
        val freefall = Freefall()

        fun tick(controls: Controls = Controls(), free: Boolean = true, body: Body = Body(false, 0f, 0f, gravity = ORBIT_GRAVITY)): Step {
            freefall.before(motion, body.onGround, standing = body.onGround)
            val vanilla = Vec3(motion.x * 0.91, motion.y * 0.98, motion.z * 0.91)
            return freefall.after(vanilla, controls, body, free).also { motion = it.motion }
        }
    }

    private val orbit = Environment(
        gravity = 0.0625f,
        arrowGravity = 0.1f,
        zeroGravity = true,
        fallDamage = 0.4f,
        dayLength = 24000,
        retrograde = false,
        temperature = 0f,
        thermalSwing = 0f,
        solarEnergy = 1f,
        radiation = false,
        waterPressure = 0f,
        meteorFrequency = 0f,
        atmosphere = Atmosphere(emptyList(), false, 0f, false, false, 0f, 0f),
    )

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun driftKeepsVelocityAndSurfacesDamp(helper: GameTestHelper) {
        val drifting = Vec3(0.1, 0.05, -0.2)
        val drifter = Sim(drifting)
        repeat(200) { drifter.tick() }
        close(helper, drifter.motion, drifting, "A weightless player must keep their velocity with no input")

        val step = Sim(drifting).tick(free = false)
        close(helper, step.motion, Vec3(0.1 * 0.91, 0.05 * 0.98 - ORBIT_GRAVITY * 0.98, -0.2 * 0.91),
            "Within reach of a surface, vanilla drag and the body's gravity apply")

        val fast = Sim(Vec3(0.69, 0.0, 0.0))
        repeat(20) { fast.tick(Controls(forward = 1f), body = Body(false, -90f, 0f)) }
        close(helper, fast.motion, Vec3(DRIFT_LIMIT, 0.0, 0.0), "Thrust must stop at the drift limit")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun thrustAndPushOff(helper: GameTestHelper) {
        close(helper, Sim().tick(Controls(forward = 1f), body = Body(false, 90f, 0f)).motion, Vec3(-DRIFT_THRUST, 0.0, 0.0),
            "Forward thrust must push along the heading")
        close(helper, Sim().tick(Controls(jump = true)).motion, Vec3(0.0, DRIFT_LIFT, 0.0), "Jump must lift a weightless player")
        close(helper, Sim().tick(Controls(sneak = true)).motion, Vec3(0.0, -DRIFT_LIFT, 0.0), "Sneak must lower a weightless player")

        val standing = Body(true, 0f, 0f, gravity = ORBIT_GRAVITY)
        val pushOff = Sim()
        repeat(10) {
            close(helper, pushOff.tick(Controls(jump = true), free = false, body = standing).motion, Vec3.ZERO,
                "Charging a push-off must hold the player still")
        }
        helper.assertTrue(pushOff.freefall.jumpTicks == 10, "Ten ticks of charge must be held")
        close(helper, pushOff.tick(free = false, body = standing).motion, Vec3(0.0, 10 * PUSH_PER_TICK - ORBIT_GRAVITY * 0.98, 0.0),
            "Releasing jump must push off by 0.0145 per tick of charge")

        val longCharge = Sim()
        repeat(40) { longCharge.tick(Controls(jump = true), free = false, body = standing) }
        helper.assertTrue(longCharge.freefall.jumpTicks == 25, "Charge must stop at 25 ticks")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun enteringAndLeavingFreefall(helper: GameTestHelper) {
        val stone = Blocks.STONE.defaultBlockState()
        val breathable = BuiltInRegistries.BLOCK.get(Foundation.id("breathable_air")).defaultBlockState()
        fun world(vararg blocks: Pair<BlockPos, BlockState>): (BlockPos) -> BlockState =
            blocks.toMap().let { map -> { pos: BlockPos -> map[pos] ?: Blocks.AIR.defaultBlockState() } }
        val player = AABB(0.2, 1.0, 0.2, 0.8, 2.8, 0.8)

        helper.assertTrue(!reachesSurface(player, 0f, world()), "Open vacuum offers nothing to hold")
        helper.assertTrue(reachesSurface(player, 0f, world(BlockPos(0, 1, 1) to stone)), "A block within 0.2 ahead is in reach")
        helper.assertTrue(!reachesSurface(player.move(0.0, 0.0, -0.1), 0f, world(BlockPos(0, 1, 1) to stone)),
            "A block 0.3 ahead is out of reach")
        helper.assertTrue(reachesSurface(player, 0f, world(BlockPos(0, 2, 0) to breathable)), "Breathable air counts as something to hold")
        val bright = BuiltInRegistries.BLOCK.get(Foundation.id("bright_air")).defaultBlockState()
        helper.assertTrue(!reachesSurface(player, 0f, world(BlockPos(0, 2, 0) to bright)), "Bright air does not stop player freefall")
        helper.assertTrue(!entityFloats(player, world(BlockPos(0, 2, 0) to bright)), "Bright air stops non-player freefall")

        val top = { _: BlockPos, _: BlockState -> 1.0 }
        helper.assertTrue(floorUnder(player, world(BlockPos(0, 0, 0) to stone), top) == 1.0, "Feet on a block stand")
        helper.assertTrue(floorUnder(player.move(0.0, 0.02, 0.0), world(BlockPos(0, 0, 0) to stone), top) == null, "Feet 0.02 above a block float")
        helper.assertTrue(floorUnder(player.move(0.6, 0.0, 0.0), world(BlockPos(0, 0, 0) to stone), top) == 1.0,
            "Feet hanging over the edge of a block, as sneaking allows, still stand")
        helper.assertTrue(floorUnder(player.move(0.2, 0.0, 0.0), world(BlockPos(1, 0, 0) to stone), top) == null,
            "Feet touching only the side of a block float")

        val freefall = Freefall()
        freefall.before(Vec3.ZERO, onGround = false, standing = false)
        helper.assertTrue(freefall.freefall(Controls()) { false }, "Away from everything a player is in freefall")
        helper.assertTrue(!freefall.freefall(Controls()) { true }, "Within reach of a surface a player is not")
        freefall.before(Vec3.ZERO, onGround = true, standing = true)
        helper.assertTrue(!freefall.freefall(Controls()) { false }, "Standing is not freefall")
        freefall.before(Vec3.ZERO, onGround = true, standing = false)
        helper.assertTrue(!freefall.freefall(Controls(jump = true)) { false }, "Jumping off the ground is not freefall yet")

        val lander = Sim(Vec3(0.0, -0.2, 0.0))
        lander.tick()
        lander.tick(free = false)
        helper.assertTrue(lander.freefall.landingTicks == 12,
            "Arriving at 0.2 a tick lands for 13 ticks, one already spent, got ${lander.freefall.landingTicks}")
        val hard = Sim(Vec3(0.0, -0.5, 0.0))
        hard.tick()
        hard.tick(free = false)
        helper.assertTrue(hard.freefall.landingTicks == 14 && hard.freefall.jumpTicks == 5, "A hard landing is capped at 15 ticks and charges a push-off")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun thingsFloatAwayFromSurfaces(helper: GameTestHelper) {
        val floating = helper.spawn(EntityType.ITEM, Vec3(8.0, 8.0, 8.0))
        floating.deltaMovement = Vec3(0.1 * 0.98, 0.0, 0.0)
        floating.setOnGround(false)
        drift(floating, orbit)
        close(helper, floating.deltaMovement, Vec3(0.1, 0.0, 0.0), "An item away from everything must keep its velocity")

        helper.setBlock(BlockPos(3, 5, 3), Blocks.STONE)
        val resting = helper.spawn(EntityType.ITEM, Vec3(3.5, 6.05, 3.5))
        resting.deltaMovement = Vec3(0.0, -0.005, 0.0)
        resting.setOnGround(false)
        drift(resting, orbit)
        close(helper, resting.deltaMovement, Vec3(0.0, -0.005, 0.0), "An item beside a block must keep the gravity already applied by vanilla")
        helper.succeed()
    }

    private fun close(helper: GameTestHelper, actual: Vec3, expected: Vec3, message: String) =
        helper.assertTrue(actual.distanceTo(expected) < 1e-7, "$message: expected $expected, got $actual")
}
