package host.bisquit.foundation.beam.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.beam.BeamNode
import host.bisquit.foundation.beam.LaserTurret
import host.bisquit.foundation.beam.ReceiverMode
import host.bisquit.foundation.beam.Telepad
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.LightTexture
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.block.model.BakedQuad
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer
import net.minecraft.client.resources.model.BakedModel
import net.minecraft.core.Direction
import net.minecraft.world.inventory.InventoryMenu
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.minecraft.util.RandomSource
import org.joml.Quaternionf
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.pow
import kotlin.math.sign
import java.util.WeakHashMap

/** Quads of each named model, refetched when a resource reload replaces the model. */
private val quadCache = HashMap<String, Pair<BakedModel, List<BakedQuad>>>()
private val random = RandomSource.create()

private fun obj(name: String, pose: PoseStack, buffers: MultiBufferSource, light: Int, overlay: Int, red: Float = 1f, green: Float = 1f, blue: Float = 1f) {
    val model = Minecraft.getInstance().modelManager.getModel(BeamClient.models.getValue(name))
    val quads = quadCache[name]?.takeIf { it.first === model }?.second
        ?: model.getQuads(null, null, random).also { quadCache[name] = model to it }
    if (name == "receiver_face") {
        val vertices = buffers.getBuffer(RenderType.debugQuads())
        quads.forEach { quad ->
            val data = quad.vertices
            val stride = data.size / 4
            repeat(4) { index ->
                vertices.addVertex(pose.last(), Float.fromBits(data[index * stride]), Float.fromBits(data[index * stride + 1]),
                    Float.fromBits(data[index * stride + 2]))
                    .setColor(red, green, blue, 1f)
            }
        }
    } else {
        val vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS))
        quads.forEach { quad -> vertices.putBulkData(pose.last(), quad, red, green, blue, 1f, light, overlay) }
    }
}

/** The original six rotating green lines, offset 1/40 block around the beam axis. */
private fun beam(from: Vec3, to: Vec3, pose: PoseStack, buffers: MultiBufferSource, time: Float) {
    val delta = to.subtract(from)
    if (delta.lengthSqr() == 0.0) return
    val direction = delta.normalize()
    pose.pushPose()
    pose.translate(from.x, from.y, from.z)
    pose.mulPose(Quaternionf().rotationTo(0f, 0f, 1f, direction.x.toFloat(), direction.y.toFloat(), direction.z.toFloat()))
    pose.mulPose(Axis.ZP.rotationDegrees(time * 10))
    val vertices = buffers.getBuffer(RenderType.lines())
    Direction.entries.forEach { side ->
        val x = side.stepX / 40f
        val y = side.stepY / 40f
        val z = side.stepZ / 40f
        vertices.addVertex(pose.last(), x, y, z).setColor(0f, 1f, 0f, 1f).setNormal(pose.last(), 0f, 0f, 1f)
        vertices.addVertex(pose.last(), x, y, delta.length().toFloat() + z).setColor(0f, 1f, 0f, 1f).setNormal(pose.last(), 0f, 0f, 1f)
    }
    pose.popPose()
}

