package host.bisquit.foundation.beam.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.beam.BeamNode
import host.bisquit.foundation.beam.LaserTurret
import host.bisquit.foundation.beam.ReceiverMode
import host.bisquit.foundation.beam.Telepad
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState
import net.minecraft.client.renderer.feature.ModelFeatureRenderer
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.client.renderer.texture.TextureAtlas
import net.minecraft.core.Direction
import net.minecraft.util.ARGB
import net.minecraft.util.LightCoordsUtil
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import org.joml.Quaternionf
import java.util.WeakHashMap
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.pow
import kotlin.math.sign

private val SOLID = RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS)

private fun obj(name: String, pose: PoseStack, collector: SubmitNodeCollector, light: Int) =
    BeamClient.models.submit(name, pose, collector, SOLID, light)

/** The receiver's face in a flat [color], as 1.12 drew it untextured. */
private fun face(pose: PoseStack, collector: SubmitNodeCollector, color: Int) {
    val quads = BeamClient.models.quads("receiver_face")
    collector.submitCustomGeometry(pose, RenderTypes.debugQuads()) { last, buffer ->
        for (quad in quads) for (i in 0..3) quad.position(i).let { buffer.addVertex(last, it.x(), it.y(), it.z()).setColor(color) }
    }
}

private val lineWidth get() = Minecraft.getInstance().gameRenderer.gameRenderState().windowRenderState.appropriateLineWidth

/** The original six rotating green lines, offset 1/40 block around the beam axis. */
private fun beam(from: Vec3, to: Vec3, pose: PoseStack, collector: SubmitNodeCollector, time: Float) {
    val delta = to.subtract(from)
    if (delta.lengthSqr() == 0.0) return
    val direction = delta.normalize()
    val length = delta.length().toFloat()
    pose.pushPose()
    pose.translate(from.x, from.y, from.z)
    pose.rotate(Quaternionf().rotationTo(0f, 0f, 1f, direction.x.toFloat(), direction.y.toFloat(), direction.z.toFloat()))
    pose.rotateDegrees(Axis.ZP, time * 10)
    val width = lineWidth
    collector.submitCustomGeometry(pose, RenderTypes.lines()) { last, buffer ->
        for (side in Direction.entries) {
            val x = side.stepX / 40f
            val y = side.stepY / 40f
            val z = side.stepZ / 40f
            for (end in listOf(z, length + z)) {
                buffer.addVertex(last, x, y, end).setColor(0f, 1f, 0f, 1f).setNormal(last, 0f, 0f, 1f).setLineWidth(width)
            }
        }
    }
    pose.popPose()
}

internal class BeamNodeRenderState : BlockEntityRenderState() {
    var receiver = false
    var attachment = Direction.DOWN
    var mode = ReceiverMode.UNDEFINED.ordinal
    var time = 0f
    var yaw = 0f
    var pitch = 0f
    var beamFrom: Vec3? = null
    var beamTo: Vec3? = null
}

internal class BeamNodeRenderer : BlockEntityRenderer<BeamNode, BeamNodeRenderState> {
    override fun createRenderState() = BeamNodeRenderState()

    override fun extractRenderState(node: BeamNode, state: BeamNodeRenderState, partialTicks: Float, camera: Vec3,
        breakProgress: ModelFeatureRenderer.CrumblingOverlay?) {
        super.extractRenderState(node, state, partialTicks, camera, breakProgress)
        val target = node.target?.let { node.level?.getBlockEntity(it) as? BeamNode }
        val delta = target?.inputPoint?.subtract(node.point)?.normalize()
        state.receiver = node.receiver
        state.attachment = if (node.receiver) node.attachment else Direction.DOWN
        state.mode = node.mode
        state.time = (node.level?.gameTime ?: 0).toFloat() + partialTicks
        state.yaw = if (delta != null) Math.toDegrees(atan2(delta.x, delta.z)).toFloat() else 0f
        state.pitch = if (delta != null) Math.toDegrees(asin(delta.y)).toFloat() else 0f
        val beaming = node.active && target != null && (!node.receiver || node.mode == ReceiverMode.EXTRACT.ordinal)
        val origin = Vec3.atLowerCornerOf(node.blockPos)
        state.beamFrom = if (beaming) node.point.subtract(origin) else null
        state.beamTo = if (beaming) target?.inputPoint?.subtract(origin) else null
    }

