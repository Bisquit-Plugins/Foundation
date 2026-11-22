package host.bisquit.foundation.cutscene.client

import com.mojang.blaze3d.platform.NativeImage
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.vehicle.client.VehicleObjModels
import host.bisquit.foundation.world.travel.client.TravelModels
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.LightTexture
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.resources.ResourceLocation
import org.joml.Vector3f
import java.util.Random
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sqrt

/** Minecraft's face light for a normal: 1 on top, 0.8 facing north or south, 0.6 east or west, 0.5 underneath. */
internal fun blockShade(x: Float, y: Float, z: Float) = z * z * (0.75f + 0.25f * z) + x * x * 0.6f + y * y * 0.8f

/** The four corners of each face of a unit cube, counterclockwise seen from outside, by outward direction. */
internal val CUBE_FACES = listOf(
    intArrayOf(0, 0, 1) to arrayOf(intArrayOf(0, 0, 1), intArrayOf(1, 0, 1), intArrayOf(1, 1, 1), intArrayOf(0, 1, 1)),
    intArrayOf(0, 0, -1) to arrayOf(intArrayOf(0, 1, 0), intArrayOf(1, 1, 0), intArrayOf(1, 0, 0), intArrayOf(0, 0, 0)),
    intArrayOf(1, 0, 0) to arrayOf(intArrayOf(1, 0, 0), intArrayOf(1, 1, 0), intArrayOf(1, 1, 1), intArrayOf(1, 0, 1)),
    intArrayOf(-1, 0, 0) to arrayOf(intArrayOf(0, 1, 0), intArrayOf(0, 0, 0), intArrayOf(0, 0, 1), intArrayOf(0, 1, 1)),
    intArrayOf(0, 1, 0) to arrayOf(intArrayOf(1, 1, 0), intArrayOf(0, 1, 0), intArrayOf(0, 1, 1), intArrayOf(1, 1, 1)),
    intArrayOf(0, -1, 0) to arrayOf(intArrayOf(0, 0, 0), intArrayOf(1, 0, 0), intArrayOf(1, 0, 1), intArrayOf(0, 0, 1)),
)

/** A cube of edge [size] centered on [center], each face its own shade of [r], [g], [b] when [shaded]. */
internal fun MeshBuilder.cube(center: Vector3f, size: Float, turn: org.joml.Matrix3f?, r: Float, g: Float, b: Float, a: Float, shaded: Boolean = false) {
    val corner = Vector3f()
    for ((normal, quad) in CUBE_FACES) {
        val shade = if (shaded) blockShade(normal[0].toFloat(), normal[1].toFloat(), normal[2].toFloat()) else 1f
        for (c in quad) {
            corner.set(c[0] - 0.5f, c[1] - 0.5f, c[2] - 0.5f).mul(size)
            turn?.transform(corner)
            vertex(corner.add(center), 0f, 0f, r * shade, g * shade, b * shade, a)
        }
    }
}

internal object Props {
    private fun image(path: String): NativeImage =
        Minecraft.getInstance().resourceManager.open(Foundation.id(path)).use { NativeImage.read(it) }

    /** RGB of an image pixel, 0 to 1. */
    private fun NativeImage.rgb(x: Int, y: Int): FloatArray {
        val abgr = getPixelRGBA(x, y)
        return floatArrayOf((abgr and 0xFF) / 255f, (abgr shr 8 and 0xFF) / 255f, (abgr shr 16 and 0xFF) / 255f)
    }