internal class BeamNodeRenderer : BlockEntityRenderer<BeamNode> {
    override fun render(node: BeamNode, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int, overlay: Int) {
        val time = (node.level?.gameTime ?: 0).toFloat() + partialTick
        val target = node.target?.let { node.level?.getBlockEntity(it) as? BeamNode }
        val delta = target?.inputPoint?.subtract(node.point)?.normalize()
        val yaw = if (delta != null) Math.toDegrees(atan2(delta.x, delta.z)).toFloat() else 0f
        val pitch = if (delta != null) Math.toDegrees(asin(delta.y)).toFloat() else 0f
        pose.pushPose()
        pose.translate(0.5, 0.0, 0.5)
        if (node.receiver) {
            pose.scale(0.85f, 0.85f, 0.85f)
            when (node.attachment) {
                Direction.DOWN -> { pose.translate(0.7, -0.15, 0.0); pose.mulPose(Axis.ZP.rotationDegrees(90f)) }
                Direction.UP -> { pose.translate(-0.7, 1.3, 0.0); pose.mulPose(Axis.ZP.rotationDegrees(-90f)) }
                Direction.EAST -> { pose.translate(0.7, -0.15, 0.0); pose.mulPose(Axis.YP.rotationDegrees(180f)) }
                Direction.SOUTH -> { pose.translate(0.0, -0.15, 0.7); pose.mulPose(Axis.YP.rotationDegrees(90f)) }
                Direction.WEST -> pose.translate(-0.7, -0.15, 0.0)
                Direction.NORTH -> { pose.translate(0.0, -0.15, -0.7); pose.mulPose(Axis.YP.rotationDegrees(270f)) }
            }
            obj("receiver_main", pose, buffers, light, overlay)
            when (node.mode) {
                ReceiverMode.RECEIVE.ordinal -> obj("receiver_face", pose, buffers, light, overlay, 0f, 0.8f, 0f)
                ReceiverMode.EXTRACT.ordinal -> obj("receiver_face", pose, buffers, light, overlay, 0f, 0f, 0.6f)
                else -> obj("receiver_face", pose, buffers, light, overlay, 25f / 255, 25f / 255, 25f / 255)
            }
            pose.translate(0.34772, 0.75097, 0.0)
            if (node.mode != ReceiverMode.UNDEFINED.ordinal) pose.mulPose(Axis.XP.rotationDegrees(-time * 50))
            pose.translate(-0.34772, -0.75097, 0.0)
            obj("receiver_ring", pose, buffers, light, overlay)
        } else {
            pose.scale(0.5f, 0.5f, 0.5f)
            obj("reflector_base", pose, buffers, light, overlay)
            pose.mulPose(Axis.YP.rotationDegrees(yaw - 180))
            obj("reflector_axle", pose, buffers, light, overlay)
            pose.translate(0.0, 1.13228, 0.0)
            pose.mulPose(Axis.XP.rotationDegrees(pitch))
            pose.translate(0.0, -1.13228, 0.0)
            obj("reflector_head", pose, buffers, light, overlay)
            pose.translate(0.0, 1.13228, 0.0)
            pose.mulPose(Axis.ZP.rotationDegrees(time * 5))
            pose.translate(0.0, -1.13228, 0.0)
            obj("reflector_ring", pose, buffers, light, overlay)
        }
        pose.popPose()
        if (node.active && target != null && (!node.receiver || node.mode == ReceiverMode.EXTRACT.ordinal)) {
            val origin = Vec3.atLowerCornerOf(node.blockPos)
            beam(node.point.subtract(origin), target.inputPoint.subtract(origin), pose, buffers, time)
        }
    }

    override fun getRenderBoundingBox(node: BeamNode) = node.target?.let { AABB(node.blockPos).minmax(AABB(it)) } ?: AABB(node.blockPos)
    override fun shouldRenderOffScreen(node: BeamNode) = true
}

internal class TelepadRenderer : BlockEntityRenderer<Telepad> {
    override fun render(pad: Telepad, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int, overlay: Int) {
        pose.pushPose()
        pose.translate(0.5, 0.0, 0.5)
        pose.scale(0.745f, 1f, 0.745f)
        obj("telepad_bottom", pose, buffers, light, overlay)
        pose.translate(0.0, -0.7, 0.0)
        obj("telepad_top", pose, buffers, light, overlay)
        pose.popPose()
    }

    override fun getRenderBoundingBox(pad: Telepad) = AABB(pad.blockPos).inflate(1.0, 0.0, 1.0).expandTowards(0.0, 3.0, 0.0)
    override fun shouldRenderOffScreen(pad: Telepad) = true
}

internal class TurretRenderer : BlockEntityRenderer<LaserTurret> {
    private data class Motion(
        var time: Double, var yaw: Float = 0f, var pitch: Float = 0f,
        var chargeSnapshot: Int = -1, var chargeTime: Double = 0.0,
        var shotSnapshot: Int = -1, var shotTime: Double = 0.0,
    )
    private val movement = WeakHashMap<LaserTurret, Motion>()

