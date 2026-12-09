package host.bisquit.foundation.utility.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.block.FacingBlock
import host.bisquit.foundation.utility.CryogenicBlock
import net.minecraft.client.entity.ClientAvatarEntity
import net.minecraft.client.model.HumanoidModel
import net.minecraft.client.renderer.entity.state.AvatarRenderState
import net.minecraft.client.renderer.entity.state.HumanoidRenderState
import net.minecraft.core.Direction
import net.minecraft.util.context.ContextKey
import net.minecraft.world.entity.Avatar
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.Pose
import net.minecraft.world.entity.player.Player
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * Shows a motionless upright sleeper inside the tube, with a camera that swings around the chamber's front.
 */
object CryogenicView {
    class Shot(@JvmField val position: Vec3, @JvmField val yaw: Float, @JvmField val pitch: Float)

    private val UPRIGHT = ContextKey<Boolean>(Foundation.id("cryogenic_upright"))
    private const val DISTANCE = 4.1
    private const val FLOOR = 3.0 / 16.0

    private fun front(entity: Entity): Direction? {
        val pos = (entity as? Player)?.sleepingPos?.orElse(null) ?: return null
        val state = entity.level().getBlockState(pos)
        return if (state.block is CryogenicBlock) state.getValue(FacingBlock.FACING) else null
    }

    /** The camera for [entity] asleep in a chamber: from 50 degrees to one side of its front to 50 degrees to the other. */
    @JvmStatic
    fun shot(entity: Entity, partialTick: Float): Shot? {
        val front = front(entity) ?: return null
        val sleeper = entity as Player
        val timer = sleeper.sleepTimer.let { if (it < 100) it + partialTick else 100f }
        val pivot = Vec3.atBottomCenterOf(sleeper.sleepingPos.orElseThrow()).add(0.0, 1.5, 0.0)
        val position = pivot.add(front.unitVec3.yRot(Math.toRadians(timer - 50.0).toFloat()).scale(DISTANCE)).add(0.0, 0.2, 0.0)
        val look = pivot.subtract(position)
        val yaw = Math.toDegrees(atan2(-look.x, look.z)).toFloat()
        val pitch = -Math.toDegrees(atan2(look.y, sqrt(look.x * look.x + look.z * look.z))).toFloat()
        return Shot(position, yaw, pitch)
    }

    /** Stands a sleeper in a chamber up in the tube, facing out of its front, with no cape. */
    fun register(event: RegisterRenderStateModifiersEvent) {
        event.registerAvatarEntityModifier(object : AvatarRenderStateModifier() {
            override fun <T> accept(avatar: T, state: AvatarRenderState) where T : Avatar, T : ClientAvatarEntity {
                val front = front(avatar)
                state.setRenderData(UPRIGHT, front != null)
                if (front == null) return
                val origin = Vec3.atBottomCenterOf(avatar.sleepingPos.orElseThrow()).relative(front, 0.125).add(0.0, FLOOR, 0.0)
                state.x = origin.x
                state.y = origin.y
                state.z = origin.z
                state.pose = Pose.STANDING
                state.bedOrientation = null
                state.bodyRot = front.toYRot()
                state.yRot = 0f
                state.xRot = 0f
                state.isCrouching = false
                state.showCape = false
            }
        })
    }

    /** Called at the end of [HumanoidModel.setupAnim]: the sleeper stands still in the default pose. */
    @JvmStatic
    fun pose(model: HumanoidModel<*>, state: HumanoidRenderState) {
        if (state.getRenderData(UPRIGHT) != true) return
        listOf(model.head, model.hat, model.body, model.leftArm, model.rightArm, model.leftLeg, model.rightLeg).forEach { it.resetPose() }
    }
}
