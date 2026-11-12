package host.bisquit.foundation.miner.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import com.mojang.math.Axis
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.miner.AstroMiner
import host.bisquit.foundation.miner.MinerState
import host.bisquit.foundation.world.asteroids.FieldNoise
import net.minecraft.client.renderer.LightTexture
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.culling.Frustum
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.core.Direction
import net.minecraft.resources.ResourceLocation
import net.minecraft.util.Mth
import net.minecraft.world.phys.Vec3
import java.util.Random

internal class MinerRenderer(context: EntityRendererProvider.Context) : EntityRenderer<AstroMiner>(context) {
    private val random = Random()
    private val wobble = List(6) { FieldNoise(random.nextLong()) }

    init { shadowRadius = 2f }

    override fun render(miner: AstroMiner, entityYaw: Float, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int) {
        val state = miner.displayState
        val active = state.id > MinerState.ATBASE.id
        val time = miner.tickCount + partialTick
        val yaw = Mth.lerp(partialTick, miner.yRotO, miner.yRot)
        val pitch = Mth.lerp(partialTick, miner.xRotO, miner.xRot)
        val model = if (active) "astro_miner_full" else "astro_miner_full_off"
        pose.pushPose()
        pose.translate(0f, 1.4f, 0f)
        pose.mulPose(Axis.YP.rotationDegrees(yaw + 180f))
        if (pitch != 0f) {
            pose.translate(-0.65f, -0.65f, 0f)
            pose.mulPose(Axis.XP.rotationDegrees(pitch / 4))
            pose.translate(0.65f, 0.65f, 0f)
        }
        pose.translate(0f, -0.42f, 0.28f)
        pose.scale(0.0495f, 0.0495f, 0.0495f)
        if (active) pose.translate(noise(0, time, 0.5f, 0.1f), noise(1, time, 0.6f, 0.15f), noise(2, time, 0.1f, 0.04f))
        MinerModels.draw(model, "Hull", pose, buffers, light)
        MinerModels.draw(model, "Lasers_Main_Laser_Base", pose, buffers, light)
        renderLaserModel(model, miner.retraction, pose, buffers, light)
        val brightness = (Mth.sin(time / 4) + 1) / 4 + 0.5f
        MinerModels.draw(model, "HoverPad", pose, buffers, if (active) LightTexture.FULL_BRIGHT else light, if (active) brightness else 1f)
        if (active) MinerModels.draw(model, "Glow", pose, buffers, LightTexture.FULL_BRIGHT, brightness, 0.6f)
        if (active && state != MinerState.DOCKING) scan(miner, pose, buffers)
        pose.popPose()
        if (active && state != MinerState.DOCKING) lasers(miner, pose, buffers, yaw, pitch)
        super.render(miner, entityYaw, partialTick, pose, buffers, light)
    }

    private fun noise(axis: Int, time: Float, amplitude: Float, jitter: Float): Float {
        fun octave(index: Int, frequency: Float, strength: Float) =
            wobble[index].gradient(time, 0f, frequency, 0f, strength) + wobble[index].gradient(time * 2, 0f, frequency, 0f, strength)
        return octave(axis, 0.025f, amplitude) + octave(axis + 3, 0.8f, jitter)
    }

    private fun renderLaserModel(model: String, retraction: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int) {
        val amount = (retraction / 0.8f).coerceAtMost(1f)
        val guard = ((retraction - 0.6f) / 0.4f * 1.875f).coerceAtLeast(0f)
        var z = amount * 5
        val y = z.coerceAtMost(0.938f)
        if (z > y) z = (z - y) * 2.5f + y
        pose.pushPose()
        pose.translate(0f, y, z)
        MinerModels.draw(model, "Main_Laser_Front", pose, buffers, light)
        if (y == 0.938f) pose.translate(0f, 0f, -z + 0.938f)
        MinerModels.draw(model, "Main_Laser_Center", pose, buffers, light)
        pose.popPose()
        pose.pushPose()
        pose.translate(guard, 0f, 0f)
        MinerModels.draw(model, "Main_Laser_Left_Guard", pose, buffers, light)
        pose.translate(-2 * guard + 8.75f, 0f, 0f)
        MinerModels.draw(model, "Main_Laser_Left_Guard", pose, buffers, light)
        pose.popPose()
    }

    private fun scan(miner: AstroMiner, pose: PoseStack, buffers: MultiBufferSource) {
        val progress = when (miner.facing) {
            Direction.DOWN -> miner.y % 2
            Direction.UP -> 1 - miner.y % 2
            Direction.NORTH -> miner.z % 2
            Direction.SOUTH -> 1 - miner.z % 2
            Direction.WEST -> miner.x % 2
            Direction.EAST -> 1 - miner.x % 2
        }.toFloat() / 0.06f
        val sweep = Mth.cos(progress * 0.012f * 6.283f) * 0.747f
        val angle = 0.69866f - sweep * sweep
        val endX = 38.77f * Mth.sin(angle)
        val endZ = 38.77f * Mth.cos(angle) + 20
        val consumer = buffers.getBuffer(MinerModels.effect(SCAN))
        for (side in listOf(-1f, 1f)) quad(consumer, pose, listOf(
            Vec3((side * 15.6f).toDouble(), -0.6, -20.0),
            Vec3((side * (15.6f + endX)).toDouble(), 32.0 - 0.6, -endZ.toDouble()),
            Vec3((side * (15.6f + endX)).toDouble(), -0.6 - 32, -endZ.toDouble()),
            Vec3((side * 15.6f).toDouble(), -0.7, -20.0),
        ), 0f, 0.6f, 1f, 0.2f)
    }