    override fun render(turret: LaserTurret, partialTick: Float, pose: PoseStack, buffers: MultiBufferSource, light: Int, overlay: Int) {
        val target = turret.level?.getEntity(turret.targetId)
        val delta = target?.eyePosition?.subtract(turret.muzzle)?.normalize()
        val targetYaw = if (delta != null) Math.toDegrees(atan2(delta.x, delta.z)).toFloat() + 90 else 0f
        val targetPitch = if (delta != null) Math.toDegrees(asin(delta.y)).toFloat().coerceIn(-60f, 90f) else -45f
        val time = (turret.level?.gameTime ?: 0) + partialTick.toDouble()
        val motion = movement.getOrPut(turret) { Motion(time) }
        val elapsed = maxOf(0.0, time - motion.time).toFloat()
        motion.time = time
        if (motion.chargeSnapshot != turret.chargeLevel) {
            motion.chargeSnapshot = turret.chargeLevel
            motion.chargeTime = time
        }
        if (motion.shotSnapshot != turret.shotTicks) {
            motion.shotSnapshot = turret.shotTicks
            motion.shotTime = time
        }
        val charge = if (turret.chargeLevel > 0) minOf(60f, turret.chargeLevel + (time - motion.chargeTime).toFloat()) else 0f
        val shotTicks = maxOf(0f, turret.shotTicks - (time - motion.shotTime).toFloat())
        val difference = ((targetYaw - motion.yaw + 540) % 360) - 180
        motion.yaw += difference * (1 - 0.9f.pow(elapsed))
        motion.pitch += (targetPitch - motion.pitch) * (1 - (2f / 3).pow(elapsed))
        val yaw = motion.yaw
        val pitch = motion.pitch
        pose.pushPose()
        pose.translate(0.5, 1.5, 0.5)
        pose.pushPose()
        pose.scale(1f / 16, 1f / 16, 1f / 16)
        pose.pushPose()
        pose.scale(0.9f, 1f, 0.9f)
        obj("laser_base", pose, buffers, light, overlay)
        pose.popPose()
        pose.mulPose(Axis.YP.rotationDegrees(yaw))
        val partial = sign(pitch) * pitch * pitch / 120
        pose.mulPose(Axis.ZP.rotationDegrees(-partial))
        pose.pushPose()
        pose.scale(1.1f, 1f, 1f)
        obj("laser_arm", pose, buffers, light, overlay)
        pose.popPose()
        pose.mulPose(Axis.ZP.rotationDegrees(-pitch + partial))
        obj("laser_axle", pose, buffers, light, overlay)
        obj(if (target != null) "laser_on" else "laser_off", pose, buffers, light, overlay)
        pose.popPose()
        if (charge > 0) {
            pose.mulPose(Axis.YP.rotationDegrees(yaw))
            pose.mulPose(Axis.ZP.rotationDegrees(-pitch))
            pose.translate(-0.6, 0.28, 0.0)
            val lines = buffers.getBuffer(RenderType.lines())
            for ((first, second, normal) in CHARGE_LINES) for (point in arrayOf(first, second))
                lines.addVertex(pose.last(), point.x.toFloat(), point.y.toFloat(), point.z.toFloat())
                    .setColor(0f, 1f, 0f, 1f).setNormal(pose.last(), normal.x.toFloat(), normal.y.toFloat(), normal.z.toFloat())
            val scale = 0.01f + charge / 600f
            pose.scale(scale, scale, scale)
            val rotation = (charge / 5 + 1).pow(2.5f)
            pose.mulPose(Axis.YP.rotationDegrees(rotation))
            obj("orb_inner", pose, buffers, LightTexture.FULL_BRIGHT, overlay)
            pose.mulPose(Axis.YP.rotationDegrees(rotation))
            obj("orb_outer", pose, buffers, LightTexture.FULL_BRIGHT, overlay)
        }
        pose.popPose()
        if (shotTicks > 0) {
            val origin = Vec3.atLowerCornerOf(turret.blockPos)
            val to = Vec3(turret.shotX.toDouble(), turret.shotY.toDouble(), turret.shotZ.toDouble())
            val direction = to.subtract(turret.muzzle).normalize()
            shot(turret.muzzle.add(direction.scale(0.6)).subtract(origin), to.subtract(direction.scale(0.2)).subtract(origin), pose, buffers, shotTicks)
        }
    }

    override fun getRenderBoundingBox(turret: LaserTurret) = AABB(turret.blockPos).inflate(15.0)
    override fun shouldRenderOffScreen(turret: LaserTurret) = true

    private companion object {
        /** The charge triangle's edges as (start, end, normal). */
        val CHARGE_LINES = listOf(Vec3(0.09, 0.0, 0.275), Vec3.ZERO, Vec3(0.09, 0.0, -0.275)).let { points ->
            points.indices.map { index ->
                val first = points[index]
                val second = points[(index + 1) % points.size]
                Triple(first, second, second.subtract(first).normalize())
            }
        }
    }
}

private fun shot(from: Vec3, to: Vec3, pose: PoseStack, buffers: MultiBufferSource, ticks: Float) {
    val delta = to.subtract(from)
    val direction = delta.normalize()
    pose.pushPose()
    pose.translate(from.x, from.y, from.z)
    pose.mulPose(Quaternionf().rotationTo(0f, 0f, 1f, direction.x.toFloat(), direction.y.toFloat(), direction.z.toFloat()))
    val vertices = buffers.getBuffer(RenderType.debugQuads())
    val fade = (maxOf(0f, ticks) / 5 + 1).pow(2.5f) * 0.5f
    for (width in listOf(0.101f * fade, 0.15f * fade)) for (sign in listOf(-1, 1)) {
        vertices.addVertex(pose.last(), width, width * sign, 0f).setColor(0f, 1f, 0f, 0.5f)
        vertices.addVertex(pose.last(), -width, -width * sign, 0f).setColor(0f, 1f, 0f, 0.5f)
        vertices.addVertex(pose.last(), -width * 0.4f, -width * sign * 0.4f, delta.length().toFloat()).setColor(0f, 1f, 0f, 0.5f)
        vertices.addVertex(pose.last(), width * 0.4f, width * sign * 0.4f, delta.length().toFloat()).setColor(0f, 1f, 0f, 0.5f)
    }
    pose.popPose()
}
