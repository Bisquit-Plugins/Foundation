package host.bisquit.foundation.mob.client

import host.bisquit.foundation.mob.*
import net.minecraft.client.model.*
import net.minecraft.client.model.geom.ModelPart
import net.minecraft.util.Mth
import net.minecraft.world.entity.Mob
import kotlin.math.abs

private val humanoidGear = listOf("leftOxygenTank", "rightOxygenTank") +
    (1..7).flatMap { listOf("tubeRight$it", "tubeLeft$it") }
private val endermanGear = listOf("tank1", "tank2") + (1..14).map { "tube$it" }

internal open class OxygenHumanoidModel<T : Mob>(root: ModelPart, extra: List<String>) : HumanoidModel<T>(root) {
    private val mask = root.getChild("oxygenMask")
    private val headParts = listOf(head, mask)
    private val bodyParts = super.bodyParts() + extra.map(root::getChild)

    override fun headParts() = headParts
    override fun bodyParts() = bodyParts

    override fun setupAnim(entity: T, swing: Float, amount: Float, age: Float, yaw: Float, pitch: Float) {
        super.setupAnim(entity, swing, amount, age, yaw, pitch)
        mask.copyFrom(head)
    }
}

internal class EvolvedZombieModel(root: ModelPart) : OxygenHumanoidModel<EvolvedZombie>(root, humanoidGear + "tubeLeft8") {
    override fun setupAnim(entity: EvolvedZombie, swing: Float, amount: Float, age: Float, yaw: Float, pitch: Float) {
        super.setupAnim(entity, swing, amount, age, yaw, pitch)
        val f = Mth.sin(attackTime * Mth.PI)
        val f1 = Mth.sin((1f - (1f - attackTime) * (1f - attackTime)) * Mth.PI)
        rightArm.zRot = 0f
        leftArm.zRot = 0f
        rightArm.yRot = -(0.1f - f * 0.6f)
        leftArm.yRot = 0.1f - f * 0.6f
        rightArm.xRot = -Mth.HALF_PI - (f * 1.2f - f1 * 0.4f)
        leftArm.xRot = rightArm.xRot
        AnimationUtils.bobArms(rightArm, leftArm, age)
    }
}

internal class EvolvedSkeletonModel(root: ModelPart) : OxygenHumanoidModel<EvolvedSkeleton>(root, humanoidGear) {
    init {
        rightArmPose = ArmPose.BOW_AND_ARROW
        leftArmPose = ArmPose.BOW_AND_ARROW
    }
}

internal class EvolvedEndermanModel(root: ModelPart) : EndermanModel<EvolvedEnderman>(root) {
    private val mask = root.getChild("oxygenMask")
    private val headParts = super.headParts() + mask
    private val bodyParts = super.bodyParts() + endermanGear.map(root::getChild)
    override fun headParts() = headParts
    override fun bodyParts() = bodyParts

    override fun setupAnim(entity: EvolvedEnderman, swing: Float, amount: Float, age: Float, yaw: Float, pitch: Float) {
        carrying = entity.carriedBlock != null
        creepy = entity.isCreepy
        super.setupAnim(entity, swing, amount, age, yaw, pitch)
        rightArm.x = -3f
        mask.copyFrom(head)
    }
}

internal class EvolvedWitchModel(root: ModelPart) : WitchModel<EvolvedWitch>(root) {
    private val mask = root.getChild("oxygenMask")
    override fun setupAnim(entity: EvolvedWitch, swing: Float, amount: Float, age: Float, yaw: Float, pitch: Float) {
        setHoldingItem(!entity.mainHandItem.isEmpty)
        super.setupAnim(entity, swing, amount, age, yaw, pitch)
        mask.xRot = head.xRot
        mask.yRot = head.yRot
    }
}

internal class EvolvedCreeperModel(root: ModelPart) : AgeableListModel<EvolvedCreeper>(true, 16f, 0f) {
    private val head = root.getChild("head")
    private val mask = root.getChild("oxygenMask")
    private val legs = (1..4).map { root.getChild("leg$it") }
    private val body = listOf(root.getChild("body")) + legs + (humanoidGear + "tubeLeft8").map(root::getChild)
    private val headParts = listOf(head, mask)
    override fun headParts() = headParts
    override fun bodyParts() = body

    override fun setupAnim(entity: EvolvedCreeper, swing: Float, amount: Float, age: Float, yaw: Float, pitch: Float) {
        head.yRot = yaw * Mth.DEG_TO_RAD
        head.xRot = pitch * Mth.DEG_TO_RAD
        mask.xRot = head.xRot
        mask.yRot = head.yRot
        legs.forEachIndexed { index, leg ->
            leg.xRot = Mth.cos(swing * 0.6662f + if (index == 1 || index == 2) Mth.PI else 0f) * 1.4f * amount
        }
    }
}