    override fun submit(state: BeamNodeRenderState, pose: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        val light = state.lightCoords
        pose.pushPose()
        pose.translate(0.5, 0.0, 0.5)
        if (state.receiver) {
            pose.scale(0.85f, 0.85f, 0.85f)
            when (state.attachment) {
                Direction.DOWN -> { pose.translate(0.7, -0.15, 0.0); pose.rotateDegrees(Axis.ZP, 90f) }
                Direction.UP -> { pose.translate(-0.7, 1.3, 0.0); pose.rotateDegrees(Axis.ZP, -90f) }
                Direction.EAST -> { pose.translate(0.7, -0.15, 0.0); pose.rotateDegrees(Axis.YP, 180f) }
                Direction.SOUTH -> { pose.translate(0.0, -0.15, 0.7); pose.rotateDegrees(Axis.YP, 90f) }
                Direction.WEST -> pose.translate(-0.7, -0.15, 0.0)
                Direction.NORTH -> { pose.translate(0.0, -0.15, -0.7); pose.rotateDegrees(Axis.YP, 270f) }
            }
            obj("receiver_main", pose, collector, light)
            face(pose, collector, when (state.mode) {
                ReceiverMode.RECEIVE.ordinal -> ARGB.colorFromFloat(1f, 0f, 0.8f, 0f)
                ReceiverMode.EXTRACT.ordinal -> ARGB.colorFromFloat(1f, 0f, 0f, 0.6f)
                else -> ARGB.color(255, 25, 25, 25)
            })
            pose.translate(0.34772, 0.75097, 0.0)
            if (state.mode != ReceiverMode.UNDEFINED.ordinal) pose.rotateDegrees(Axis.XP, -state.time * 50)
            pose.translate(-0.34772, -0.75097, 0.0)
            obj("receiver_ring", pose, collector, light)
        } else {
            pose.scale(0.5f, 0.5f, 0.5f)
            obj("reflector_base", pose, collector, light)
            pose.rotateDegrees(Axis.YP, state.yaw - 180)
            obj("reflector_axle", pose, collector, light)
            pose.translate(0.0, 1.13228, 0.0)
            pose.rotateDegrees(Axis.XP, state.pitch)
            pose.translate(0.0, -1.13228, 0.0)
            obj("reflector_head", pose, collector, light)
            pose.translate(0.0, 1.13228, 0.0)
            pose.rotateDegrees(Axis.ZP, state.time * 5)
            pose.translate(0.0, -1.13228, 0.0)
            obj("reflector_ring", pose, collector, light)
        }
        pose.popPose()
        val from = state.beamFrom
        val to = state.beamTo
        if (from != null && to != null) beam(from, to, pose, collector, state.time)
    }

    override fun getRenderBoundingBox(node: BeamNode) = node.target?.let { AABB(node.blockPos).minmax(AABB(it)) } ?: AABB(node.blockPos)
    override fun shouldRenderOffScreen() = true
}

internal class TelepadRenderer : BlockEntityRenderer<Telepad, BlockEntityRenderState> {
    override fun createRenderState() = BlockEntityRenderState()

    override fun submit(state: BlockEntityRenderState, pose: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        pose.pushPose()
        pose.translate(0.5, 0.0, 0.5)
        pose.scale(0.745f, 1f, 0.745f)
        obj("telepad_bottom", pose, collector, state.lightCoords)
        pose.translate(0.0, -0.7, 0.0)
        obj("telepad_top", pose, collector, state.lightCoords)
        pose.popPose()
    }

    override fun getRenderBoundingBox(pad: Telepad) = AABB(pad.blockPos).inflate(1.0, 0.0, 1.0).expandTowards(0.0, 3.0, 0.0)
    override fun shouldRenderOffScreen() = true
}

internal class TurretRenderState : BlockEntityRenderState() {
    var yaw = 0f
    var pitch = 0f
    var targeted = false
    var charge = 0f
    var shotTicks = 0f
    var shotFrom: Vec3 = Vec3.ZERO
    var shotTo: Vec3 = Vec3.ZERO
}

/** Eases the head toward its target and the charge and shot between server updates, per turret, frame by frame. */
internal class TurretRenderer : BlockEntityRenderer<LaserTurret, TurretRenderState> {
    private class Motion(
        var time: Double, var yaw: Float = 0f, var pitch: Float = 0f,
        var chargeSnapshot: Int = -1, var chargeTime: Double = 0.0,
        var shotSnapshot: Int = -1, var shotTime: Double = 0.0,
    )
    private val movement = WeakHashMap<LaserTurret, Motion>()

    override fun createRenderState() = TurretRenderState()

