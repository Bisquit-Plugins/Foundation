package host.bisquit.foundation.cutscene.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.cutscene.Cutscene
import net.minecraft.resources.ResourceLocation
import org.joml.Matrix3f
import org.joml.Matrix4f
import org.joml.Quaternionf
import org.joml.Vector3f
import java.util.Random
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A cutscene drawn live: shots played one after another, each with its own scenery, camera and particles. The films
 * follow the Blender scenes in tools/cinematics shot for shot, in the same space (blocks, z up) and timings; their
 * soundtracks were mixed by those scripts and play as one sound, `cutscene.<id>`.
 */
internal abstract class Film : AutoCloseable {
    abstract val shots: List<Shot>
    val seconds get() = shots.sumOf { it.seconds.toDouble() }.toFloat()

    fun draw(stage: Stage, t: Float) {
        var start = 0f
        for (shot in shots) {
            if (t < start + shot.seconds || shot === shots.last()) {
                shot.draw(stage, t - start)
                return
            }
            start += shot.seconds
        }
    }

    /** The color laid over the frame at [t] for fades, as ARGB. */
    fun veil(t: Float): Int {
        var start = 0f
        for (shot in shots) {
            if (t < start + shot.seconds || shot === shots.last()) return shot.veil(t - start)
            start += shot.seconds
        }
        return 0
    }

    override fun close() = shots.forEach(Shot::close)

    companion object {
        fun of(cutscene: Cutscene) = when (cutscene) {
            Cutscene.MOON_FLIGHT -> MoonFlight()
            Cutscene.EARTH_RETURN -> EarthReturn()
        }
    }
}

internal abstract class Shot(val seconds: Float) : AutoCloseable {
    private val owned = mutableListOf<AutoCloseable>()

    protected fun <T : AutoCloseable> own(thing: T) = thing.also { owned += it }

    abstract fun draw(stage: Stage, t: Float)

    /** Fades in from [from] over [fadeIn] seconds and out to [to] over the last [fadeOut]. */
    protected fun fade(t: Float, fadeIn: Float, fadeOut: Float, from: Int = BLACK, to: Int = BLACK): Int = when {
        t < fadeIn -> tint(from, 1 - t / fadeIn)
        t > seconds - fadeOut -> tint(to, (t - seconds + fadeOut) / fadeOut)
        else -> 0
    }

    open fun veil(t: Float) = 0

    override fun close() = owned.forEach(AutoCloseable::close)

    companion object {
        const val BLACK = 0x000000
        const val WHITE = 0xFFFFFF
        private fun tint(rgb: Int, alpha: Float) = ((alpha.coerceIn(0f, 1f) * 255).toInt() shl 24) or rgb
    }
}

internal fun smooth(x: Float): Float {
    val c = x.coerceIn(0f, 1f)
    return c * c * c * (c * (c * 6 - 15) + 10)
}

internal fun ramp(t: Float, start: Float, end: Float) = smooth((t - start) / (end - start))

private fun radians(degrees: Float) = degrees * PI.toFloat() / 180

/** Blender's object transform: a location, then XYZ Euler angles in radians. */
private fun place(at: Vector3f, x: Float = 0f, y: Float = 0f, z: Float = 0f) = Matrix4f().translation(at).rotateZ(z).rotateY(y).rotateX(x)

/** The rotation turning +z toward [direction], then rolled [spin] radians around it. */
private fun aim(direction: Vector3f, spin: Float): Matrix3f {
    val d = Vector3f(direction).normalize()
    return Matrix3f().rotation(Quaternionf().rotationTo(0f, 0f, 1f, d.x, d.y, d.z)).rotateZ(spin)
}

private fun poisson(random: Random, mean: Float): Int {
    val limit = exp(-mean.toDouble())
    var product = random.nextDouble()
    var count = 0
    while (product > limit) {
        product *= random.nextDouble()
        count++
    }
    return count
}

private fun Random.uniform(low: Float, high: Float) = low + nextFloat() * (high - low)

/** Mixes [a] into [b] by [f] for each channel. */
private fun mix(a: FloatArray, b: FloatArray, f: Float) = FloatArray(a.size) { a[it] + (b[it] - a[it]) * f }

// ------------------------------------------------------------------------------------------------ the Moon flight

