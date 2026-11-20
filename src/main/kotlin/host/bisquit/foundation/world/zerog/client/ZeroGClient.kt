package host.bisquit.foundation.world.zerog.client

import host.bisquit.foundation.space.celestialBody
import host.bisquit.foundation.world.physics.Physics
import net.minecraft.client.model.HumanoidModel
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import net.neoforged.neoforge.common.NeoForge
import kotlin.math.PI
import kotlin.math.cos

/** The client half of weightlessness: the local player's freefall, floating items and the freefall pose. */
internal object ZeroGClient {
    fun register() {
        NeoForge.EVENT_BUS.addListener(FreefallClient::onInput)
        NeoForge.EVENT_BUS.addListener(FreefallClient::onTick)
    }

    /**
     * 1.12's `ModelBipedGC`: a player off the ground on another world, not riding nor keeping Earth gravity, swims through the air, arms sweeping slowly
     * opposite each other and legs kicking at a third of the walking pace. Called at the end of [HumanoidModel.setupAnim].
     */
    @JvmStatic
    fun pose(model: HumanoidModel<*>, entity: LivingEntity, swing: Float, amount: Float) {
        if (entity !is Player || entity.onGround() || entity.isPassenger || entity.getData(Physics.earthGravity) || entity.level().let { it.dimension() == Level.OVERWORLD
            || it.celestialBody == null }) return
        val stroke = cos(swing * 0.1162f)
        val rightArmWalk = if (model.rightArmPose == HumanoidModel.ArmPose.ITEM) 1f else 2f
        model.rightArm.xRot -= cos(swing * 0.6662f + PI.toFloat()) * rightArmWalk * amount * 0.5f + stroke * 2f * amount
        model.leftArm.xRot += -cos(swing * 0.6662f) * amount + stroke * 2f * amount
        model.leftLeg.xRot += (cos(swing * 0.2324f + PI.toFloat()) - cos(swing * 0.6662f + PI.toFloat())) * 1.4f * amount
        model.rightLeg.xRot += (cos(swing * 0.2324f) - cos(swing * 0.6662f)) * 1.4f * amount
    }
}
