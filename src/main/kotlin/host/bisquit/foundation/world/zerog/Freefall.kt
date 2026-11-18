package host.bisquit.foundation.world.zerog

import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.oxygen.OxygenAirBlock
import net.minecraft.core.BlockPos
import net.minecraft.util.Mth
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.LiquidBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Thrust per tick from the forward key while weightless, and up or down from jump and sneak. */
val DRIFT_THRUST get() = 1.0 / if (AdminConfig.hardMode.get()) 600 else 200
val DRIFT_LIFT get() = if (AdminConfig.hardMode.get()) 0.002 else 0.0032

/** The fastest a weightless player moves along any one axis. */
val DRIFT_LIMIT get() = if (AdminConfig.hardMode.get()) 0.9 else 0.7

/** Ticks a push-off can be charged for, and the speed each tick adds. */
const val PUSH_CHARGE = 25
const val PUSH_PER_TICK = 0.0145

/** How fast the jump and sneak keys move a player along a wall they hold on to. */
const val CLIMB = 0.015

const val MAX_LANDING_TICKS = 15

/** The keys a player holds this tick, as read before the game acts on them. */
data class Controls(val forward: Float = 0f, val jump: Boolean = false, val sneak: Boolean = false)

/** The player as vanilla movement left them this tick. [gravity] is the body's pull on players next to a surface. */
data class Body(
    val onGround: Boolean,
    val yaw: Float,
    val pitch: Float,
    val creative: Boolean = false,
    val flying: Boolean = false,
    val gravity: Double = 0.0,
)

/** The motion to keep, an extra [move] to make on top of vanilla's, and whether to start flying (creative freefall). */
data class Step(val motion: Vec3, val move: Vec3 = Vec3.ZERO, val fly: Boolean = false)

/**
 * One player's weightless movement, kept between ticks by that player's own client. [before]
 * runs ahead of vanilla movement each tick and [after] behind it.
 *
 * Away from anything to hold on to the player is in freefall: they keep their velocity exactly, steer only with small
 * thrusts (forward along their heading, jump up, sneak down) and never go faster than [DRIFT_LIMIT]. Within reach of a
 * block, or standing on one, vanilla movement applies with the body's weak gravity: holding jump on the ground charges a
 * push-off released with the key, holding it against a wall climbs, and sneaking pulls down. Arriving at speed from
 * freefall plays a landing of up to [MAX_LANDING_TICKS] ticks.
 */
class Freefall {
    var inFreefall = false
        private set
    var jumpTicks = 0
        private set
    var landingTicks = 0
        private set
    private var wasInFreefall = false
    private var standing = false
    private var groundLast = false
    private var landingFrom = 0
    private var prevMotion = Vec3.ZERO
    private var downLast = 0.0
    private var downBefore = 0.0

    /** Records the player before vanilla moves them. [standing] is whether [floorUnder] found a floor. */
    fun before(motion: Vec3, onGround: Boolean, standing: Boolean) {
        wasInFreefall = inFreefall
        this.standing = standing
        downBefore = downLast
        downLast = motion.y
        prevMotion = motion
        groundLast = onGround
    }

    /** Not while standing, charging or starting a jump, nor with a surface in [reach]. */
    fun freefall(controls: Controls, reach: () -> Boolean) =
        !standing && jumpTicks == 0 && !(groundLast && controls.jump) && !reach()

    /**
     * Turns vanilla's [motion] into weightless motion. [push] is the kick spin gave a player it carried into a wall and
     * [pull] the station's artificial gravity, both zero off a spinning station.
     */
    fun after(motion: Vec3, controls: Controls, body: Body, freefall: Boolean, push: Vec3 = Vec3.ZERO, pull: Vec3 = Vec3.ZERO): Step {
        inFreefall = freefall
        val fallen = if (body.flying) motion else motion.subtract(0.0, body.gravity * 0.98, 0.0)
        val step = when {
            !freefall -> Step(surface(fallen, controls, body))
            body.creative -> Step(hover(undrag(fallen).add(push)), fly = true)
            else -> drift(undrag(fallen).add(push), controls, body)
        }.let { it.copy(motion = it.motion.add(pull)) }
        if (freefall) jumpTicks = 0 else land()
        if (landingTicks > 0) landingTicks--
        prevMotion = step.motion
        return step
    }

    /** Whether the player should crouch: through a landing after its first tick and while charging, never while weightless. */
    fun crouches(sneak: Boolean): Boolean {
        if (landingTicks > 0) {
            if (landingFrom == 0) landingFrom = landingTicks
            return landingTicks < landingFrom
        }
        landingFrom = 0
        return jumpTicks > 0 || !inFreefall && sneak
    }

    private fun undrag(motion: Vec3) = Vec3(motion.x / 0.91, motion.y / 0.98, motion.z / 0.91)