/** The first flight to the Moon: tools/cinematics/moon_flight.py. */
internal class MoonFlight : Film() {
    override val shots = listOf(Orbit(), Descent())

    /** Houston calls over the radio, the block Moon rises over the block Earth as the camera climbs, the tier 1 rocket burns past. */
    private class Orbit : Shot(20.5f) {
        private val stars = own(Props.stars())
        private val earth = own(Props.voxelBall("textures/cutscene/earth.png", EARTH_RADIUS, 16))
        private val moon = own(Props.voxelBall("textures/cutscene/moon.png", MOON_RADIUS, 16))
        private val rocket = Props.rocket().also { own(it.first); own(it.second) }
        private val puffs = own(Dynamic())
        private val end = camera(seconds)
        private val moonPitch = Math.toDegrees(atan2((MOON_CENTER.z - end.z).toDouble(), (MOON_CENTER.y - end.y).toDouble())).toFloat()
        private val start = Vector3f(end).add(-8f, -6f, -6f)
        private val finish = Vector3f(MOON_CENTER).sub(end).mul(0.62f).add(end).add(1.5f, 0f, -1f)
        private val heading = Vector3f(finish).sub(start).normalize()
        private val exhaust = Exhaust(ROCKET_START, seconds, ::nozzle, heading)

        private fun shipAt(t: Float): Vector3f {
            val fly = ((t - ROCKET_START) / (seconds - ROCKET_START)).coerceIn(0f, 1f)
            return Vector3f(start).lerp(finish, (exp(3f * fly) - 1) / (exp(3f) - 1))
        }

        private fun nozzle(t: Float) = shipAt(t).sub(Vector3f(heading).mul(0.4f))

        /** Where the camera rises so that the Earth's rim stands at the planned elevation as the Moon comes up. */
        private fun camera(t: Float): Vector3f {
            val y = 3f * t / 20.5f
            return Vector3f(0f, y, climbTo(through(RIM, t), y))
        }

        /** Camera jolt in degrees (pitch, roll, yaw) while the rocket roars past, strongest when it is closest. */
        private fun shake(t: Float, near: Float): FloatArray {
            if (t < ROCKET_START) return FloatArray(3)
            val strength = smooth((t - ROCKET_START) / 0.8f) * ((70f - near) / 58f).coerceIn(0f, 1f).pow(2)
            return FloatArray(3) { axis ->
                val wobble = SHAKE_WAVES[axis].sumOf { (f, p) -> sin(t * f + p).toDouble() }.toFloat() / 3
                strength * floatArrayOf(0.3f, 0.25f, 0.2f)[axis] * wobble
            }
        }

        override fun draw(stage: Stage, t: Float) {
            val eye = camera(t)
            val pitch = -2f + (moonPitch + 2f) * ramp(t, 5f, 17f)
            val jolt = shake(t, shipAt(t).distance(eye))
            stage.turn(eye, radians(90 + pitch + jolt[0]), radians(jolt[1]), radians(1.2f * (1 - ramp(t, 0f, 15f)) + jolt[2]))
            stage.lens(50f, 0.1f, 3000f)
            stage.sky(stars)
            stage.draw(earth, place(EARTH_CENTER, radians(-35f), 0f, radians(-28 + 22 * t / seconds)))
            stage.draw(moon, place(MOON_CENTER, z = radians(-20f)))
            val ship = Matrix4f().translation(shipAt(t)).mul(Matrix4f().set(aim(heading, 0.6f * t)))
            stage.draw(rocket.first, ship)
            stage.draw(rocket.second, ship)
            exhaust.draw(puffs.builder, t)
            stage.draw(puffs)
        }

        override fun veil(t: Float) = fade(t, 1.2f, 0.4f)
    }

    /** The lander dropping fast toward the block Moon, high above it, the camera riding above and behind. */
    private class Descent : Shot(5f) {
        private val stars = own(Props.stars())
        private val moon = own(Props.voxelBall("textures/cutscene/moon.png", 600f, 32))
        private val lander = own(Props.lander())