    /**
     * A ball of [voxels] blocks in radius scaled to [radius], each block painted with the pixel of a cube map strip
     * (six square faces -x, +x, -y, +y, -z, +z side by side) that it projects onto from the center.
     */
    fun voxelBall(texture: String, radius: Float, voxels: Int): Mesh {
        val image = image(texture)
        val face = image.height
        val size = voxels * 2
        val scale = radius / voxels
        fun solid(i: Int, j: Int, k: Int): Boolean {
            if (i !in 0 until size || j !in 0 until size || k !in 0 until size) return false
            val x = i - voxels + 0.5f
            val y = j - voxels + 0.5f
            val z = k - voxels + 0.5f
            return x * x + y * y + z * z <= voxels * voxels
        }
        val mesh = MeshBuilder()
        for (i in 0 until size) for (j in 0 until size) for (k in 0 until size) {
            if (!solid(i, j, k)) continue
            val c = floatArrayOf(i - voxels + 0.5f, j - voxels + 0.5f, k - voxels + 0.5f)
            val axis = (0..2).maxBy { abs(c[it]) }
            val side = if (c[axis] > 0) 1f else -1f
            val reach = abs(c[axis])
            val (u, v) = when (axis) {
                0 -> c[1] * side to -c[2]
                1 -> -c[0] * side to -c[2]
                else -> c[0] to -c[1] * side
            }
            val px = ((u / reach + 1) * face / 2).toInt().coerceAtMost(face - 1) + face * (2 * axis + if (side > 0) 1 else 0)
            val py = ((v / reach + 1) * face / 2).toInt().coerceAtMost(face - 1)
            val (r, g, b) = image.rgb(px, py)
            for ((normal, quad) in CUBE_FACES) {
                if (solid(i + normal[0], j + normal[1], k + normal[2])) continue
                val shade = blockShade(normal[0].toFloat(), normal[1].toFloat(), normal[2].toFloat())
                for (q in quad) mesh.vertex((i + q[0] - voxels) * scale, (j + q[1] - voxels) * scale, (k + q[2] - voxels) * scale,
                    0f, 0f, r * shade, g * shade, b * shade)
            }
        }
        image.close()
        return mesh.build()
    }

    /**
     * The top of a voxel Earth of [radius] in blocks of [voxel], centered on its pole: one column per pixel of
     * textures/cutscene/earth_ground.png (painted by tools/cinematics/earth_return.py for this patch), each standing
     * as high as the sphere at its center, with sides where a neighbour stands lower.
     */
    fun earthCap(radius: Float, voxel: Float): Mesh {
        val image = image("textures/cutscene/earth_ground.png")
        val count = image.width / 2
        val big = radius / voxel
        val tops = Array(image.width) { i ->
            IntArray(image.width) { j ->
                val x = i - count + 0.5f
                val y = j - count + 0.5f
                if (x * x + y * y < count * count) floor(sqrt(big * big - x * x - y * y)).toInt() else -1
            }
        }
        fun top(i: Int, j: Int) = if (i in tops.indices && j in tops.indices) tops[i][j] else -1
        val mesh = MeshBuilder()
        for (i in tops.indices) for (j in tops.indices) {
            val height = tops[i][j]
            if (height < 0) continue
            val (r, g, b) = image.rgb(i, j)
            for ((normal, quad) in CUBE_FACES) {
                if (normal[2] < 0) continue
                val drop = if (normal[2] > 0) 1 else height - maxOf(top(i + normal[0], j + normal[1]), height - 3)
                val shade = blockShade(normal[0].toFloat(), normal[1].toFloat(), normal[2].toFloat())
                for (k in 0 until drop) for (q in quad) {
                    val z = if (normal[2] > 0) height + q[2] else height - k + q[2]
                    mesh.vertex((i - count + q[0]) * voxel, (j - count + q[1]) * voxel, z * voxel, 0f, 0f, r * shade, g * shade, b * shade)
                }
            }
        }
        image.close()
        return mesh.build()
    }

    /** Square white stars of varied brightness, [distance] away in every direction. */
    fun stars(count: Int = 1600, distance: Float = 1000f, seed: Long = 7): Mesh {
        val random = Random(seed)
        val mesh = MeshBuilder()
        repeat(count) {
            val d = Vector3f(random.nextGaussian().toFloat(), random.nextGaussian().toFloat(), random.nextGaussian().toFloat()).normalize()
            val bright = 0.35f + random.nextFloat() * 0.75f
            val size = distance * (0.0011f + random.nextFloat() * 0.0011f)
            val side = Vector3f(d).cross(if (abs(d.z) < 0.9f) Vector3f(0f, 0f, 1f) else Vector3f(1f, 0f, 0f)).normalize(size)
            val up = Vector3f(d).cross(side).normalize(size)
            val center = Vector3f(d).mul(distance)
            for ((a, b) in listOf(-1f to -1f, 1f to -1f, 1f to 1f, -1f to 1f)) {
                mesh.vertex(Vector3f(center).add(Vector3f(side).mul(a)).add(Vector3f(up).mul(b)), 0f, 0f, bright, bright, bright)
            }
        }
        return mesh.build()
    }