    /** Undoes what vanilla changed, applies thrust, and moves the difference. */
    private fun drift(motion: Vec3, controls: Controls, body: Body): Step {
        val change = motion.subtract(prevMotion)
        var y = motion.y
        var boost = 0.0
        var jetpack = false
        if (change.y < 0 && motion.y != 0.0) y = prevMotion.y
        else if (change.y > 0.01 && wasInFreefall) {
            if (change.x < 0.01 && change.z < 0.01) {
                val pitch = body.pitch * Mth.DEG_TO_RAD
                boost = change.y * cos(pitch) * 0.1
                y -= change.y * (1 + sin(pitch) / 5)
                jetpack = true
            } else y -= change.y / 2
        }
        val yaw = body.yaw * Mth.DEG_TO_RAD
        val thrust = controls.forward * DRIFT_THRUST + boost
        if (controls.sneak) y -= DRIFT_LIFT
        if (!jetpack && controls.jump) y += DRIFT_LIFT
        val drifting = Vec3(prevMotion.x - thrust * sin(yaw), y, prevMotion.z + thrust * cos(yaw)).limit(DRIFT_LIMIT, DRIFT_LIMIT)
        return Step(drifting, drifting.subtract(motion))
    }

    /** Creative freefall flies, at half vanilla's acceleration. */
    private fun hover(motion: Vec3) = motion.subtract(motion.subtract(prevMotion).scale(0.5)).limit(1.2, 0.7)

    private fun surface(motion: Vec3, controls: Controls, body: Body): Vec3 {
        val change = motion.y - prevMotion.y
        var y = motion.y
        when {
            controls.jump && (body.onGround || groundLast) && !body.creative -> {
                jumpTicks = min(jumpTicks + 1, PUSH_CHARGE)
                y -= change
            }
            controls.jump -> {
                y += CLIMB
                if (jumpTicks == 0) y -= change
            }
            jumpTicks > 0 -> {
                y += PUSH_PER_TICK * jumpTicks
                jumpTicks = 0
            }
            controls.sneak -> {
                if (!body.onGround) y -= CLIMB
                jumpTicks = 0
            }
        }
        return Vec3(motion.x, y, motion.z)
    }

    /** Arriving out of freefall faster than 0.008 down starts a landing, longer the faster; a hard one also crouches. */
    private fun land() {
        if (!wasInFreefall || downBefore >= -0.008) return
        landingTicks = 5 - (min(downBefore, downLast) * 40).toInt()
        if (landingTicks > MAX_LANDING_TICKS) {
            if (landingTicks > MAX_LANDING_TICKS + 4) jumpTicks = landingTicks - MAX_LANDING_TICKS - 5
            landingTicks = MAX_LANDING_TICKS
        }
    }
}

private fun Vec3.limit(horizontal: Double, vertical: Double) =
    Vec3(x.coerceIn(-horizontal, horizontal), y.coerceIn(-vertical, vertical), z.coerceIn(-horizontal, horizontal))

/** Hard vacuum: air that is not breathable. Anything else, a torch or oxygen, is something to hold on to. */
fun isVacuum(state: BlockState) = state.isAir && state.block !is OxygenAirBlock

/**
 * The top of the floor that feet at the bottom of [box] rest on: the highest block anywhere under the box whose top is
 * within 0.01 below them or sunk less than half a block into them, so a player hanging over an edge still stands. Liquids
 * and air hold nothing up. Null when nothing does.
 */
fun floorUnder(box: AABB, block: (BlockPos) -> BlockState, shapeTop: (BlockPos, BlockState) -> Double): Double? {
    val y = Mth.floor(box.minY - 0.01)
    val tops = (Mth.floor(box.minX)..Mth.floor(box.maxX - 1e-7)).flatMap { x ->
        (Mth.floor(box.minZ)..Mth.floor(box.maxZ - 1e-7)).mapNotNull { z ->
            val pos = BlockPos(x, y, z)
            val state = block(pos)
            if (state.isAir || state.block is LiquidBlock) null else (pos.y + shapeTop(pos, state)).takeIf { box.minY - it in -0.5..0.01 }
        }
    }
    return tops.maxOrNull()
}

/**
 * Whether anything but vacuum is within arm's reach of [box]: the box itself, stretched 0.2 along the sides selected
 * by [yaw]. On a station whose extent [station] is known, nothing outside it counts.
 */
fun reachesSurface(box: AABB, yaw: Float, station: AABB?, block: (BlockPos) -> BlockState): Boolean {
    val heading = (yaw % 360 + 360) % 360
    val reachZ = when {
        heading > 100f && heading < 260f -> -0.2
        heading < 80f || heading > 280f -> 0.2
        else -> 0.0
    }
    val reachX = when {
        heading > 190f && heading < 350f -> -0.2
        heading > 10f && heading < 170f -> 0.2
        else -> 0.0
    }
    val reach = box.expandTowards(reachX, 0.0, reachZ)
    if (station != null && !station.intersects(reach)) return false
    return BlockPos.betweenClosedStream(reach).anyMatch { !isVacuum(block(it)) }
}

/**
 * Freefall for things other than players: only ordinary air within 0.2 of their sides or 0.1
 * above and below. Bright air, like breathable air, stops their freefall.
 */
fun entityFloats(box: AABB, block: (BlockPos) -> BlockState): Boolean =
    BlockPos.betweenClosedStream(AABB(box.minX - 0.2, box.minY - 0.1, box.minZ - 0.2, box.maxX + 0.2, box.maxY + 0.1, box.maxZ + 0.2))
        .allMatch { pos -> block(pos).let { it.`is`(Blocks.AIR) || it.`is`(Blocks.CAVE_AIR) || it.`is`(Blocks.VOID_AIR) } }
