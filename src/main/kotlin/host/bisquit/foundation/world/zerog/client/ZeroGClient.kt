package host.bisquit.foundation.world.zerog.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import host.bisquit.foundation.space.celestialBody
import host.bisquit.foundation.world.station.StationOrbit
import host.bisquit.foundation.world.zerog.SpinSync
import host.bisquit.foundation.world.zerog.drift
import host.bisquit.foundation.world.zerog.drifts
import host.bisquit.foundation.world.zerog.weightless
import net.minecraft.client.Minecraft
import net.minecraft.client.model.HumanoidModel
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.util.Mth
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.tick.LevelTickEvent
import kotlin.math.PI
import kotlin.math.cos

/** The client half of weightlessness: the local player's freefall, the turning sky, floating items and the freefall pose. */
internal object ZeroGClient {
    private var skyAngle = 0f
    private var skyAnglePrev = 0f

    fun register() {
        NeoForge.EVENT_BUS.addListener(FreefallClient::onInput)
        NeoForge.EVENT_BUS.addListener(FreefallClient::onTick)
        NeoForge.EVENT_BUS.addListener(::onClientTick)
        NeoForge.EVENT_BUS.addListener(::onLevelTick)
        NeoForge.EVENT_BUS.addListener { _: ClientPlayerNetworkEvent.LoggingOut -> SpinSync.client = null }
    }

    /** Turns a station's sky the way the station spins, as 1.12's `SkyProviderOrbit` did. */
    fun rotateSky(pose: PoseStack, partialTick: Float) {
        pose.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partialTick, skyAnglePrev, skyAngle)))
    }

    private fun onClientTick(event: ClientTickEvent.Post) {
        val level = Minecraft.getInstance().level ?: return
        skyAnglePrev = skyAngle
        val spin = SpinSync.client?.takeIf { StationOrbit.forDimension(level.dimension()) != null } ?: return
        skyAngle -= spin.degrees.toFloat()
        if (skyAngle < -180f) {
            skyAngle += 360f
            skyAnglePrev += 360f
        }
    }

    /** Items, TNT and falling blocks move on the client too, so they drift there as on the server. Mobs follow the server. */
    private fun onLevelTick(event: LevelTickEvent.Post) {
        val level = event.level as? ClientLevel ?: return
        val environment = level.weightless ?: return
        val spin = SpinSync.client?.takeIf { StationOrbit.forDimension(level.dimension()) != null }
        level.entitiesForRendering().filter { drifts(it) && it !is LivingEntity }.forEach { drift(it, environment, spin) }
    }

    /**
     * 1.12's `ModelBipedGC`: a player off the ground on another world, not riding, swims through the air, arms sweeping slowly
     * opposite each other and legs kicking at a third of the walking pace. Called at the end of [HumanoidModel.setupAnim].
     */
    @JvmStatic
    fun pose(model: HumanoidModel<*>, entity: LivingEntity, swing: Float, amount: Float) {
        if (entity !is Player || entity.onGround() || entity.isPassenger || entity.level().let { it.dimension() == Level.OVERWORLD
            || it.celestialBody == null }) return
        val stroke = cos(swing * 0.1162f)
        val rightArmWalk = if (model.rightArmPose == HumanoidModel.ArmPose.ITEM) 1f else 2f
        model.rightArm.xRot -= cos(swing * 0.6662f + PI.toFloat()) * rightArmWalk * amount * 0.5f + stroke * 2f * amount
        model.leftArm.xRot += -cos(swing * 0.6662f) * amount + stroke * 2f * amount
        model.leftLeg.xRot += (cos(swing * 0.2324f + PI.toFloat()) - cos(swing * 0.6662f + PI.toFloat())) * 1.4f * amount
        model.rightLeg.xRot += (cos(swing * 0.2324f) - cos(swing * 0.6662f)) * 1.4f * amount
    }
}