internal class EvolvedSpiderModel(private val root: ModelPart) : HierarchicalModel<EvolvedSpider>() {
    private val head = root.getChild("head")
    private val mask = root.getChild("oxygenMask")
    private val legs = (1..8).map { root.getChild("leg$it") }
    private val baseYaw = floatArrayOf(Mth.PI / 4, Mth.PI / 8, -Mth.PI / 8, -Mth.PI / 4)
    private val phases = floatArrayOf(0f, Mth.PI, Mth.HALF_PI, 3f * Mth.HALF_PI)
    override fun root() = root

    override fun setupAnim(entity: EvolvedSpider, swing: Float, amount: Float, age: Float, yaw: Float, pitch: Float) {
        head.yRot = yaw * Mth.DEG_TO_RAD
        head.xRot = pitch * Mth.DEG_TO_RAD
        mask.xRot = head.xRot
        mask.yRot = head.yRot
        for (pair in 0..3) {
            val left = legs[pair * 2]
            val right = legs[pair * 2 + 1]
            val y = -Mth.cos(swing * 0.6662f * 2f + phases[pair]) * 0.4f * amount
            val z = abs(Mth.sin(swing * 0.6662f + phases[pair]) * 0.4f) * amount
            left.yRot = baseYaw[pair] + y
            right.yRot = -baseYaw[pair] - y
            val tilt = Mth.PI / 4f * if (pair == 0 || pair == 3) 1f else 0.74f
            left.zRot = -tilt + z
            right.zRot = tilt - z
        }
    }
}

internal class SludgelingModel(private val root: ModelPart) : HierarchicalModel<Sludgeling>() {
    private val tails = (1..4).map { root.getChild("tail$it") }
    override fun root() = root

    override fun setupAnim(entity: Sludgeling, swing: Float, amount: Float, age: Float, yaw: Float, pitch: Float) {
        tails.forEachIndexed { index, tail ->
            tail.yRot = Mth.cos(age * 0.3f + index * 0.15f * Mth.PI) * Mth.PI * 0.025f * if (index == 0) 3 else 2
        }
    }
}

internal class JuicerModel(private val root: ModelPart) : HierarchicalModel<Juicer>() {
    private val positions = listOf("Front", "MidFront", "MidBack", "Back")
    private val left = positions.map { root.getChild("legLeft${it}1") }
    private val right = positions.map { root.getChild("legRight${it}1") }
    private val leftTips = positions.mapIndexed { index, position -> left[index].getChild("legLeft${position}2") }
    private val rightTips = positions.mapIndexed { index, position -> right[index].getChild("legRight${position}2") }
    private val tail0 = root.getChild("tail0")
    private val tail1 = tail0.getChild("tail1")
    private val stinger = tail1.getChild("stinger")
    private val legTips = (left + right).zip(leftTips + rightTips)
    private val offsets = floatArrayOf(0.5f, 0.05f, -0.1f, -0.5f)
    override fun root() = root

    override fun setupAnim(entity: Juicer, swing: Float, amount: Float, age: Float, yaw: Float, pitch: Float) {
        left.forEachIndexed { index, part ->
            part.yRot = Mth.cos(swing - index) * 0.2f + offsets[index]
            part.zRot = -Mth.PI / 3f
            leftTips[index].yRot = Mth.cos(swing - index) * 0.5f + offsets[index]
            leftTips[index].zRot = 2f * Mth.PI / 3f
        }
        legTips.forEach { (parent, child) ->
            child.x = 3f * (if (parent.x < 0f) -1f else 1f) * (Mth.sin(parent.xRot) + Mth.cos(parent.yRot))
            child.y = 0f
            child.z = 0f
        }
        right.forEachIndexed { index, part ->
            part.xRot = left[index].xRot
            part.yRot = Mth.PI - left[index].yRot
            part.zRot = -left[index].zRot
            rightTips[index].xRot = leftTips[index].xRot
            rightTips[index].yRot = -leftTips[index].yRot
            rightTips[index].zRot = leftTips[index].zRot
        }
        tail0.y = -1.5f
        tail0.xRot = if (entity.isAggressive) 0.52f else 0.1f
        tail0.yRot = 0f
        tail0.zRot = 0f
        tail1.xRot = if (entity.isAggressive) 2.659407f else 2.7f
        tail1.setPos(0f, 0.5f, 4f)
        stinger.xRot = -tail0.xRot - (tail0.xRot - 2.659407f) - 0.5205006f
        stinger.setPos(0f, 0.5f, 4f)
    }
}
