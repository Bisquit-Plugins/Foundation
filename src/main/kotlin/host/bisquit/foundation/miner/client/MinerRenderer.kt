package host.bisquit.foundation.miner.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import com.mojang.math.Axis
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.miner.AstroMiner
import host.bisquit.foundation.miner.MinerState
import host.bisquit.foundation.world.asteroids.FieldNoise
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.entity.state.EntityRenderState
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.util.LightCoordsUtil
import net.minecraft.util.Mth
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import java.util.Random
import kotlin.math.cos
import kotlin.math.sin

internal class MinerRenderState : EntityRenderState() {
    var minerState = MinerState.ATBASE
    var yaw = 0f
    var pitch = 0f
    var retraction = 1f
    var facing = Direction.NORTH

    /** Blocks the head mined in the last second, with how many ticks ago. */
    var lasers = emptyList<Pair<BlockPos, Int>>()
}

internal class MinerRenderer(context: EntityRendererProvider.Context) : EntityRenderer<AstroMiner, MinerRenderState>(context) {
    private val random = Random()
    private val wobble = List(6) { FieldNoise(random.nextLong()) }

    init { shadowRadius = 2f }

    override fun createRenderState() = MinerRenderState()

    override fun extractRenderState(miner: AstroMiner, state: MinerRenderState, partialTicks: Float) {
        super.extractRenderState(miner, state, partialTicks)
        state.minerState = miner.displayState
        state.yaw = Mth.lerp(partialTicks, miner.yRotO, miner.yRot)
        state.pitch = Mth.lerp(partialTicks, miner.xRotO, miner.xRot)
        state.retraction = miner.retraction
        state.facing = miner.facing
        state.lasers = miner.laserBlocks.map { (block, born) -> block to miner.tickCount - born }.filter { it.second <= 19 }
    }

    /** Covers the hull plus the scan fans and the lasers to blocks the head just mined. */
    override fun getBoundingBoxForCulling(miner: AstroMiner, partialTicks: Float): AABB = miner.boundingBox.inflate(5.0)

    override fun submit(state: MinerRenderState, pose: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        val active = state.minerState.id > MinerState.ATBASE.id
        val scanning = active && state.minerState != MinerState.DOCKING
        val time = state.ageInTicks
        val light = state.lightCoords
        val model = if (active) "astro_miner_full" else "astro_miner_full_off"
        pose.pushPose()
        pose.translate(0f, 1.4f, 0f)
        pose.rotateDegrees(Axis.YP, state.yaw + 180f)
        if (state.pitch != 0f) {
            pose.translate(-0.65f, -0.65f, 0f)
            pose.rotateDegrees(Axis.XP, state.pitch / 4)
            pose.translate(0.65f, 0.65f, 0f)
        }
        pose.translate(0f, -0.42f, 0.28f)
        pose.scale(0.0495f, 0.0495f, 0.0495f)
        if (active) pose.translate(noise(0, time, 0.5f, 0.1f), noise(1, time, 0.6f, 0.15f), noise(2, time, 0.1f, 0.04f))
        MinerModels.draw(model, "Hull", pose, collector, light)
        MinerModels.draw(model, "Lasers_Main_Laser_Base", pose, collector, light)
        laserModel(model, state.retraction, pose, collector, light)
        val brightness = (sin(time / 4) + 1) / 4 + 0.5f
        MinerModels.draw(model, "HoverPad", pose, collector, if (active) LightCoordsUtil.FULL_BRIGHT else light, if (active) brightness else 1f)
        if (active) MinerModels.draw(model, "Glow", pose, collector, LightCoordsUtil.FULL_BRIGHT, brightness, 0.6f)
        if (scanning) scan(state, pose, collector)
        pose.popPose()
        if (scanning) lasers(state, pose, collector)
        super.submit(state, pose, collector, camera)
    }

    private fun noise(axis: Int, time: Float, amplitude: Float, jitter: Float): Float {
        fun octave(index: Int, frequency: Float, strength: Float) =
            wobble[index].gradient(time, 0f, frequency, 0f, strength) + wobble[index].gradient(time * 2, 0f, frequency, 0f, strength)
        return octave(axis, 0.025f, amplitude) + octave(axis + 3, 0.8f, jitter)
    }

    private fun laserModel(model: String, retraction: Float, pose: PoseStack, collector: SubmitNodeCollector, light: Int) {
        val amount = (retraction / 0.8f).coerceAtMost(1f)
        val guard = ((retraction - 0.6f) / 0.4f * 1.875f).coerceAtLeast(0f)
        var z = amount * 5
        val y = z.coerceAtMost(0.938f)
        if (z > y) z = (z - y) * 2.5f + y
        pose.pushPose()
        pose.translate(0f, y, z)
        MinerModels.draw(model, "Main_Laser_Front", pose, collector, light)
        if (y == 0.938f) pose.translate(0f, 0f, -z + 0.938f)
        MinerModels.draw(model, "Main_Laser_Center", pose, collector, light)
        pose.popPose()
        pose.pushPose()
        pose.translate(guard, 0f, 0f)
        MinerModels.draw(model, "Main_Laser_Left_Guard", pose, collector, light)
        pose.translate(-2 * guard + 8.75f, 0f, 0f)
        MinerModels.draw(model, "Main_Laser_Left_Guard", pose, collector, light)
        pose.popPose()
    }