    /** Collects model vertices drawn through vanilla renderers, as quads in the films' space (Minecraft x, -z, y). */
    private class Recorder(val mesh: MeshBuilder, val shaded: Boolean, val keep: (List<Vector3f>) -> Boolean = { true }) : VertexConsumer {
        private val corners = ArrayList<Vector3f>(4)
        private val uvs = ArrayList<Float>(8)
        private var normal = Vector3f()

        override fun addVertex(x: Float, y: Float, z: Float): VertexConsumer {
            corners += Vector3f(x, y, z)
            return this
        }

        override fun setColor(red: Int, green: Int, blue: Int, alpha: Int) = this
        override fun setUv1(u: Int, v: Int) = this
        override fun setUv2(u: Int, v: Int) = this

        override fun setUv(u: Float, v: Float): VertexConsumer {
            uvs += u
            uvs += v
            return this
        }

        override fun setNormal(x: Float, y: Float, z: Float): VertexConsumer {
            normal = Vector3f(x, -z, y)
            if (corners.size == 4) flush()
            return this
        }

        private fun flush() {
            if (keep(corners)) {
                val shade = if (shaded) blockShade(normal.x, normal.y, normal.z) else 1f
                corners.forEachIndexed { n, c -> mesh.vertex(c.x, -c.z, c.y, uvs[2 * n], uvs[2 * n + 1], shade, shade, shade) }
            }
            corners.clear()
            uvs.clear()
        }
    }

    private const val ROCKET = "rocket_tier_1"
    private val rocketTexture: ResourceLocation = Foundation.id("textures/model/$ROCKET.png")

    private fun obj(mesh: MeshBuilder, group: String, shaded: Boolean, keep: (List<Vector3f>) -> Boolean = { true }) {
        val recorder = Recorder(mesh, shaded, keep)
        VehicleObjModels.draw(ROCKET, group, PoseStack(), MultiBufferSource { recorder }, LightTexture.FULL_BRIGHT)
    }

    /** The tier 1 rocket standing on the origin, nose up: its body shaded, the burn and beacon glowing. */
    fun rocket(): Pair<Mesh, Mesh> {
        val body = MeshBuilder(rocketTexture)
        obj(body, "body", true)
        obj(body, "glass", true)
        val glow = MeshBuilder(rocketTexture)
        obj(glow, "burn", false)
        obj(glow, "beacon", false)
        return body.build() to glow.build()
    }

    /** Capsule slice of the rocket model, in blocks along its axis: from the heat shield to the top of the antenna can. */
    const val SHIELD = 52 / 16f
    const val CAN = 67 / 16f
    const val SHIELD_RADIUS = 0.58f

    /**
     * The tier 1 rocket's crew capsule: the slice of its body from the clamp ring's top to the antenna can, without
     * the escape tower, moved down so its heat shield sits on the origin with its nose up.
     */
    fun capsule(): Mesh {
        val raw = MeshBuilder(rocketTexture)
        obj(raw, "body", true) { corners ->
            corners.all { it.y in SHIELD - 0.005f..CAN + 0.005f && hypot(it.x, it.z) <= 0.64f }
        }
        val mesh = MeshBuilder(rocketTexture)
        raw.forEach { x, y, z, u, v, shade -> mesh.vertex(x, y, z - SHIELD, u, v, shade, shade, shade) }
        return mesh.build()
    }

    /** The lander's box model standing on its feet at the origin, as its renderer draws it. */
    fun lander(): Mesh {
        val raw = MeshBuilder(TravelModels.LANDER_TEXTURE)
        val model = Minecraft.getInstance().entityModels.bakeLayer(TravelModels.LANDER)
        val pose = PoseStack()
        pose.translate(0.0, 1.55, 0.0)
        pose.scale(-1f, -1f, 1f)
        model.render(pose, Recorder(raw, true), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY)
        var low = Float.MAX_VALUE
        raw.forEach { _, _, z, _, _, _ -> low = minOf(low, z) }
        val mesh = MeshBuilder(TravelModels.LANDER_TEXTURE)
        raw.forEach { x, y, z, u, v, shade -> mesh.vertex(x, y, z - low, u, v, shade, shade, shade) }
        return mesh.build()
    }
}
