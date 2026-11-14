package host.bisquit.foundation.boss.client

import host.bisquit.foundation.boss.CreeperBoss
import host.bisquit.foundation.boss.SkeletonBoss
import host.bisquit.foundation.boss.SpiderQueen
import net.minecraft.client.model.HierarchicalModel
import net.minecraft.client.model.geom.ModelPart
import org.joml.Quaternionf
import org.joml.Vector3f
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class SkeletonBossModel(private val root: ModelPart) : HierarchicalModel<SkeletonBoss>() {
    val rightArm = root.getChild("rightArm")
    val leftArm = root.getChild("leftArm")
    private val parts = root.allParts.toList()
    override fun root() = root

    override fun setupAnim(entity: SkeletonBoss, swing: Float, amount: Float, age: Float, yaw: Float, pitch: Float) {
        parts.forEach(ModelPart::resetPose)
        val head = root.getChild("upperHead")
        head.yRot = yaw * RAD
        head.xRot = pitch * RAD
        val rightLeg = root.getChild("rightLeg")
        val leftLeg = root.getChild("leftLeg")
        rightLeg.xRot = cos(swing * 0.6662f) * 1.4f * amount
        leftLeg.xRot = cos(swing * 0.6662f + PI.toFloat()) * 1.4f * amount
        if (riding) {
            rightLeg.xRot = -PI.toFloat() * 2 / 5
            leftLeg.xRot = rightLeg.xRot
            rightLeg.yRot = PI.toFloat() / 10
            leftLeg.yRot = -rightLeg.yRot
        }
        val spine = root.getChild("spine")
        spine.yRot = sin(sqrt(attackTime) * PI.toFloat() * 2) * 0.2f
        rightArm.z = sin(spine.yRot) * 5
        rightArm.x = -cos(spine.yRot) * 5
        leftArm.z = -sin(spine.yRot) * 5
        leftArm.x = cos(spine.yRot) * 5
        val a = sin(attackTime * PI.toFloat())
        val b = sin((1 - (1 - attackTime) * (1 - attackTime)) * PI.toFloat())
        rightArm.yRot = 0.5f * yaw * RAD - (0.1f - a * 0.6f)
        leftArm.yRot = 0.5f * yaw * RAD + 0.1f - a * 0.6f
        rightArm.xRot = -PI.toFloat() / 2 - a * 1.2f + b * 0.4f + sin(age * 0.067f) * 0.05f
        leftArm.xRot = -PI.toFloat() / 2 - a * 1.2f + b * 0.4f - sin(age * 0.067f) * 0.05f
        rightArm.zRot = cos(age * 0.09f) * 0.05f + 0.05f
        leftArm.zRot = -rightArm.zRot
        if (entity.deathTime > 0) {
            leftArm.xRot = -PI.toFloat() / 2 + entity.deathTime * entity.deathTime / 15f * RAD
            rightArm.xRot = -PI.toFloat() / 2 + entity.deathTime * entity.deathTime / 10f * RAD
        }
        if (entity.throwTimer + entity.postThrowDelay > 0) {
            val angle = cos((entity.throwTimer + entity.postThrowDelay) * 0.05f) * 1.2f + 0.05f
            rightArm.xRot -= angle
            leftArm.xRot -= angle
        }
    }
}

class CreeperBossModel(private val root: ModelPart) : HierarchicalModel<CreeperBoss>() {
    private val parts = root.allParts.toList()
    override fun root() = root
    override fun setupAnim(entity: CreeperBoss, swing: Float, amount: Float, age: Float, yaw: Float, pitch: Float) {
        parts.forEach(ModelPart::resetPose)
        for (part in listOf("headMain", "oxygenTank")) {
            root.getChild(part).apply { visible = entity.headsRemaining > 0; yRot = yaw * RAD; xRot = pitch * RAD }
        }
        for (part in listOf("headLeft", "neckLeft")) root.getChild(part).visible = entity.headsRemaining > 2
        for (part in listOf("headRight", "neckRight")) root.getChild(part).visible = entity.headsRemaining > 1
        root.getChild("rightLegFront").xRot = cos(swing * 0.6662f) * 1.4f * amount
        root.getChild("leftLegFront").xRot = cos(swing * 0.6662f + PI.toFloat()) * 2 * amount
        root.getChild("leftLeg").xRot = cos(swing * 0.6662f + PI.toFloat()) * 2 * amount
        root.getChild("rightLeg").xRot = cos(swing * 0.6662f) * 2 * amount
    }
}

class SpiderQueenModel(private val root: ModelPart) : HierarchicalModel<SpiderQueen>() {
    private val legs = List(8) { leg -> List(3) { segment -> root.getChild("leg${leg + 1}_$segment") } }
    private val legParts = legs.flatten()
    private val parts = root.allParts.toList()
    private val offsets = floatArrayOf(-0.4903446f, -0.1936386f, 0.3648668f, 0.6615727f)
    override fun root() = root
    override fun setupAnim(entity: SpiderQueen, swing: Float, amount: Float, age: Float, yaw: Float, pitch: Float) {
        parts.forEach(ModelPart::resetPose)
        for (pair in 0..3) {
            val movement = swing - pair
            val right = legs[pair * 2 + 1]
            val left = legs[pair * 2]
            right[0].yRot = cos(movement) * 0.2f + offsets[pair]
            right[0].zRot = -0.7330383f + if (-sin(movement) * 0.2f > 0) sin(movement) * 0.5f else 0f
            left[0].yRot = PI.toFloat() - right[0].yRot
            left[0].zRot = right[0].zRot
            for (leg in arrayOf(left, right)) {
                for (segment in 1..2) {
                    leg[segment].yRot = leg[0].yRot
                    leg[segment].xRot = leg[0].xRot
                    val parent = leg[segment - 1]
                    val child = leg[segment]
                    val length = if (segment == 1) 10f else 8f
                    child.x = parent.x + length * cos(parent.zRot) * cos(parent.yRot)
                    child.y = parent.y + length * sin(parent.zRot)
                    child.z = parent.z - length * sin(parent.yRot) * cos(parent.zRot)
                }
            }
        }
        legParts.forEach(::gcRotation)
    }
}

private const val RAD = (PI / 180).toFloat()

/**
 * Galacticraft's ModelRendererGC turned a part by Y, then Z, then X; vanilla parts turn by Z, Y, X. Rewrites [part]'s
 * angles, given in the old order, as the vanilla angles of the same rotation.
 */
internal fun gcRotation(part: ModelPart) {
    val angles = gcAngles(part.xRot, part.yRot, part.zRot)
    part.xRot = angles.x
    part.yRot = angles.y
    part.zRot = angles.z
}

/** The vanilla (Z, Y, X order) angles of ModelRendererGC's rotation by [yaw], then [roll], then [pitch]. */
internal fun gcAngles(pitch: Float, yaw: Float, roll: Float): Vector3f =
    Quaternionf().rotateY(yaw).rotateZ(roll).rotateX(pitch).getEulerAnglesZYX(Vector3f())
