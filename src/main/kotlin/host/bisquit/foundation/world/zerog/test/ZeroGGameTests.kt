package host.bisquit.foundation.world.zerog.test

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.block.FacingBlock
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
import host.bisquit.foundation.world.zerog.SPIN_DOWN
import host.bisquit.foundation.world.zerog.SpinPart
import host.bisquit.foundation.world.zerog.SpinThrusterBlock
import host.bisquit.foundation.world.zerog.StationSpin
import host.bisquit.foundation.world.zerog.StationSpins
import host.bisquit.foundation.world.zerog.Step
import host.bisquit.foundation.world.zerog.Thrust
import host.bisquit.foundation.world.zerog.drift
import host.bisquit.foundation.world.zerog.entityFloats
import host.bisquit.foundation.world.zerog.floorUnder
import host.bisquit.foundation.world.zerog.reachesSurface
import host.bisquit.foundation.world.zerog.scanStructure
import host.bisquit.foundation.world.zerog.spinPart
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.nbt.CompoundTag
import net.minecraft.world.entity.EntityType
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate
import kotlin.math.abs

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
        helper.assertTrue(pushOff.freefall.jumpTicks == 10 && pushOff.freefall.crouches(false), "Ten ticks of charge must be held, crouching")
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

        helper.assertTrue(!reachesSurface(player, 0f, null, world()), "Open vacuum offers nothing to hold")
        helper.assertTrue(reachesSurface(player, 0f, null, world(BlockPos(0, 1, 1) to stone)), "A block within 0.2 ahead is in reach")
        helper.assertTrue(!reachesSurface(player.move(0.0, 0.0, -0.1), 0f, null, world(BlockPos(0, 1, 1) to stone)),
            "A block 0.3 ahead is out of reach")
        helper.assertTrue(reachesSurface(player, 0f, null, world(BlockPos(0, 2, 0) to breathable)), "Breathable air counts as something to hold")
        val bright = BuiltInRegistries.BLOCK.get(Foundation.id("bright_air")).defaultBlockState()
        helper.assertTrue(!reachesSurface(player, 0f, null, world(BlockPos(0, 2, 0) to bright)), "Bright air does not stop player freefall")
        helper.assertTrue(!entityFloats(player, world(BlockPos(0, 2, 0) to bright)), "Bright air stops non-player freefall")
        helper.assertTrue(!reachesSurface(player, 0f, AABB(100.0, 0.0, 100.0, 110.0, 10.0, 110.0), world(BlockPos(0, 1, 1) to stone)),
            "Nothing outside a station's extent is looked at")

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
        helper.assertTrue(hard.freefall.landingTicks == 14 && hard.freefall.jumpTicks == 5, "A hard landing is capped at 15 ticks and crouches")
        helper.succeed()
    }

    /** A 21 block beam of mass 5 along x through the origin, with two forward thrusters at its ends on opposite sides. */
    private val beam: Map<BlockPos, SpinPart> =
        (-10..10).associate { BlockPos(it, 0, 0) to SpinPart(5.0) } +
            mapOf(BlockPos(10, 0, 1) to SpinPart(0.1, Thrust.FORWARD), BlockPos(-10, 0, -1) to SpinPart(0.1, Thrust.FORWARD))

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun thrustersSpinAStation(helper: GameTestHelper) {
        val structure = scanStructure(BlockPos.ZERO, BlockPos.ZERO, beam::get).structure
        close(helper, structure.moment, 3820.05, "Moment of inertia about the centre of mass")
        val drive = structure.drive() ?: return helper.fail("A structure with thrusters must drive")
        close(helper, drive.target, 0.0025, "Two thrusters cap the spin at 0.0025 radians a tick")
        close(helper, drive.accel, 0.00026334407, "Torque over moment over 20")

        var spin = StationSpin().drivenBy(structure)
        repeat(9) { spin = spin.tick() ?: spin }
        helper.assertTrue(spin.omega < 0.0025 && spin.firing, "The ramp must still be firing after 9 ticks")
        spin = spin.tick() ?: spin
        close(helper, spin.omega, 0.0025, "The ramp must reach its target on the 10th tick")
        close(helper, spin.view.pull(spin.view.centreX + 10, spin.view.centreZ), Vec3(0.00025, 0.0, 0.0),
            "Artificial gravity 10 blocks out is r omega squared times 4, outward")

        val four = scanStructure(BlockPos.ZERO, BlockPos.ZERO,
            (beam + mapOf(BlockPos(10, 0, -1) to SpinPart(0.1, Thrust.FORWARD), BlockPos(-10, 0, 1) to SpinPart(0.1, Thrust.FORWARD)))::get).structure
        close(helper, four.drive()?.target ?: 0.0, 0.005, "Four thrusters allow 0.005 radians a tick")

        val bare = scanStructure(BlockPos.ZERO, BlockPos.ZERO, beam.mapValues { SpinPart(it.value.mass) }::get).structure
        var still = StationSpin().drivenBy(bare)
        repeat(100) { still = still.tick() ?: still }
        helper.assertTrue(still.omega == 0.0, "Without thrusters a station does not spin")
        helper.assertTrue(still.view.pull(10.0, 0.0) == Vec3.ZERO, "nor pull anything outward")

        var stopping = spin.drivenBy(structure.without(BlockPos(10, 0, 1)).without(BlockPos(-10, 0, -1)))
        close(helper, stopping.accel, SPIN_DOWN, "Without thrusters a station slows at the old rate")
        repeat(600) { stopping = stopping.tick() ?: stopping }
        helper.assertTrue(stopping.omega > 0, "Spinning down from 0.0025 takes 625 ticks")
        repeat(30) { stopping = stopping.tick() ?: stopping }
        helper.assertTrue(stopping.omega == 0.0, "Spinning down must stop at zero")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun spinSurvivesSaveAndLoad(helper: GameTestHelper) {
        val structure = scanStructure(BlockPos.ZERO, BlockPos(4096, 64, 2048), beam::get).structure
        val spin = StationSpin(structure, 0.001, 0.0025, 0.0002, true)
        val spins = StationSpins()
        spins[7] = spin
        val registries = helper.level.registryAccess()
        val loaded = StationSpins.load(spins.save(CompoundTag(), registries), registries)
        helper.assertTrue(loaded[7] == spin, "Spin state must come back unchanged, got ${loaded[7]}")
        helper.assertTrue(loaded[8] == null, "Other stations must have no spin")
        helper.assertTrue(loaded.changing() == listOf(7), "A loaded spin still heading for its target must keep ticking")
        loaded[7] = spin.copy(omega = spin.target, firing = false)
        helper.assertTrue(loaded.changing().isEmpty(), "A settled spin must stop ticking")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun blocksWeighAsTheyDid(helper: GameTestHelper) {
        val thruster = BuiltInRegistries.BLOCK.get(Foundation.id("spin_thruster")).defaultBlockState()
        helper.setBlock(BlockPos(2, 1, 2), Blocks.IRON_BLOCK)
        helper.setBlock(BlockPos(2, 1, 3), thruster.setValue(FacingBlock.FACING, Direction.SOUTH))
        helper.setBlock(BlockPos(4, 1, 2), Blocks.OAK_PLANKS)
        helper.setBlock(BlockPos(4, 1, 3), thruster.setValue(FacingBlock.FACING, Direction.SOUTH).setValue(SpinThrusterBlock.REVERSED, true))
        helper.setBlock(BlockPos(6, 1, 2), Blocks.REDSTONE_BLOCK)
        helper.setBlock(BlockPos(6, 1, 3), thruster.setValue(FacingBlock.FACING, Direction.SOUTH))
        helper.setBlock(BlockPos(8, 1, 2), Blocks.WATER)
        fun part(x: Int, z: Int) = spinPart(helper.level, helper.absolutePos(BlockPos(x, 1, z)))
        helper.assertTrue(part(2, 2) == SpinPart(5.0), "Iron weighs its hardness")
        helper.assertTrue(part(4, 2) == SpinPart(0.5), "Wood weighs a quarter of its hardness")
        helper.assertTrue(part(8, 2) == SpinPart(1.0), "Still water weighs 1")
        helper.assertTrue(part(2, 3)?.thrust == Thrust.FORWARD, "A thruster pushes forward")
        helper.assertTrue(part(4, 3)?.thrust == Thrust.REVERSE, "A turned thruster pushes the other way")
        helper.assertTrue(part(6, 3)?.let { it.thrust == null && abs(it.mass - 0.1) < 1e-6 } == true, "A powered thruster is only weight")
        helper.assertTrue(part(10, 10) == null, "Air is no part of a station")
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun thingsFloatAwayFromSurfaces(helper: GameTestHelper) {
        val floating = helper.spawn(EntityType.ITEM, Vec3(8.0, 8.0, 8.0))
        floating.deltaMovement = Vec3(0.1 * 0.98, 0.0, 0.0)
        floating.setOnGround(false)
        drift(floating, orbit, null)
        close(helper, floating.deltaMovement, Vec3(0.1, 0.0, 0.0), "An item away from everything must keep its velocity")

        helper.setBlock(BlockPos(3, 5, 3), Blocks.STONE)
        val resting = helper.spawn(EntityType.ITEM, Vec3(3.5, 6.05, 3.5))
        resting.deltaMovement = Vec3(0.0, -0.005, 0.0)
        resting.setOnGround(false)
        drift(resting, orbit, null)
        close(helper, resting.deltaMovement, Vec3(0.0, -0.005, 0.0), "An item beside a block must keep the gravity already applied by vanilla")
        helper.succeed()
    }

    private fun close(helper: GameTestHelper, actual: Double, expected: Double, message: String) =
        helper.assertTrue(abs(actual - expected) < 1e-7, "$message: expected $expected, got $actual")

    private fun close(helper: GameTestHelper, actual: Vec3, expected: Vec3, message: String) =
        helper.assertTrue(actual.distanceTo(expected) < 1e-7, "$message: expected $expected, got $actual")
}