        override fun draw(stage: Stage, t: Float) {
            val craft = Vector3f(8f * t, 5f * t, 700 - 330 * (t / seconds).pow(1.4f))
            val angle = radians(-118 + 14 * t / seconds)
            stage.look(Vector3f(craft).add(9 * cos(angle), 9 * sin(angle), 17f), Vector3f(craft).add(0f, 0f, -2f), 0.03f * sin(t * 0.9f))
            stage.lens(62f, 0.5f, 30000f)
            stage.sky(stars)
            stage.draw(moon, place(Vector3f(0f, 0f, -600f), z = radians(15f)))
            stage.draw(lander, place(craft, 0.05f * sin(t * 1.7f), 0.04f * sin(t * 1.3f + 1), 0.4f + 0.05f * t))
        }

        override fun veil(t: Float) = fade(t, 0.15f, 1.2f)
    }

    /**
     * Block particles left behind the rocket's nozzle: each appears white hot, cools to orange, then to gray smoke
     * as it shrinks away. Born from [from] to [until] seconds, 48 a second, each living 22/24 s.
     */
    private class Exhaust(from: Float, until: Float, nozzle: (Float) -> Vector3f, heading: Vector3f) {
        private class Puff(val born: Float, val at: Vector3f, val velocity: Vector3f, val size: Float, val turn: Matrix3f)

        private val puffs = buildList {
            val random = Random(5)
            var t = from
            while (t < until) {
                val spread = Vector3f(random.uniform(-1f, 1f), random.uniform(-1f, 1f), random.uniform(-1f, 1f)).mul(0.35f)
                val velocity = Vector3f(heading).mul(-random.uniform(3f, 6f)).add(Vector3f(spread).mul(4f))
                val turn = Matrix3f().rotateXYZ(random.uniform(0f, 3f), random.uniform(0f, 3f), random.uniform(0f, 3f))
                add(Puff(t, nozzle(t).add(spread), velocity, 0.45f * random.uniform(0.7f, 1.3f), turn))
                t += 1f / 48
            }
        }

        fun draw(mesh: MeshBuilder, t: Float) {
            for (puff in puffs) {
                val age = t - puff.born
                if (age < 0 || age > LIFE) continue
                val f = age / LIFE
                val (color, glow) = stage(f)
                val size = puff.size * (1 + 1.5f * f) * (1 - f * f * f)
                mesh.cube(Vector3f(puff.velocity).mul(age).add(puff.at), size, puff.turn,
                    color[0] * (5 * glow + 0.6f), color[1] * (5 * glow + 0.6f), color[2] * (5 * glow + 0.6f), 1f)
            }
        }

        /** The color and glow at age fraction [f]: white hot, orange, then smoke. */
        private fun stage(f: Float): Pair<FloatArray, Float> {
            for (i in 0 until STAGES.size - 1) {
                val (f0, c0, g0) = STAGES[i]
                val (f1, c1, g1) = STAGES[i + 1]
                if (f <= f1) {
                    val x = (f - f0) / (f1 - f0)
                    return mix(c0, c1, x) to g0 + (g1 - g0) * x
                }
            }
            return STAGES.last().second to 0f
        }

        companion object {
            const val LIFE = 22f / 24
            val STAGES = listOf(
                Triple(0f, floatArrayOf(1f, 0.95f, 0.7f), 1f), Triple(0.2f, floatArrayOf(1f, 0.55f, 0.12f), 0.6f),
                Triple(0.55f, floatArrayOf(0.45f, 0.42f, 0.4f), 0f), Triple(1f, floatArrayOf(0.25f, 0.25f, 0.25f), 0f),
            )
        }
    }

