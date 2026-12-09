package host.bisquit.foundation.world.zerog.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.space.celestialBody
import host.bisquit.foundation.world.physics.Physics
import net.minecraft.client.entity.ClientAvatarEntity
import net.minecraft.client.model.HumanoidModel
import net.minecraft.client.renderer.entity.state.AvatarRenderState
import net.minecraft.client.renderer.entity.state.HumanoidRenderState
import net.minecraft.util.context.ContextKey
import net.minecraft.world.entity.Avatar
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent
import net.neoforged.neoforge.common.NeoForge
import kotlin.math.PI
import kotlin.math.cos

/** The client half of weightlessness: the local player's freefall, floating items and the freefall pose. */
internal object ZeroGClient {
    private val SWIMMING = ContextKey<Boolean>(Foundation.id("freefall_swimming"))

    fun register(modBus: IEventBus) {
        NeoForge.EVENT_BUS.addListener(FreefallClient::onInput)
        NeoForge.EVENT_BUS.addListener(FreefallClient::onTick)
        modBus.addListener { event: RegisterRenderStateModifiersEvent ->
            event.registerAvatarEntityModifier(object : AvatarRenderStateModifier() {
                override fun <T> accept(avatar: T, state: AvatarRenderState) where T : Avatar, T : ClientAvatarEntity {
                    state.setRenderData(SWIMMING, swims(avatar))
                }
            })
        }
    }

    /** A player off the ground on another world, not riding nor keeping Earth gravity. */
    private fun swims(avatar: Avatar) = avatar is Player && !avatar.onGround() && !avatar.isPassenger && !avatar.getData(Physics.earthGravity) &&
        avatar.level().let { it.dimension() != Level.OVERWORLD && it.celestialBody != null }

    /**
     * 1.12's `ModelBipedGC`: a player who [swims] through the air sweeps their arms slowly opposite each other and kicks their
     * legs at a third of the walking pace. Called at the end of [HumanoidModel.setupAnim].
     */
    @JvmStatic
    fun pose(model: HumanoidModel<*>, state: HumanoidRenderState) {
        if (state.getRenderData(SWIMMING) != true) return
        val swing = state.walkAnimationPos
        val amount = state.walkAnimationSpeed
        val stroke = cos(swing * 0.1162f)
        val rightArmWalk = if (state.rightArmPose == HumanoidModel.ArmPose.ITEM) 1f else 2f
        model.rightArm.xRot -= cos(swing * 0.6662f + PI.toFloat()) * rightArmWalk * amount * 0.5f + stroke * 2f * amount
        model.leftArm.xRot += -cos(swing * 0.6662f) * amount + stroke * 2f * amount
        model.leftLeg.xRot += (cos(swing * 0.2324f + PI.toFloat()) - cos(swing * 0.6662f + PI.toFloat())) * 1.4f * amount
        model.rightLeg.xRot += (cos(swing * 0.2324f) - cos(swing * 0.6662f)) * 1.4f * amount
    }
}