    private fun lasers(miner: AstroMiner, pose: PoseStack, buffers: MultiBufferSource, yaw: Float, pitch: Float) {
        val consumer = buffers.getBuffer(MinerModels.effect(SCAN))
        val yawRadians = yaw * Mth.DEG_TO_RAD
        val pitchRadians = pitch * Mth.DEG_TO_RAD / 4
        val emitter = Vec3((1.7f * Mth.sin(yawRadians) * Mth.cos(pitchRadians)).toDouble(),
            (0.4f + 1.7f * Mth.sin(pitchRadians)).toDouble(), (1.7f * Mth.cos(yawRadians) * Mth.cos(pitchRadians)).toDouble())
        for ((block, born) in miner.laserBlocks) {
            val age = miner.tickCount - born
            if (age > 19) continue
            pose.pushPose()
            pose.translate(block.x - miner.x, block.y - miner.y, block.z - miner.z)
            val alpha = if (age > 3) 0.016667f * (12 - (age - 8).coerceAtLeast(0)) else 0.2f
            glow(consumer, pose, alpha)
            if (age <= 3) {
                val start = emitter.add(miner.x - block.x, miner.y - block.y, miner.z - block.z)
                val end = when (miner.facing.axis) {
                    Direction.Axis.X -> Vec3(if (start.x < 0.5) -0.01 else 1.01, 0.5, 0.5)
                    Direction.Axis.Y -> Vec3(0.5, if (start.y < 0.5) -0.01 else 1.01, 0.5)
                    Direction.Axis.Z -> Vec3(0.5, 0.5, if (start.z < 0.5) -0.01 else 1.01)
                }
                beam(consumer, pose, start, end, miner.facing.axis)
            }
            pose.popPose()
        }
    }

    private fun glow(consumer: VertexConsumer, pose: PoseStack, alpha: Float) {
        val a = -0.01
        val b = 1.01
        for (axis in Direction.Axis.entries) for (side in listOf(a, b)) {
            val vertices = listOf(a to a, b to a, b to b, a to b).map { (u, v) -> when (axis) {
                Direction.Axis.X -> Vec3(side, u, v)
                Direction.Axis.Y -> Vec3(u, side, v)
                Direction.Axis.Z -> Vec3(u, v, side)
            } }
            quad(consumer, pose, vertices, 1f, 0.7f, 0.7f, alpha)
        }
    }

    private fun beam(consumer: VertexConsumer, pose: PoseStack, start: Vec3, end: Vec3, axis: Direction.Axis) {
        val corners = listOf(-1.0 to -1.0, 1.0 to -1.0, 1.0 to 1.0, -1.0 to 1.0)
        fun vertex(center: Vec3, corner: Pair<Double, Double>, size: Double) = center.add(when (axis) {
            Direction.Axis.X -> Vec3(0.0, corner.first * size, corner.second * size)
            Direction.Axis.Y -> Vec3(corner.first * size, 0.0, corner.second * size)
            Direction.Axis.Z -> Vec3(corner.first * size, corner.second * size, 0.0)
        })
        for (index in corners.indices) {
            val first = corners[index]
            val next = corners[(index + 1) % corners.size]
            quad(consumer, pose, listOf(vertex(start, first, 0.01), vertex(end, first, 0.12), vertex(end, next, 0.12), vertex(start, next, 0.01)),
                1f, 0.79f, 0.79f, 0.17f)
        }
    }

    private fun quad(consumer: VertexConsumer, pose: PoseStack, vertices: List<Vec3>, r: Float, g: Float, b: Float, alpha: Float) {
        vertices.forEachIndexed { index, vertex ->
            consumer.addVertex(pose.last(), vertex.x.toFloat(), vertex.y.toFloat(), vertex.z.toFloat())
                .setColor(r, g, b, alpha).setUv(if (index == 1 || index == 2) 1f else 0f, if (index >= 2) 1f else 0f)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose.last(), 0f, 1f, 0f)
        }
    }

    override fun getTextureLocation(miner: AstroMiner): ResourceLocation = Foundation.id("textures/block/astro_miner.png")

    override fun shouldRender(miner: AstroMiner, frustum: Frustum, x: Double, y: Double, z: Double) = miner.shouldRender(x, y, z)

    companion object {
        private val SCAN = Foundation.id("textures/misc/gradient.png")
    }
}