    private companion object {
        val EARTH_CENTER = Vector3f(0f, 25f, -8f)
        const val EARTH_RADIUS = 12f
        val MOON_CENTER = Vector3f(0f, 250f, -4f)
        const val MOON_RADIUS = 30f
        const val ROCKET_START = 14.5f

        /** When the Earth's rim, seen from the camera, stands at each elevation in degrees. */
        val RIM = listOf(0f to 9.5f, 7.5f to 2f, 12.5f to -14f, 15.5f to -27f, 20.5f to -34f)
        val SHAKE_WAVES = listOf(
            listOf(47f to 0.3f, 71f to 2.1f, 113f to 4f), listOf(39f to 1.2f, 83f to 5.1f, 127f to 0.7f),
            listOf(53f to 3.3f, 97f to 1.9f, 139f to 2.8f),
        )

        /** A curve through (time, value) points that never overshoots or stops between them (monotone cubic). */
        fun through(points: List<Pair<Float, Float>>, t: Float): Float {
            val slopes = points.zipWithNext { (t0, v0), (t1, v1) -> (v1 - v0) / (t1 - t0) }
            val tangents = listOf(0f) + slopes.zipWithNext { a, b -> if (a * b <= 0) 0f else 2 / (1 / a + 1 / b) } + listOf(0f)
            if (t <= points.first().first) return points.first().second
            for (i in 0 until points.size - 1) {
                val (t0, v0) = points[i]
                val (t1, v1) = points[i + 1]
                if (t <= t1) {
                    val span = t1 - t0
                    val x = (t - t0) / span
                    return (2 * x * x * x - 3 * x * x + 1) * v0 + (x * x * x - 2 * x * x + x) * span * tangents[i] +
                        (-2 * x * x * x + 3 * x * x) * v1 + (x * x * x - x * x) * span * tangents[i + 1]
                }
            }
            return points.last().second
        }

        fun rimElevation(y: Float, z: Float): Float {
            val dy = EARTH_CENTER.y - y
            val dz = EARTH_CENTER.z - z
            return Math.toDegrees(atan2(dz, dy) + asin(EARTH_RADIUS / hypot(dy, dz)).toDouble()).toFloat()
        }

        /** The camera height at which the Earth's rim stands at [rim] degrees. */
        fun climbTo(rim: Float, y: Float): Float {
            var low = 0f
            var high = 60f
            repeat(40) {
                val mid = (low + high) / 2
                if (rimElevation(y, mid) > rim) low = mid else high = mid
            }
            return low
        }
    }
}

// ------------------------------------------------------------------------------------------------ the return to Earth

/** The crew capsule coming home through the atmosphere: tools/cinematics/earth_return.py. */
internal class EarthReturn : Film() {
    override val shots = listOf(Space(), Entry())

    /** The capsule falls away from the camera toward the Earth's rim, its shield starting to glow. */
    private class Space : Shot(7f) {
        private val stars = own(Props.stars())
        private val earth = own(Props.voxelBall("textures/cutscene/earth.png", 45f, 24))
        private val capsule = own(Props.capsule())
        private val heat = own(Dynamic())
        private val glow = own(Dynamic())
        private val start = Vector3f(1f, 6.5f, -1.3f)
        private val finish = Vector3f(-1.5f, 50f, -9.5f)
        private val direction = Vector3f(finish).sub(start)
        private val plasma = Plasma(3.8f, seconds, rate = 30f, size = 1.6f, seed = 3, ::craftAt, ::heatAt)

        private fun craftAt(t: Float) = Vector3f(start).lerp(finish, (t / seconds).coerceAtLeast(0f).pow(1.7f)) to
            aim(Vector3f(direction).negate(), 0.25f * t)

        private fun heatAt(t: Float) = 0.35f * ramp(t, 3.8f, seconds)

        override fun draw(stage: Stage, t: Float) {
            val (where, turn) = craftAt(t)
            val eye = Vector3f(0.4f, 3f, 0.3f).mul(t / seconds)
            stage.look(eye, Vector3f(where).lerp(Vector3f(0f, 45f, -14f), 0.55f - 0.15f * t / seconds), -0.02f)
            stage.lens(50f, 0.05f, 20000f)
            stage.sky(stars)
            stage.draw(earth, place(Vector3f(0f, 80f, -55f), radians(-35f), 0f, radians(-20 + 6 * t / seconds)))
            val craft = Matrix4f().translation(where).mul(Matrix4f().set(turn))
            stage.draw(capsule, craft)
            heatShield(heat.builder, heatAt(t) * 1.6f)
            stage.draw(heat, craft)
            plasma.draw(glow.builder, t)
            stage.draw(glow, blend = Blend.ADD)
        }

        override fun veil(t: Float) = fade(t, 1.2f, 0.25f, to = WHITE)
    }

