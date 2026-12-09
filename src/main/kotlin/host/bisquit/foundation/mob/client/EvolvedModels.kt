package host.bisquit.foundation.mob.client

import net.minecraft.client.model.AnimationUtils
import net.minecraft.client.model.EntityModel
import net.minecraft.client.model.HumanoidModel
import net.minecraft.client.model.geom.ModelPart
import net.minecraft.client.model.monster.enderman.EndermanModel
import net.minecraft.client.model.monster.witch.WitchModel
import net.minecraft.client.renderer.entity.state.CreeperRenderState
import net.minecraft.client.renderer.entity.state.EndermanRenderState
import net.minecraft.client.renderer.entity.state.HumanoidRenderState
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState
import net.minecraft.client.renderer.entity.state.WitchRenderState
import net.minecraft.client.renderer.item.ItemStackRenderState
import net.minecraft.util.Mth
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.abs

/** The masks are children of the head in [MobGeometry], so they turn with it. */
internal class EvolvedZombieModel(root: ModelPart) : HumanoidModel<HumanoidRenderState>(root) {
    override fun setupAnim(state: HumanoidRenderState) {
        super.setupAnim(state)
        val attack = state.swingAnimation
        val f = sin(attack * Mth.PI)
        val f1 = sin((1f - (1f - attack) * (1f - attack)) * Mth.PI)
        rightArm.zRot = 0f
        leftArm.zRot = 0f
        rightArm.yRot = -(0.1f - f * 0.6f)
        leftArm.yRot = 0.1f - f * 0.6f
        rightArm.xRot = -Mth.HALF_PI - (f * 1.2f - f1 * 0.4f)
        leftArm.xRot = rightArm.xRot
        AnimationUtils.bobArms(rightArm, leftArm, state.ageInTicks)
    }
}

internal class EvolvedEndermanModel(root: ModelPart) : EndermanModel<EndermanRenderState>(root) {
    override fun setupAnim(state: EndermanRenderState) {
        super.setupAnim(state)
        rightArm.x = -3f
    }
}

internal class EvolvedWitchRenderState : WitchRenderState() {
    val handItem = ItemStackRenderState()
    var holdingBow = false
    var holdingTool = false
}

internal class EvolvedWitchModel(root: ModelPart) : WitchModel(root) {
    private val mask = root.getChild("oxygenMask")

    override fun setupAnim(state: WitchRenderState) {
        super.setupAnim(state)
        mask.xRot = head.xRot
        mask.yRot = head.yRot
    }
}

internal class EvolvedCreeperModel(root: ModelPart) : EntityModel<CreeperRenderState>(root) {
    private val head = root.getChild("head")
    private val legs = (1..4).map { root.getChild("leg$it") }

    override fun setupAnim(state: CreeperRenderState) {
        super.setupAnim(state)
        head.yRot = state.yRot * Mth.DEG_TO_RAD
        head.xRot = state.xRot * Mth.DEG_TO_RAD
        legs.forEachIndexed { index, leg ->
            leg.xRot = cos(state.walkAnimationPos * 0.6662f + if (index == 1 || index == 2) Mth.PI else 0f) * 1.4f * state.walkAnimationSpeed
        }
    }
}

internal class EvolvedSpiderModel(root: ModelPart) : EntityModel<LivingEntityRenderState>(root) {
    private val head = root.getChild("head")
    private val legs = (1..8).map { root.getChild("leg$it") }
    private val baseYaw = floatArrayOf(Mth.PI / 4, Mth.PI / 8, -Mth.PI / 8, -Mth.PI / 4)
    private val phases = floatArrayOf(0f, Mth.PI, Mth.HALF_PI, 3f * Mth.HALF_PI)

    override fun setupAnim(state: LivingEntityRenderState) {
        super.setupAnim(state)
        head.yRot = state.yRot * Mth.DEG_TO_RAD
        head.xRot = state.xRot * Mth.DEG_TO_RAD
        val swing = state.walkAnimationPos
        val amount = state.walkAnimationSpeed
        for (pair in 0..3) {
            val left = legs[pair * 2]
            val right = legs[pair * 2 + 1]
            val y = -cos(swing * 0.6662f * 2f + phases[pair]) * 0.4f * amount
            val z = abs(sin(swing * 0.6662f + phases[pair]) * 0.4f) * amount
            left.yRot = baseYaw[pair] + y
            right.yRot = -baseYaw[pair] - y
            val tilt = Mth.PI / 4f * if (pair == 0 || pair == 3) 1f else 0.74f
            left.zRot = -tilt + z
            right.zRot = tilt - z
        }
    }
}

internal class SludgelingModel(root: ModelPart) : EntityModel<LivingEntityRenderState>(root) {
    private val tails = (1..4).map { root.getChild("tail$it") }

    override fun setupAnim(state: LivingEntityRenderState) {
        super.setupAnim(state)
        tails.forEachIndexed { index, tail ->
            tail.yRot = cos(state.ageInTicks * 0.3f + index * 0.15f * Mth.PI) * Mth.PI * 0.025f * if (index == 0) 3 else 2
        }
    }
}

internal class JuicerRenderState : LivingEntityRenderState() {
    var hanging = false
    var aggressive = false
}

internal class JuicerModel(root: ModelPart) : EntityModel<JuicerRenderState>(root) {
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

    override fun setupAnim(state: JuicerRenderState) {
        super.setupAnim(state)
        val swing = state.walkAnimationPos
        left.forEachIndexed { index, part ->
            part.yRot = cos(swing - index) * 0.2f + offsets[index]
            part.zRot = -Mth.PI / 3f
            leftTips[index].yRot = cos(swing - index) * 0.5f + offsets[index]
            leftTips[index].zRot = 2f * Mth.PI / 3f
        }
        legTips.forEach { (parent, child) ->
            child.x = 3f * (if (parent.x < 0f) -1f else 1f) * (sin(parent.xRot) + cos(parent.yRot))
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
        tail0.xRot = if (state.aggressive) 0.52f else 0.1f
        tail0.yRot = 0f
        tail0.zRot = 0f
        tail1.xRot = if (state.aggressive) 2.659407f else 2.7f
        tail1.setPos(0f, 0.5f, 4f)
        stinger.xRot = -tail0.xRot - (tail0.xRot - 2.659407f) - 0.5205006f
        stinger.setPos(0f, 0.5f, 4f)
    }
}
