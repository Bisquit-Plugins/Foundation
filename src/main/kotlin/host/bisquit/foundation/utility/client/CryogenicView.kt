package host.bisquit.foundation.utility.client

import host.bisquit.foundation.core.block.FacingBlock
import host.bisquit.foundation.utility.CryogenicBlock
import net.minecraft.client.model.HumanoidModel
import net.minecraft.core.Direction
import net.minecraft.util.Mth
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.client.event.RenderPlayerEvent
import kotlin.math.atan2
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * How 1.12 showed a player asleep in a cryogenic chamber: standing upright in the tube with the head dropped, and to
 * the sleeper themselves from a camera outside that swings around the chamber's front while they fall asleep.
 */
object CryogenicView {
    class Shot(@JvmField val position: Vec3, @JvmField val yaw: Float, @JvmField val pitch: Float)

    private const val DISTANCE = 4.1
    private const val FLOOR = 0.125

    private fun front(entity: Entity): Direction? {
        val pos = (entity as? Player)?.sleepingPos?.orElse(null) ?: return null
        val state = entity.level().getBlockState(pos)
        return if (state.block is CryogenicBlock) state.getValue(FacingBlock.FACING) else null
    }

    @JvmStatic
    fun upright(entity: Entity) = front(entity) != null

    /** The camera for [entity] asleep in a chamber: from 50 degrees to one side of its front to 50 degrees to the other. */
    @JvmStatic
    fun shot(entity: Entity, partialTick: Float): Shot? {
        val front = front(entity) ?: return null
        val sleeper = entity as Player
        val timer = sleeper.sleepTimer.let { if (it < 100) it + partialTick else 100f }
        val pivot = Vec3.atBottomCenterOf(sleeper.sleepingPos.orElseThrow()).add(0.0, 1.5, 0.0)
        val position = pivot.add(Vec3.atLowerCornerOf(front.normal).yRot(Math.toRadians(timer - 50.0).toFloat()).scale(DISTANCE)).add(0.0, 0.2, 0.0)
        val look = pivot.subtract(position)
        val yaw = Math.toDegrees(atan2(-look.x, look.z)).toFloat()
        val pitch = -Math.toDegrees(atan2(look.y, sqrt(look.x * look.x + look.z * look.z))).toFloat()
        return Shot(position, yaw, pitch)
    }

    /** Called at the end of [HumanoidModel.setupAnim]. */
    @JvmStatic
    fun pose(model: HumanoidModel<*>, entity: Entity, age: Float) {
        if (!upright(entity)) return
        model.head.xRot = 20f - Mth.TWO_PI * 3 - sin(age / 10f) / 7f
        model.hat.copyFrom(model.head)
    }

    fun onRenderPlayer(event: RenderPlayerEvent.Pre) {
        val player = event.entity
        val front = front(player) ?: return
        val yaw = front.toYRot()
        player.yBodyRot = yaw
        player.yBodyRotO = yaw
        player.yHeadRot = yaw
        player.yHeadRotO = yaw
        val floor = player.sleepingPos.orElseThrow().y + FLOOR
        event.poseStack.translate(0.0, floor - Mth.lerp(event.partialTick.toDouble(), player.yo, player.y), 0.0)
    }
}