    /** A close-up of the capsule tearing through the upper atmosphere, the Earth's curve sliding by far below. */
    private class Entry : Shot(7f) {
        private val stars = own(Props.stars())
        private val ground = own(Props.earthCap(RADIUS, 80f))
        private val capsule = own(Props.capsule())
        private val heat = own(Dynamic())
        private val glow = own(Dynamic())
        private val direction = Vector3f(1f, 0f, -0.22f)
        private val plasma = Plasma(-0.6f, seconds, rate = 34f, size = 1f, seed = 4, ::craftAt, ::heatAt)

        private fun craftAt(t: Float) = Vector3f() to aim(Vector3f(direction).negate(), 0.3f * t + 0.05f * sin(3.1f * t))

        private fun heatAt(t: Float) = 0.75f + 0.25f * ramp(t, 0f, 2.5f) + 0.08f * sin(7.3f * t) * sin(2.9f * t)

        override fun draw(stage: Stage, t: Float) {
            val turn = craftAt(t).second
            val center = turn.transform(Vector3f(0f, 0f, 0.45f))
            val angle = radians(-52 - 30 * t / seconds)
            val reach = 3.7f - 0.5f * t / seconds
            val jolt = 0.006f * min(1f, heatAt(t))
            val target = Vector3f(center).add(-0.55f, 0f, -0.1f).add(
                jolt * (sin(t * 61f) + sin(t * 97f + 1.3f)), jolt * (sin(t * 73f + 2.1f) + sin(t * 113f)),
                jolt * (sin(t * 67f + 0.7f) + sin(t * 89f + 2.9f)))
            stage.look(Vector3f(center).add(reach * cos(angle), reach * sin(angle), 1f), target, 0.004f * sin(t * 83f))
            stage.lens(46f, 20f, 60000f)
            stage.sky(stars)
            stage.draw(ground, Matrix4f().translation(0f, 0f, -RADIUS - 1200f).rotateY(-0.006f * t))
            stage.lens(46f, 0.05f, 200f)
            val craft = Matrix4f().set(turn)
            stage.draw(capsule, craft)
            heatShield(heat.builder, min(1f, heatAt(t)))
            stage.draw(heat, craft)
            plasma.draw(glow.builder, t)
            halo(glow.builder, stage, turn.transform(Vector3f(0f, 0f, -0.1f)), 1.5f, floatArrayOf(1f, 0.55f, 0.2f), 0.45f * min(1f, heatAt(t)))
            stage.draw(glow, blend = Blend.ADD)
        }

        override fun veil(t: Float) = fade(t, 0.3f, 1.2f, from = WHITE)

        private companion object {
            const val RADIUS = 30000f
        }
    }

    /**
     * Block plasma: glowing cubes born on a dome just ahead of the heat shield, swept out over its rim and shed
     * behind the capsule, cooling from white through orange to a fading red. [rate] cubes are born per 1/24 s at
     * full [heat]; [craft] gives the capsule's location and rotation at a time.
     */
    private class Plasma(
        from: Float, until: Float, rate: Float, private val size: Float, seed: Long,
        private val craft: (Float) -> Pair<Vector3f, Matrix3f>, heat: (Float) -> Float,
    ) {
        private class Cube(val born: Float, val life: Float, val spots: List<Vector3f>, val grain: Float)

        private val cubes = buildList {
            val random = Random(seed)
            val step = 1f / 120
            var t = from
            while (t < until) {
                repeat(poisson(random, rate * 24 * step * heat(t))) {
                    val angle = random.uniform(0f, 2 * PI.toFloat())
                    val reach = 0.75f * sqrt(random.nextFloat())
                    val out = Vector3f(cos(angle), sin(angle), 0f)
                    val dome = 1 - (reach / 0.75f).pow(2)
                    val spots = listOf(
                        Vector3f(out).mul(reach).add(0f, 0f, -0.08f - 0.2f * dome),
                        Vector3f(out).mul(random.uniform(0.66f, 0.8f)).add(0f, 0f, random.uniform(-0.02f, 0.12f)),
                        Vector3f(out).mul(random.uniform(0.85f, 1.7f)).add(0f, 0f, random.uniform(1.6f, 3.6f)),
                    )
                    add(Cube(t + random.nextFloat() * step, random.uniform(0.33f, 0.67f), spots, random.uniform(0.7f, 1.3f)))
                }
                t += step
            }
        }

        fun draw(mesh: MeshBuilder, t: Float) {
            val (_, turn) = craft(t)
            for (cube in cubes) {
                val f = (t - cube.born) / cube.life
                if (f < 0 || f > 1) continue
                val k = if (f < 0.3f) 0 else 1
                val x = if (k == 0) f / 0.3f else (f - 0.3f) / 0.7f
                // the first two keys ride with the capsule, the last stays where the capsule was at the second
                val (where0, turn0) = craft(cube.born + KEYS[k] * cube.life)
                val (where1, turn1) = craft(cube.born + KEYS[1] * cube.life)
                val p0 = turn0.transform(Vector3f(cube.spots[k])).add(where0)
                val p1 = turn1.transform(Vector3f(cube.spots[k + 1])).add(where1)
                val color = mix(COLORS[k], COLORS[k + 1], x)
                val scale = (SCALES[k] + (SCALES[k + 1] - SCALES[k]) * x) * size * cube.grain
                val strength = 2.2f * color[3] + 0.6f
                mesh.cube(p0.lerp(p1, x), scale, turn, color[0] * strength, color[1] * strength, color[2] * strength, color[3])
            }
        }

        private companion object {
            val KEYS = floatArrayOf(0f, 0.3f, 1f)
            val COLORS = listOf(floatArrayOf(1f, 0.86f, 0.55f, 1f), floatArrayOf(1f, 0.5f, 0.12f, 0.85f), floatArrayOf(0.85f, 0.2f, 0.06f, 0f))
            val SCALES = floatArrayOf(0.07f, 0.1f, 0.05f)
        }
    }