    private fun scan(state: MinerRenderState, pose: PoseStack, collector: SubmitNodeCollector) {
        val progress = when (state.facing) {
            Direction.DOWN -> state.y % 2
            Direction.UP -> 1 - state.y % 2
            Direction.NORTH -> state.z % 2
            Direction.SOUTH -> 1 - state.z % 2
            Direction.WEST -> state.x % 2
            Direction.EAST -> 1 - state.x % 2
        }.toFloat() / 0.06f
        val sweep = cos(progress * 0.012f * 6.283f) * 0.747f
        val angle = 0.69866f - sweep * sweep
        val endX = 38.77f * sin(angle)
        val endZ = 38.77f * cos(angle) + 20
        collector.submitCustomGeometry(pose, MinerModels.effect(SCAN)) { last, buffer ->
            for (side in listOf(-1f, 1f)) quad(buffer, last, listOf(
                Vec3((side * 15.6f).toDouble(), -0.6, -20.0),
                Vec3((side * (15.6f + endX)).toDouble(), 32.0 - 0.6, -endZ.toDouble()),
                Vec3((side * (15.6f + endX)).toDouble(), -0.6 - 32, -endZ.toDouble()),
                Vec3((side * 15.6f).toDouble(), -0.7, -20.0),
            ), 0f, 0.6f, 1f, 0.2f)
        }
    }

    private fun lasers(state: MinerRenderState, pose: PoseStack, collector: SubmitNodeCollector) {
        val yawRadians = state.yaw * Mth.DEG_TO_RAD
        val pitchRadians = state.pitch * Mth.DEG_TO_RAD / 4
        val emitter = Vec3((1.7f * sin(yawRadians) * cos(pitchRadians)).toDouble(),
            (0.4f + 1.7f * sin(pitchRadians)).toDouble(), (1.7f * cos(yawRadians) * cos(pitchRadians)).toDouble())
        for ((block, age) in state.lasers) {
            pose.pushPose()
            pose.translate(block.x - state.x, block.y - state.y, block.z - state.z)
            val alpha = if (age > 3) 0.016667f * (12 - (age - 8).coerceAtLeast(0)) else 0.2f
            collector.submitCustomGeometry(pose, MinerModels.effect(SCAN)) { last, buffer ->
                for (vertices in GLOW) quad(buffer, last, vertices, 1f, 0.7f, 0.7f, alpha)
                if (age <= 3) {
                    val start = emitter.add(state.x - block.x, state.y - block.y, state.z - block.z)
                    val end = when (state.facing.axis) {
                        Direction.Axis.X -> Vec3(if (start.x < 0.5) -0.01 else 1.01, 0.5, 0.5)
                        Direction.Axis.Y -> Vec3(0.5, if (start.y < 0.5) -0.01 else 1.01, 0.5)
                        Direction.Axis.Z -> Vec3(0.5, 0.5, if (start.z < 0.5) -0.01 else 1.01)
                    }
                    beam(buffer, last, start, end, state.facing.axis)
                }
            }
            pose.popPose()
        }
    }

    private fun beam(buffer: VertexConsumer, pose: PoseStack.Pose, start: Vec3, end: Vec3, axis: Direction.Axis) {
        fun vertex(center: Vec3, corner: Pair<Double, Double>, size: Double) = center.add(when (axis) {
            Direction.Axis.X -> Vec3(0.0, corner.first * size, corner.second * size)
            Direction.Axis.Y -> Vec3(corner.first * size, 0.0, corner.second * size)
            Direction.Axis.Z -> Vec3(corner.first * size, corner.second * size, 0.0)
        })
        for (index in CORNERS.indices) {
            val first = CORNERS[index]
            val next = CORNERS[(index + 1) % CORNERS.size]
            quad(buffer, pose, listOf(vertex(start, first, 0.01), vertex(end, first, 0.12), vertex(end, next, 0.12), vertex(start, next, 0.01)),
                1f, 0.79f, 0.79f, 0.17f)
        }
    }

    private fun quad(buffer: VertexConsumer, pose: PoseStack.Pose, vertices: List<Vec3>, r: Float, g: Float, b: Float, alpha: Float) {
        vertices.forEachIndexed { index, vertex ->
            buffer.addVertex(pose, vertex.x.toFloat(), vertex.y.toFloat(), vertex.z.toFloat())
                .setColor(r, g, b, alpha).setUv(if (index == 1 || index == 2) 1f else 0f, if (index >= 2) 1f else 0f)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0f, 1f, 0f)
        }
    }

    companion object {
        private val SCAN = Foundation.id("textures/misc/gradient.png")
        private val CORNERS = listOf(-1.0 to -1.0, 1.0 to -1.0, 1.0 to 1.0, -1.0 to 1.0)

        /** The six faces of the glow cube drawn around each freshly mined block. */
        private val GLOW = Direction.Axis.entries.flatMap { axis ->
            listOf(-0.01, 1.01).map { side ->
                listOf(-0.01 to -0.01, 1.01 to -0.01, 1.01 to 1.01, -0.01 to 1.01).map { (u, v) -> when (axis) {
                    Direction.Axis.X -> Vec3(side, u, v)
                    Direction.Axis.Y -> Vec3(u, side, v)
                    Direction.Axis.Z -> Vec3(u, v, side)
                } }
            }
        }
    }
}