    override fun extractRenderState(turret: LaserTurret, state: TurretRenderState, partialTicks: Float, camera: Vec3,
        breakProgress: ModelFeatureRenderer.CrumblingOverlay?) {
        super.extractRenderState(turret, state, partialTicks, camera, breakProgress)
        val target = turret.level?.getEntity(turret.targetId)
        val delta = target?.eyePosition?.subtract(turret.muzzle)?.normalize()
        val targetYaw = if (delta != null) Math.toDegrees(atan2(delta.x, delta.z)).toFloat() + 90 else 0f
        val targetPitch = if (delta != null) Math.toDegrees(asin(delta.y)).toFloat().coerceIn(-60f, 90f) else -45f
        val time = (turret.level?.gameTime ?: 0) + partialTicks.toDouble()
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
        val difference = ((targetYaw - motion.yaw + 540) % 360) - 180
        motion.yaw += difference * (1 - 0.9f.pow(elapsed))
        motion.pitch += (targetPitch - motion.pitch) * (1 - (2f / 3).pow(elapsed))
        state.yaw = motion.yaw
        state.pitch = motion.pitch
        state.targeted = target != null
        state.charge = if (turret.chargeLevel > 0) minOf(60f, turret.chargeLevel + (time - motion.chargeTime).toFloat()) else 0f
        state.shotTicks = maxOf(0f, turret.shotTicks - (time - motion.shotTime).toFloat())
        if (state.shotTicks > 0) {
            val origin = Vec3.atLowerCornerOf(turret.blockPos)
            val to = Vec3(turret.shotX.toDouble(), turret.shotY.toDouble(), turret.shotZ.toDouble())
            val direction = to.subtract(turret.muzzle).normalize()
            state.shotFrom = turret.muzzle.add(direction.scale(0.6)).subtract(origin)
            state.shotTo = to.subtract(direction.scale(0.2)).subtract(origin)
        }
    }

    override fun submit(state: TurretRenderState, pose: PoseStack, collector: SubmitNodeCollector, camera: CameraRenderState) {
        val light = state.lightCoords
        val yaw = state.yaw
        val pitch = state.pitch
        val charge = state.charge
        pose.pushPose()
        pose.translate(0.5, 1.5, 0.5)
        pose.pushPose()
        pose.scale(1f / 16, 1f / 16, 1f / 16)
        pose.pushPose()
        pose.scale(0.9f, 1f, 0.9f)
        obj("laser_base", pose, collector, light)
        pose.popPose()
        pose.rotateDegrees(Axis.YP, yaw)
        val partial = sign(pitch) * pitch * pitch / 120
        pose.rotateDegrees(Axis.ZP, -partial)
        pose.pushPose()
        pose.scale(1.1f, 1f, 1f)
        obj("laser_arm", pose, collector, light)
        pose.popPose()
        pose.rotateDegrees(Axis.ZP, -pitch + partial)
        obj("laser_axle", pose, collector, light)
        obj(if (state.targeted) "laser_on" else "laser_off", pose, collector, light)
        pose.popPose()
        if (charge > 0) {
            pose.rotateDegrees(Axis.YP, yaw)
            pose.rotateDegrees(Axis.ZP, -pitch)
            pose.translate(-0.6, 0.28, 0.0)
            val width = lineWidth
            collector.submitCustomGeometry(pose, RenderTypes.lines()) { last, buffer ->
                for ((first, second, normal) in CHARGE_LINES) for (point in arrayOf(first, second)) {
                    buffer.addVertex(last, point.x.toFloat(), point.y.toFloat(), point.z.toFloat()).setColor(0f, 1f, 0f, 1f)
                        .setNormal(last, normal.x.toFloat(), normal.y.toFloat(), normal.z.toFloat()).setLineWidth(width)
                }
            }
            val scale = 0.01f + charge / 600f
            pose.scale(scale, scale, scale)
            val rotation = (charge / 5 + 1).pow(2.5f)
            pose.rotateDegrees(Axis.YP, rotation)
            obj("orb_inner", pose, collector, LightCoordsUtil.FULL_BRIGHT)
            pose.rotateDegrees(Axis.YP, rotation)
            obj("orb_outer", pose, collector, LightCoordsUtil.FULL_BRIGHT)
        }
        pose.popPose()
        if (state.shotTicks > 0) shot(state.shotFrom, state.shotTo, pose, collector, state.shotTicks)
    }

    override fun getRenderBoundingBox(turret: LaserTurret) = AABB(turret.blockPos).inflate(15.0)
    override fun shouldRenderOffScreen() = true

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

private fun shot(from: Vec3, to: Vec3, pose: PoseStack, collector: SubmitNodeCollector, ticks: Float) {
    val delta = to.subtract(from)
    val direction = delta.normalize()
    val length = delta.length().toFloat()
    pose.pushPose()
    pose.translate(from.x, from.y, from.z)
    pose.rotate(Quaternionf().rotationTo(0f, 0f, 1f, direction.x.toFloat(), direction.y.toFloat(), direction.z.toFloat()))
    val fade = (maxOf(0f, ticks) / 5 + 1).pow(2.5f) * 0.5f
    collector.submitCustomGeometry(pose, RenderTypes.debugQuads()) { last, buffer ->
        for (width in listOf(0.101f * fade, 0.15f * fade)) for (sign in listOf(-1, 1)) {
            buffer.addVertex(last, width, width * sign, 0f).setColor(0f, 1f, 0f, 0.5f)
            buffer.addVertex(last, -width, -width * sign, 0f).setColor(0f, 1f, 0f, 0.5f)
            buffer.addVertex(last, -width * 0.4f, -width * sign * 0.4f, length).setColor(0f, 1f, 0f, 0.5f)
            buffer.addVertex(last, width * 0.4f, width * sign * 0.4f, length).setColor(0f, 1f, 0f, 0.5f)
        }
    }
    pose.popPose()
}