    private companion object {
        val SHIELD_COLD = floatArrayOf(0.11f, 0.1f, 0.1f, 0f)
        val SHIELD_HOT = floatArrayOf(1f, 0.5f, 0.16f, 0.6f)
        val SHIELD_GRAIN = FloatArray(400).also { grain -> Random(9).let { r -> for (i in grain.indices) grain[i] = 0.75f + 0.35f * r.nextFloat() } }

        /** The heat shield as a disc of pixels just under the capsule, glowing from cold to white hot with [heat]. */
        fun heatShield(mesh: MeshBuilder, heat: Float) {
            val color = mix(SHIELD_COLD, SHIELD_HOT, heat.coerceIn(0f, 1f))
            val strength = 5 * color[3] + 0.6f
            val cell = 0.07f
            val cells = (Props.SHIELD_RADIUS / cell).toInt() + 1
            for (i in -cells until cells) for (j in -cells until cells) {
                val x = (i + 0.5f) * cell
                val y = (j + 0.5f) * cell
                if (hypot(x, y) > Props.SHIELD_RADIUS) continue
                val grain = SHIELD_GRAIN[((i + cells) * 2 * cells + j + cells) % SHIELD_GRAIN.size] * strength
                for ((a, b) in listOf(0f to 0f, 1f to 0f, 1f to 1f, 0f to 1f)) {
                    mesh.vertex((i + a) * cell, (j + b) * cell, -0.012f, 0f, 0f, color[0] * grain, color[1] * grain, color[2] * grain)
                }
            }
        }

        /** A soft round glow facing the camera, for light the plasma throws around it. */
        fun halo(mesh: MeshBuilder, stage: Stage, center: Vector3f, radius: Float, color: FloatArray, alpha: Float) {
            val right = stage.right()
            val up = stage.up()
            val sides = 24
            for (n in 0 until sides) {
                val a0 = 2 * PI.toFloat() * n / sides
                val a1 = 2 * PI.toFloat() * (n + 1) / sides
                val p0 = Vector3f(center).add(Vector3f(right).mul(cos(a0) * radius)).add(Vector3f(up).mul(sin(a0) * radius))
                val p1 = Vector3f(center).add(Vector3f(right).mul(cos(a1) * radius)).add(Vector3f(up).mul(sin(a1) * radius))
                mesh.vertex(center, 0f, 0f, color[0], color[1], color[2], alpha)
                mesh.vertex(p0, 0f, 0f, color[0], color[1], color[2], 0f)
                mesh.vertex(p1, 0f, 0f, color[0], color[1], color[2], 0f)
                mesh.vertex(center, 0f, 0f, color[0], color[1], color[2], alpha)
            }
        }
    }
}

internal val Cutscene.sound: ResourceLocation get() = Foundation.id("cutscene.$id")

