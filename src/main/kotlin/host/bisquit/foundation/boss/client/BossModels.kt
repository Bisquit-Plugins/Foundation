package host.bisquit.foundation.boss.client

import net.minecraft.client.model.EntityModel
import net.minecraft.client.model.geom.ModelPart
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState
import net.minecraft.client.renderer.item.ItemStackRenderState
import org.joml.Matrix3f
import org.joml.Vector3f
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class SkeletonBossRenderState : LivingEntityRenderState() {
    var throwing = 0
    var attackTime = 0f
    var riding = false
    val leftBow = ItemStackRenderState()
    val rightBow = ItemStackRenderState()
}

class CreeperBossRenderState : LivingEntityRenderState() {
    var headsRemaining = 3
}

class SpiderQueenRenderState : LivingEntityRenderState() {
    var burrowed = false
}

class SkeletonBossModel(root: ModelPart) : EntityModel<SkeletonBossRenderState>(root) {
    val rightArm: ModelPart = root.getChild("rightArm")
    val leftArm: ModelPart = root.getChild("leftArm")
    private val head = root.getChild("upperHead")
    private val rightLeg = root.getChild("rightLeg")
    private val leftLeg = root.getChild("leftLeg")
    private val spine = root.getChild("spine")

    override fun setupAnim(state: SkeletonBossRenderState) {
        super.setupAnim(state)
        val yaw = state.yRot
        val age = state.ageInTicks
        val attackTime = state.attackTime
        head.yRot = yaw * RAD
        head.xRot = state.xRot * RAD
        rightLeg.xRot = cos(state.walkAnimationPos * 0.6662f) * 1.4f * state.walkAnimationSpeed
        leftLeg.xRot = cos(state.walkAnimationPos * 0.6662f + PI.toFloat()) * 1.4f * state.walkAnimationSpeed
        if (state.riding) {
            rightLeg.xRot = -PI.toFloat() * 2 / 5
            leftLeg.xRot = rightLeg.xRot
            rightLeg.yRot = PI.toFloat() / 10
            leftLeg.yRot = -rightLeg.yRot
        }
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
        if (state.deathTime > 0) {
            leftArm.xRot = -PI.toFloat() / 2 + state.deathTime * state.deathTime / 15f * RAD
            rightArm.xRot = -PI.toFloat() / 2 + state.deathTime * state.deathTime / 10f * RAD
        }
        if (state.throwing > 0) {
            val angle = cos(state.throwing * 0.05f) * 1.2f + 0.05f
            rightArm.xRot -= angle
            leftArm.xRot -= angle
        }
    }
}

class CreeperBossModel(root: ModelPart) : EntityModel<CreeperBossRenderState>(root) {
    private val heads = listOf("headMain", "oxygenTank").map(root::getChild)
    private val left = listOf("headLeft", "neckLeft").map(root::getChild)
    private val right = listOf("headRight", "neckRight").map(root::getChild)
    private val rightLegFront = root.getChild("rightLegFront")
    private val leftLegFront = root.getChild("leftLegFront")
    private val leftLeg = root.getChild("leftLeg")
    private val rightLeg = root.getChild("rightLeg")

    override fun setupAnim(state: CreeperBossRenderState) {
        super.setupAnim(state)
        heads.forEach { it.visible = state.headsRemaining > 0; it.yRot = state.yRot * RAD; it.xRot = state.xRot * RAD }
        left.forEach { it.visible = state.headsRemaining > 2 }
        right.forEach { it.visible = state.headsRemaining > 1 }
        val swing = state.walkAnimationPos
        val amount = state.walkAnimationSpeed
        rightLegFront.xRot = cos(swing * 0.6662f) * 1.4f * amount
        leftLegFront.xRot = cos(swing * 0.6662f + PI.toFloat()) * 2 * amount
        leftLeg.xRot = cos(swing * 0.6662f + PI.toFloat()) * 2 * amount
        rightLeg.xRot = cos(swing * 0.6662f) * 2 * amount
    }
}

class SpiderQueenModel(root: ModelPart) : EntityModel<SpiderQueenRenderState>(root) {
    private val legs = List(8) { leg -> List(3) { segment -> root.getChild("leg${leg + 1}_$segment") } }
    private val legParts = legs.flatten()
    private val offsets = floatArrayOf(-0.4903446f, -0.1936386f, 0.3648668f, 0.6615727f)

    override fun setupAnim(state: SpiderQueenRenderState) {
        super.setupAnim(state)
        val swing = state.walkAnimationPos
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

private val gcMatrix = Matrix3f()
private val gcAngles = Vector3f()

/**
 * Galacticraft's ModelRendererGC turned a part by Y, then Z, then X; vanilla parts turn by Z, Y, X. Rewrites [part]'s
 * angles, given in the old order, as the vanilla angles of the same rotation. Render thread only.
 */
internal fun gcRotation(part: ModelPart) {
    val angles = gcMatrix.rotationY(part.yRot).rotateZ(part.zRot).rotateX(part.xRot).getEulerAnglesZYX(gcAngles)
    part.xRot = angles.x
    part.yRot = angles.y
    part.zRot = angles.z
}
